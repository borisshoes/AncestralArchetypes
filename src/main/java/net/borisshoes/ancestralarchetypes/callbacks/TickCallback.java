package net.borisshoes.ancestralarchetypes.callbacks;

import com.mojang.datafixers.util.Pair;
import net.borisshoes.ancestralarchetypes.ArchetypeAbility;
import net.borisshoes.ancestralarchetypes.ArchetypeConfig;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.PlayerArchetypeData;
import net.borisshoes.ancestralarchetypes.SubArchetype;
import net.borisshoes.ancestralarchetypes.items.AbilityItem;
import net.borisshoes.ancestralarchetypes.misc.*;
import net.borisshoes.ancestralarchetypes.mixins.EntityAccessor;
import net.borisshoes.borislib.conditions.ConditionInstance;
import net.borisshoes.borislib.conditions.ConditionMath;
import net.borisshoes.borislib.conditions.Conditions;
import net.borisshoes.borislib.conditions.NearsightCondition;
import net.borisshoes.borislib.tracker.PlayerMovementEntry;
import net.borisshoes.borislib.utils.MinecraftUtils;
import net.borisshoes.borislib.utils.SoundUtils;
import net.borisshoes.borislib.utils.TextUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.*;
import static net.borisshoes.ancestralarchetypes.ArchetypeRegistry.ITEMS;
import static net.borisshoes.ancestralarchetypes.items.MetamorphHeadItem.METAMORPH_HIDDEN_MODEL;
import static net.borisshoes.borislib.BorisLib.PLAYER_MOVEMENT_TRACKER;


public class TickCallback {
   // Downwards speed in blocks per tick that counts as falling for Windrider
   private static final double WINDRIDER_FALL_SPEED = 0.1;

   public static void onTick(MinecraftServer server){
      for(ServerPlayer player : server.getPlayerList().getPlayers()){
         PlayerArchetypeData profile = profile(player);
         ServerLevel world = player.level();
         
         deathReductionSize(profile, player);
         
         Inventory inv = player.getInventory();
         for(int i = 0; i < inv.getContainerSize(); i++){
            ItemStack stack = inv.getItem(i);
            inventoryItem(profile, player, stack);
         }
         
         profile.tick(player);
         
         stopEat(profile, player);
         slowfaller(profile, player);
         spyglass(profile, player);
         
         if(profile.hasAbility(ArchetypeRegistry.ANTIVENOM) && player.hasEffect(MobEffects.POISON)){
            player.removeEffect(MobEffects.POISON);
         }
         if(profile.hasAbility(ArchetypeRegistry.WITHERING) && player.hasEffect(MobEffects.WITHER)){
            player.removeEffect(MobEffects.WITHER);
         }
         
         if(profile.hasAbility(ArchetypeRegistry.REGEN_WHEN_LOW) && player.getHealth() < player.getMaxHealth() / 2.0 && !player.isDeadOrDying()){
            // Config is health per tick, Rejuvenation is health per second
            ArchetypeUtils.passiveCondition(player, Conditions.REJUVENATION, "regen_when_low", "regen_when_low", (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.REGENERATION_RATE) * 20, AttributeModifier.Operation.ADD_VALUE);
         }else{
            Conditions.removeCondition(server, player, Conditions.REJUVENATION, archetypesId("regen_when_low"));
         }
         
         if(profile.hasAbility(ArchetypeRegistry.HEALTH_BASED_SPRINT)){
            FoodData hungerManager = player.getFoodData();
            boolean canSprint = player.getHealth() / player.getMaxHealth() > (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.HEALTH_SPRINT_CUTOFF);
            if(canSprint){
               hungerManager.setFoodLevel(20);
            }else{
               hungerManager.setFoodLevel(2);
            }
         }
         
         LavaWalkerPlatforms.tick(profile, player);
         
         if(server.getTickCount() % 5 == 0){
            if(profile.hasAbility(ArchetypeRegistry.SHY)){
               if(!world.getPlayers(p ->
                     p.distanceTo(player) < 255 && !player.getStringUUID().equals(p.getStringUUID()) &&
                           LivingEntity.PLAYER_NOT_WEARING_DISGUISE_ITEM.test(player) && player.isLookingAtMe(p, 1 - Math.cos(Math.toRadians(ArchetypeConfig.getDouble(player, ArchetypeRegistry.SHY_VIEWING_ANGLE) / 2.0)), true, false, player.getEyeY()) &&
                           LivingEntity.PLAYER_NOT_WEARING_DISGUISE_ITEM.test(p) && p.isLookingAtMe(player, 1 - Math.cos(Math.toRadians(ArchetypeConfig.getDouble(player, ArchetypeRegistry.SHY_NOTICING_ANGLE) / 2.0)), false, false, p.getEyeY())
               ).isEmpty()){
                  Conditions.addCondition(server, player, new ConditionInstance(
                        Conditions.TORPOR, archetypesId("shy"), 6, ArchetypeUtils.STUN_TORPOR,
                        true, ArchetypeUtils.particles(false), true,
                        AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("shy", player)));
               }
            }
         }
         
         importantAttributes(profile, player);
         windrider(profile, player);
         
         if(server.getTickCount() % 5 == 0){
            attributes(profile, player);
            effects(profile, player);
            packHunterSkiddish(profile, player);
         }
         
         if(server.getTickCount() % 20 == 0){
            boolean shouldMelt = profile.hasAbility(ArchetypeRegistry.HURT_BY_WATER) && !player.hasEffect(MobEffects.WATER_BREATHING) && player.isInWaterOrRain() && !player.isCreative() && !player.isSpectator();
            if(shouldMelt){
               if(player.isInWater()){
                  player.hurtServer(world, world.damageSources().drown(), (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.HURT_BY_WATER_SWIM_DAMAGE));
               }else if(((EntityAccessor) player).rainedOn() && server.getTickCount() % 40 == 0){
                  player.hurtServer(world, world.damageSources().drown(), (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.HURT_BY_WATER_RAIN_DAMAGE));
               }
               world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_BURN, player.getSoundSource(), 0.4F, 2.0F + player.getRandom().nextFloat() * 0.4F);
            }
         }
         
         if(server.getTickCount() % 40 == 0){
            temperatureCheck(profile, player);
         }
         
         if(player.level().getServer().getTickCount() % 18000 == 0 && profile.giveReminders()){ // Ability and Archetype check
            reminders(profile, player);
         }
      }
      
      SPYGLASS_REVEAL_EVENTS.forEach(SpyglassRevealEvent::tickCooldown);
      SPYGLASS_REVEAL_EVENTS.removeIf(event -> event.getCooldown() < 0);
      
      TeleportIndicator.tickAll();
      TongueAnimation.tickAll();
      LavaWalkerPlatforms.tickAll();
      CreakingRespawnManager.tick(server);
      // Re-apply echolocation entity glow packets every 2 ticks, AFTER the entity tracker has flushed its updates.
      // Without this, any FLAGS change on a glowing entity causes the glow to disappear until the next sound.
      if(server.getTickCount() % 2 == 0){
         EcholocationVibrationSystem.refreshEntityGlows();
      }
   }
   
   private static void slowfaller(PlayerArchetypeData profile, ServerPlayer player){
      if(profile.hasAbility(ArchetypeRegistry.SLOW_FALLER)){
         int predictedFallDist = 0;
         for(int y = player.getBlockY(); y >= player.getBlockY() - player.level().getHeight(); y--){
            BlockPos blockPos = new BlockPos(player.getBlockX(), y, player.getBlockZ());
            BlockState state = player.level().getBlockState(blockPos);
            if(state.isAir() || state.getCollisionShape(player.level(), blockPos).isEmpty()){
               predictedFallDist++;
            }else{
               break;
            }
         }
         
         Vec3 velocity = PLAYER_MOVEMENT_TRACKER.getOrDefault(player, PlayerMovementEntry.blankEntry(player)).velocity();
         double yMov = velocity.y();
         boolean shouldTriggerSlowFall = (yMov < -ArchetypeConfig.getDouble(player, ArchetypeRegistry.SLOW_FALLER_TRIGGER_SPEED))
               && !player.isFallFlying() && !player.getAbilities().flying && predictedFallDist > player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE) && !player.isSwimming();
         if(shouldTriggerSlowFall){
            if(!player.isShiftKeyDown()){
               if(!player.hasEffect(MobEffects.SLOW_FALLING)){
                  SoundUtils.playSongToPlayer(player, SoundEvents.ENDER_DRAGON_FLAP, 0.3f, 1);
               }else{
                  if(yMov < -1.25 * ArchetypeConfig.getDouble(player, ArchetypeRegistry.SLOW_FALLER_TRIGGER_SPEED)){ // Stop server from wiping client's horizontal velocity from the normal 'air brake'
                     Vec3 braked = velocity.add(0, 0.2, 0);
                     player.setDeltaMovement(braked);
                     player.connection.send(new ClientboundSetEntityMotionPacket(player.getId(), braked));
                  }
               }
               MobEffectInstance slowFall = new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false, true);
               player.addEffect(slowFall);
            }
            player.connection.aboveGroundTickCount = 0;
         }
      }
   }
   
   private static void windrider(PlayerArchetypeData profile, ServerPlayer player){
      MinecraftServer server = player.level().getServer();
      Identifier dragId = archetypesId("windrider_drag");
      if(!profile.hasAbility(ArchetypeRegistry.WINDRIDER)){
         profile.setWindriderAirTicks(0);
         MinecraftUtils.attributeEffect(player, Attributes.AIR_DRAG_MODIFIER, 0, AttributeModifier.Operation.ADD_VALUE, dragId, true);
         Conditions.removeCondition(server, player, Conditions.LEVITY, archetypesId("windrider"));
         return;
      }

      boolean airborne = !player.onGround() && !player.isInWater() && !player.isInLava() && !player.onClimbable() && !player.isPassenger() && !player.getAbilities().flying;
      boolean aerial = airborne && (player.isFallFlying()
            || PLAYER_MOVEMENT_TRACKER.getOrDefault(player, PlayerMovementEntry.blankEntry(player)).velocity().y() < -WINDRIDER_FALL_SPEED);
      if(!airborne){
         profile.setWindriderAirTicks(0);
      }else if(aerial){
         profile.setWindriderAirTicks(profile.getWindriderAirTicks() + 1);
      }

      boolean active = profile.getWindriderAirTicks() >= ArchetypeConfig.getInt(player, ArchetypeRegistry.WINDRIDER_ACTIVATION_TIME);
      double drag = 1.0 / (1.0 + ArchetypeConfig.getDouble(player, ArchetypeRegistry.WINDRIDER_MODIFIER)) - 1.0;
      MinecraftUtils.attributeEffect(player, Attributes.AIR_DRAG_MODIFIER, drag, AttributeModifier.Operation.ADD_VALUE, dragId, !active);
      if(active){
         ArchetypeUtils.passiveCondition(player, Conditions.LEVITY, "windrider", "windrider", ArchetypeConfig.getFloat(player, ArchetypeRegistry.WINDRIDER_LEVITY), AttributeModifier.Operation.ADD_VALUE);
      }else{
         Conditions.removeCondition(server, player, Conditions.LEVITY, archetypesId("windrider"));
      }
   }

   private static void temperatureCheck(PlayerArchetypeData profile, ServerPlayer player){
      ServerLevel world = player.level();
      Holder<Biome> biome = player.level().getBiome(player.blockPosition());
      float temp = biome.value().getBaseTemperature();
      
      boolean shouldFreeze = (biome.is(ArchetypeRegistry.COLD_DAMAGE_INCLUDE_BIOMES) || (temp < 0.1 && !biome.is(ArchetypeRegistry.COLD_DAMAGE_EXCEPTION_BIOMES))) &&
            profile.hasAbility(ArchetypeRegistry.DAMAGED_BY_COLD) && !player.hasEffect(MobEffects.WATER_BREATHING) && !(player.isCreative() || player.isSpectator());
      if(shouldFreeze){
         player.hurtServer(world, world.damageSources().freeze(), (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.BIOME_DAMAGE));
         player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.freeze_warning").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC), true);
         SoundUtils.playSongToPlayer(player, SoundEvents.PLAYER_HURT_FREEZE, 1, 1f);
      }
      
      boolean shouldDryOut = (biome.is(ArchetypeRegistry.DRY_OUT_INCLUDE_BIOMES) || (!biome.value().hasPrecipitation() && !biome.is(ArchetypeRegistry.DRY_OUT_EXCEPTION_BIOMES))) &&
            profile.hasAbility(ArchetypeRegistry.DRIES_OUT) && !player.isInWater() && !player.hasEffect(MobEffects.FIRE_RESISTANCE) &&
            !(player.isCreative() || player.isSpectator()) && !player.getItemBySlot(EquipmentSlot.HEAD).is(Items.TURTLE_HELMET);
      if(shouldDryOut){
         player.hurtServer(world, world.damageSources().dryOut(), (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.BIOME_DAMAGE));
         player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.dry_out_warning").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
         SoundUtils.playSongToPlayer(player, SoundEvents.FIRECHARGE_USE, 1, 1f);
      }
   }
   
   private static void reminders(PlayerArchetypeData profile, ServerPlayer player){
      if(profile.getSubArchetype() == null && profile.canChangeArchetype()){
         player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.archetype_reminder").withStyle(s ->
               s.withClickEvent(new ClickEvent.RunCommand("/archetypes changeArchetype"))
                     .withHoverEvent(new HoverEvent.ShowText(Component.translatable("text.ancestralarchetypes.change_hover")))
                     .withColor(ChatFormatting.AQUA)));
      }
      
      Set<ArchetypeAbility> abilities = profile.getAbilities();
      boolean giveWarning = false;
      block:
      {
         for(ArchetypeAbility ability : abilities){
            if(!ability.active()) continue;
            for(Item item : ITEMS){
               if(item instanceof AbilityItem abilityItem && ability.equals(abilityItem.ability)){
                  boolean found = false;
                  Inventory inv = player.getInventory();
                  for(int i = 0; i < inv.getContainerSize(); i++){
                     ItemStack stack = inv.getItem(i);
                     if(stack.is(abilityItem)){
                        found = true;
                        break;
                     }
                  }
                  if(!found){
                     giveWarning = true;
                     break block;
                  }
               }
            }
         }
      }
      if(giveWarning){
         player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.ability_reminder").withStyle(s ->
               s.withClickEvent(new ClickEvent.RunCommand("/archetypes items"))
                     .withHoverEvent(new HoverEvent.ShowText(Component.translatable("text.ancestralarchetypes.items_hover")))
                     .withColor(ChatFormatting.AQUA)));
      }
   }
   
   private static void spyglass(PlayerArchetypeData profile, ServerPlayer player){
      boolean spyglass = CONFIG.getBoolean(ArchetypeRegistry.SPYGLASS_REVEALS_ARCHETYPE);
      if(spyglass){
         int warmup = CONFIG.getInt(ArchetypeRegistry.SPYGLASS_INVESTIGATE_DURATION);
         boolean alert = CONFIG.getBoolean(ArchetypeRegistry.SPYGLASS_REVEAL_ALERTS_PLAYER);
         ItemStack activeStack = player.getUseItem();
         if(activeStack.is(Items.SPYGLASS)){
            MinecraftUtils.LasercastResult lasercast = MinecraftUtils.lasercast(player.level(), player.getEyePosition(), player.getForward(), player.level().getServer().getPlayerList().getViewDistance() * 16, true, player);
            for(MinecraftUtils.LasercastEntityHit entity : lasercast.sortedHits()){
               if(entity.entity() instanceof ServerPlayer target){
                  if(SPYGLASS_REVEAL_EVENTS.stream().anyMatch(event -> event.isReset() && event.getTarget().equals(target) && event.getInspector().equals(player))){
                     continue;
                  }
                  SPYGLASS_REVEAL_EVENTS.add(new SpyglassRevealEvent(player, target, (int) (warmup * 1.125), false));
                  break;
               }
            }
         }
         
         HashMap<ServerPlayer, Integer> revealers = new HashMap<>();
         for(SpyglassRevealEvent event : SPYGLASS_REVEAL_EVENTS){
            if(!event.getTarget().equals(player) || event.isReset()) continue;
            revealers.compute(event.getInspector(), (k, count) -> count == null ? 1 : count + 1);
         }
         AtomicInteger highestRevealCount = new AtomicInteger();
         revealers.forEach((inspector, count) -> {
            if(count > highestRevealCount.get()){
               highestRevealCount.set(count);
            }
            double percentage = (double) count / warmup;
            StringBuilder message = new StringBuilder("\uD83D\uDD0D ");
            for(int i = 0; i < 20; i++){
               if(percentage * 20 > i){
                  message.append("|");
               }else{
                  message.append("¦");
               }
            }
            message.append(" \uD83D\uDD0D");
            if(inspector.getUseItem().is(Items.SPYGLASS))
               inspector.sendSystemMessage(Component.literal(message.toString()).withStyle(ChatFormatting.GOLD), true);
            if(percentage > 1.0){
               SubArchetype subArchetype = profile.getSubArchetype();
               if(subArchetype == null){
                  inspector.sendSystemMessage(Component.translatable("text.ancestralarchetypes.inspect_no_archetype", player.getFeedbackDisplayName()).withStyle(ChatFormatting.AQUA), false);
               }else{
                  inspector.sendSystemMessage(Component.translatable("text.ancestralarchetypes.inspect_results", player.getFeedbackDisplayName(), subArchetype.getName().withColor(TextUtils.getClosestFormatting(subArchetype.getColor()))).withStyle(ChatFormatting.AQUA), false);
               }
               if(alert)
                  player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.inspected").withStyle(ChatFormatting.RED));
               
               SPYGLASS_REVEAL_EVENTS.removeIf(event -> event.getInspector().equals(inspector) && event.getTarget().equals(player));
               SPYGLASS_REVEAL_EVENTS.add(new SpyglassRevealEvent(inspector, player, 1200, true));
            }
         });
         
         if(alert && highestRevealCount.get() > 0){
            double percentage = (double) highestRevealCount.get() / warmup;
            StringBuilder message = new StringBuilder();
            for(int i = 0; i < 20; i++){
               if(percentage * 20 > i){
                  message.append("|");
               }else{
                  message.append("¦");
               }
            }
            player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.inspection_in_progress", message.toString()).withStyle(ChatFormatting.GOLD), true);
         }
      }
   }
   
   // Mob.isSunBurnTick, with the odds scaled up since this runs every 5 ticks instead of every tick
   private static void burnInDaylight(ServerPlayer player){
      if(player.isCreative() || player.isSpectator()) return;
      float brightness = player.getLightLevelDependentMagicValue();
      if(brightness <= 0.5F || player.getRandom().nextFloat() * 6.0F >= (brightness - 0.4F) * 2.0F) return;
      if(player.isInWaterOrRain() || player.isInPowderSnow || player.wasInPowderSnow) return;
      if(!player.level().canSeeSky(BlockPos.containing(player.getX(), player.getEyeY(), player.getZ()))) return;
      
      ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
      if(!helmet.isEmpty()){
         if(helmet.isDamageableItem() && ArchetypeConfig.getBoolean(player, ArchetypeRegistry.BURNS_IN_DAYLIGHT_DAMAGES_HELMET)){
            helmet.hurtAndBreak(player.getRandom().nextInt(2), player, EquipmentSlot.HEAD);
         }
      }else{
         player.igniteForSeconds(ArchetypeConfig.getFloat(player, ArchetypeRegistry.BURNS_IN_DAYLIGHT_FIRE_DURATION));
      }
   }
   
   private static void effects(PlayerArchetypeData profile, ServerPlayer player){
      if(profile.hasAbility(ArchetypeRegistry.FIRE_IMMUNE)){
         MobEffectInstance fireRes = new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 210, 0, false, false, true);
         player.addEffect(fireRes);
         if(player.isOnFire()) player.clearFire();
      }
      
      if(profile.hasAbility(ArchetypeRegistry.INSATIABLE)){
         FoodData hungerManager = player.getFoodData();
         hungerManager.addExhaustion((float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.INSATIATBLE_HUNGER_RATE));
      }
      
      if(profile.hasAbility(ArchetypeRegistry.WEAVING)){
         player.addEffect(new MobEffectInstance(MobEffects.WEAVING, 210, 0, false, false, true));
      }
      
      if(profile.hasAbility(ArchetypeRegistry.NIGHT_VISION)){
         player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 220, 0, false, false, true));
      }
      
      if(profile.hasAbility(ArchetypeRegistry.INVISIBILITY)){
         player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 210, 0, false, false, true));
      }
      
      if(profile.hasAbility(ArchetypeRegistry.BURNS_IN_DAYLIGHT)){
         burnInDaylight(player);
      }
      
      
      if(profile.hasAbility(ArchetypeRegistry.DAYLIGHT_WEAK) && player.level().canSeeSky(player.blockPosition())){
         double angle = player.level().environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, player.blockPosition());
         if(angle > 270 || angle < 90){
            Conditions.addCondition(player.level().getServer(), player, new ConditionInstance(
                  Conditions.FEEBLE,
                  archetypesId("daylight_weakness"),
                  100, ArchetypeConfig.getFloat(player, ArchetypeRegistry.DAYLIGHT_WEAK_WEAKNESS),
                  true, ArchetypeUtils.particles(false), true,
                  AttributeModifier.Operation.ADD_MULTIPLIED_BASE, null, ArchetypeUtils.conditionName("daylight_weakness", player)));
         }
      }
      
      if(profile.hasAbility(ArchetypeRegistry.NEARSIGHTED)){
         Conditions.addCondition(player.level().getServer(), player, new ConditionInstance(
               Conditions.NEARSIGHT,
               archetypesId("nearsight"),
               100, NearsightCondition.magnitudeForRadius(ArchetypeConfig.getFloat(player, ArchetypeRegistry.NEARSIGHT_RANGE)),
               false, ArchetypeUtils.particles(false), true,
               AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("nearsight", player)));
      }
      
      if(profile.hasAbility(ArchetypeRegistry.MOONLIT_CAVE_SPIDER) && player.level().dimension().equals(ServerLevel.OVERWORLD)){
         long timeOfDay = player.level().getOverworldClockTime();
         int day = (int) (timeOfDay / 24000L % Integer.MAX_VALUE);
         int curPhase = day % 8;
         int moonLevel = Math.abs(-curPhase + 4); // 0 - new moon, 4 - full moon
         
         if(moonLevel == 2){
            ArchetypeUtils.passiveCondition(player, Conditions.CELERITY, "moonlit_cave_spider", "moonlit_speed", ArchetypeConfig.getFloat(player, ArchetypeRegistry.MOONLIT_CAVE_SPIDER_SPEED), AttributeModifier.Operation.ADD_VALUE);
         }else if(moonLevel == 3){
            ArchetypeUtils.passiveCondition(player, Conditions.MIGHT, "moonlit_cave_spider", "moonlit_strength", ArchetypeConfig.getFloat(player, ArchetypeRegistry.MOONLIT_CAVE_SPIDER_STRENGTH), AttributeModifier.Operation.ADD_VALUE);
         }else if(moonLevel == 4){
            // Config is health per tick, Rejuvenation is health per second
            ArchetypeUtils.passiveCondition(player, Conditions.REJUVENATION, "moonlit_cave_spider", "moonlit_regen", ArchetypeConfig.getFloat(player, ArchetypeRegistry.MOONLIT_CAVE_SPIDER_REGEN_RATE) * 20, AttributeModifier.Operation.ADD_VALUE);
         }
      }
      
      if(profile.getMetamorph() == MetamorphTypes.MAGMA){
         if(player.isOnFire()) player.clearFire();
      }else if(profile.getMetamorph() == MetamorphTypes.NETHERITE){
         if(player.isOnFire()) player.clearFire();
         MobEffectInstance fireRes = new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 210, 0, false, false, true);
         player.addEffect(fireRes);
      }else if(profile.getMetamorph() == MetamorphTypes.GOLD){
         // Config is health per 5 ticks, Rejuvenation is health per second
         ArchetypeUtils.passiveCondition(player, Conditions.REJUVENATION, "metamorph_gold", "metamorph_gold", (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.METAMORPH_GOLD_REGEN_RATE) * 4, AttributeModifier.Operation.ADD_VALUE);
      }

      damageTaken(profile, player);
   }

   private static void damageTaken(PlayerArchetypeData profile, ServerPlayer player){
      if(profile.hasAbility(ArchetypeRegistry.SLIPPERY) && player.isInWaterOrRain()){
         double modifier = ArchetypeConfig.getDouble(player, profile.hasAbility(ArchetypeRegistry.GREAT_SWIMMER) ? ArchetypeRegistry.GREAT_SWIMMER_SLIPPERY_DAMAGE_MODIFIER : ArchetypeRegistry.SLIPPERY_DAMAGE_MODIFIER);
         ArchetypeUtils.passiveCondition(player, Conditions.FORTITUDE, "slippery", "slippery", ConditionMath.reductionToMagnitude((float) Math.clamp(1 - modifier, 0, 1)), AttributeModifier.Operation.ADD_VALUE);
      }

      if(profile.hasAbility(ArchetypeRegistry.VULNERABLE_IN_WATER) && player.isInWaterOrRain()){
         ArchetypeUtils.passiveCondition(player, Conditions.VULNERABILITY, "vulnerable_in_water", "vulnerable_in_water", ArchetypeConfig.getFloat(player, ArchetypeRegistry.VULNERABLE_IN_WATER_VULNERABILITY), AttributeModifier.Operation.ADD_VALUE);
      }
      if(profile.hasAbility(ArchetypeRegistry.VULNERABLE_IN_COLD) && !player.hasEffect(MobEffects.WATER_BREATHING)){
         Holder<Biome> biome = player.level().getBiome(player.blockPosition());
         float temp = biome.value().getBaseTemperature();
         boolean shouldFreeze = (biome.is(ArchetypeRegistry.COLD_DAMAGE_INCLUDE_BIOMES) ||
               (temp < 0.1 && !biome.is(ArchetypeRegistry.COLD_DAMAGE_EXCEPTION_BIOMES))) && !(player.isCreative() || player.isSpectator());
         if(shouldFreeze){
            ArchetypeUtils.passiveCondition(player, Conditions.VULNERABILITY, "vulnerable_in_cold", "vulnerable_in_cold", ArchetypeConfig.getFloat(player, ArchetypeRegistry.VULNERABLE_IN_COLD_VULNERABILITY), AttributeModifier.Operation.ADD_VALUE);
         }
      }
      if(profile.hasAbility(ArchetypeRegistry.VULNERABLE_WHEN_DRY) && !player.hasEffect(MobEffects.FIRE_RESISTANCE)){
         Holder<Biome> biome = player.level().getBiome(player.blockPosition());
         boolean shouldDryOut = (biome.is(ArchetypeRegistry.DRY_OUT_INCLUDE_BIOMES) || (!biome.value().hasPrecipitation() && !biome.is(ArchetypeRegistry.DRY_OUT_EXCEPTION_BIOMES))) &&
               !player.isInWater() && !(player.isCreative() || player.isSpectator()) && !player.getItemBySlot(EquipmentSlot.HEAD).is(Items.TURTLE_HELMET);
         if(shouldDryOut){
            ArchetypeUtils.passiveCondition(player, Conditions.VULNERABILITY, "vulnerable_when_dry", "vulnerable_when_dry", ArchetypeConfig.getFloat(player, ArchetypeRegistry.VULNERABLE_WHEN_DRY_VULNERABILITY), AttributeModifier.Operation.ADD_VALUE);
         }
      }
   }
   
   public static void importantAttributes(PlayerArchetypeData profile, ServerPlayer player){
      if(profile.hasAbility(ArchetypeRegistry.GOOD_SWIMMER)){
         if(player.isUnderWater()){
            MobEffectInstance conduitPower = new MobEffectInstance(MobEffects.CONDUIT_POWER, 210, 0, false, false, true);
            player.addEffect(conduitPower);
         }
         MinecraftUtils.attributeEffect(player, Attributes.WATER_MOVEMENT_EFFICIENCY, 1f, AttributeModifier.Operation.ADD_VALUE, archetypesId("swim_buff"), false);
      }else{
         MinecraftUtils.attributeEffect(player, Attributes.WATER_MOVEMENT_EFFICIENCY, 1f, AttributeModifier.Operation.ADD_VALUE, archetypesId("swim_buff"), true);
      }
      
      MinecraftServer server = player.level().getServer();
      float swimSpeed = ArchetypeConfig.getFloat(player, ArchetypeRegistry.GREAT_SWIMMER_MOVE_SPEED_MODIFIER);
      boolean greatSwimming = profile.hasAbility(ArchetypeRegistry.GREAT_SWIMMER) && player.isInWaterOrRain();
      if(greatSwimming && swimSpeed > 0){
         ArchetypeUtils.passiveCondition(player, Conditions.CELERITY, "great_swimmer", "great_swimmer", swimSpeed, AttributeModifier.Operation.ADD_VALUE);
      }else{
         Conditions.removeCondition(server, player, Conditions.CELERITY, archetypesId("great_swimmer"));
      }
      if(greatSwimming && swimSpeed < 0){ // The config allows a negative modifier
         ArchetypeUtils.passiveCondition(player, Conditions.TORPOR, "great_swimmer", "great_swimmer", Math.min(1, -swimSpeed), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
      }else{
         Conditions.removeCondition(server, player, Conditions.TORPOR, archetypesId("great_swimmer"));
      }

      if(profile.isFortifyActive()){
         ArchetypeUtils.passiveCondition(player, Conditions.TORPOR, "fortify", "fortify", Float.POSITIVE_INFINITY, AttributeModifier.Operation.ADD_VALUE);
      }else{
         Conditions.removeCondition(server, player, Conditions.TORPOR, archetypesId("fortify"));
      }
      
      Entity vehicle = player.getVehicle();
      boolean gaveReach = false;
      if(vehicle != null){
         if(!vehicle.entityTags().stream().filter(s -> s.contains("$" + MOD_ID + ".spirit_mount")).toList().isEmpty()){
            reach(player, "mounted_reach", ArchetypeConfig.getDouble(player, ArchetypeRegistry.MOUNTED_RANGE));
            MinecraftUtils.attributeEffect(player, Attributes.SAFE_FALL_DISTANCE, 10, AttributeModifier.Operation.ADD_VALUE, archetypesId("mounted_fall"), false);
            gaveReach = true;
         }
      }
      if(!gaveReach){
         Conditions.removeCondition(server, player, Conditions.SPAN, archetypesId("mounted_reach"));
         Conditions.removeCondition(server, player, Conditions.LUNGE, archetypesId("mounted_reach"));
         MinecraftUtils.attributeEffect(player, Attributes.SAFE_FALL_DISTANCE, 10, AttributeModifier.Operation.ADD_VALUE, archetypesId("mounted_fall"), true);
      }
      
      boolean shouldIceMetamorph = profile.isMetamorphed() && profile.getMetamorph() == MetamorphTypes.ICE;
      boolean shouldIceMetamorphInAir = shouldIceMetamorph && player.onGround();
      MinecraftUtils.attributeEffect(player, Attributes.FRICTION_MODIFIER, -ArchetypeConfig.getFloat(player, ArchetypeRegistry.METAMORPH_ICE_FRICTION_REDUCTION), AttributeModifier.Operation.ADD_VALUE, archetypesId("metamorph_ice_friction"), !shouldIceMetamorph);
      MinecraftUtils.attributeEffect(player, Attributes.AIR_DRAG_MODIFIER, -ArchetypeConfig.getFloat(player, ArchetypeRegistry.METAMORPH_ICE_DRAG_REDUCTION), AttributeModifier.Operation.ADD_VALUE, archetypesId("metamorph_ice_drag"), !shouldIceMetamorphInAir);
   }
   
   // Span and Lunge are fractions of the base range, the configs are in blocks
   private static void reach(ServerPlayer player, String id, double blocks){
      ArchetypeUtils.passiveCondition(player, Conditions.SPAN, id, id, (float) (blocks / player.getAttributeBaseValue(Attributes.BLOCK_INTERACTION_RANGE)), AttributeModifier.Operation.ADD_VALUE);
      ArchetypeUtils.passiveCondition(player, Conditions.LUNGE, id, id, (float) (blocks / player.getAttributeBaseValue(Attributes.ENTITY_INTERACTION_RANGE)), AttributeModifier.Operation.ADD_VALUE);
   }

   public static void attributes(PlayerArchetypeData profile, ServerPlayer player){
      MinecraftUtils.attributeEffect(player, Attributes.AIR_DRAG_MODIFIER, -ArchetypeConfig.getFloat(player, ArchetypeRegistry.LIGHTWEIGHT_DRAG_REDUCTION), AttributeModifier.Operation.ADD_VALUE, archetypesId("lightweight_drag"), !profile.hasAbility(ArchetypeRegistry.LIGHTWEIGHT));
      MinecraftUtils.attributeEffect(player, Attributes.BOUNCINESS, ArchetypeConfig.getFloat(player, ArchetypeRegistry.BOUNCY_BOUNCINESS), AttributeModifier.Operation.ADD_VALUE, archetypesId("bouncy"), !profile.hasAbility(ArchetypeRegistry.BOUNCY));
      
      boolean fireproof = profile.hasAbility(ArchetypeRegistry.FIRE_IMMUNE) || profile.getMetamorph() == MetamorphTypes.MAGMA || profile.getMetamorph() == MetamorphTypes.NETHERITE;
      MinecraftUtils.attributeEffect(player, Attributes.BURNING_TIME, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, archetypesId("fireproof"), !fireproof);
      
      MinecraftUtils.attributeEffect(player, Attributes.SCALE, -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("short_sized"), !profile.hasAbility(ArchetypeRegistry.SHORT_SIZED));
      MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("short_sized"), !profile.hasAbility(ArchetypeRegistry.SHORT_SIZED));
      
      MinecraftUtils.attributeEffect(player, Attributes.SCALE, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("half_sized"), !profile.hasAbility(ArchetypeRegistry.HALF_SIZED));
      MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, -ArchetypeUtils.HALF_SIZED_HEALTH_REDUCTION, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("half_sized"), !profile.hasAbility(ArchetypeRegistry.HALF_SIZED));
      
      double oxidationHealth = profile.getOxidationHealthMultiplier();
      if(oxidationHealth > 0){
         MinecraftUtils.updateAttributeEffect(player, Attributes.MAX_HEALTH, oxidationHealth, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("oxidation_health"), true);
      }else{
         MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("oxidation_health"), true);
      }
      
      MinecraftUtils.attributeEffect(player, Attributes.SCALE, 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("tall_sized"), !profile.hasAbility(ArchetypeRegistry.TALL_SIZED));
      
      MinecraftUtils.attributeEffect(player, Attributes.SCALE, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("giant_sized"), !profile.hasAbility(ArchetypeRegistry.GIANT_SIZED));
      MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("giant_sized"), !profile.hasAbility(ArchetypeRegistry.GIANT_SIZED));
      
      MinecraftUtils.attributeEffect(player, Attributes.SCALE, 0.75, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("massive_sized"), !profile.hasAbility(ArchetypeRegistry.MASSIVE_SIZED));
      MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("massive_sized"), !profile.hasAbility(ArchetypeRegistry.MASSIVE_SIZED));
      
      if(profile.hasAbility(ArchetypeRegistry.LONG_ARMS)){
         reach(player, "long_arms", ArchetypeConfig.getDouble(player, ArchetypeRegistry.LONG_ARMS_RANGE));
      }

      if(profile.hasAbility(ArchetypeRegistry.SPEEDY)){
         ArchetypeUtils.passiveCondition(player, Conditions.CELERITY, "speedy", "speedy", ArchetypeConfig.getFloat(player, ArchetypeRegistry.SPEEDY_SPEED_BOOST), AttributeModifier.Operation.ADD_VALUE);
      }
      
      ArchetypeRegistry.CONDITION_ABILITIES.forEach((ability, conditionAbility) -> {
         if(!profile.hasAbility(ability)) return;
         float value = ArchetypeConfig.getFloat(player, conditionAbility.config());
         if(conditionAbility.scale() == ArchetypeRegistry.ConditionScale.REDUCTION){
            value = Math.min(ConditionMath.reductionToMagnitude(Math.clamp(value, 0, 1)), conditionAbility.condition().value().getCap());
         }
         ArchetypeUtils.passiveCondition(player, conditionAbility.condition(), ability.id(), ability.id(), value, AttributeModifier.Operation.ADD_VALUE);
      });

      if(profile.hasAbility(ArchetypeRegistry.THIRD_RAIL)){
         boolean onCopper = player.onGround() && player.level().getBlockState(player.getBlockPosBelowThatAffectsMyMovement()).is(ArchetypeRegistry.THIRD_RAIL_BLOCKS);
         float speed = (float) Mth.lerp(profile.getOxidation(), ArchetypeConfig.getDouble(player, ArchetypeRegistry.THIRD_RAIL_SPEED_BOOST), ArchetypeConfig.getDouble(player, ArchetypeRegistry.THIRD_RAIL_SPEED_BOOST_OXIDATION));
         if(onCopper && speed > 0){
            Conditions.addCondition(player.level().getServer(), player, new ConditionInstance(
                  Conditions.CELERITY, archetypesId("third_rail"), 30,
                  speed, true, ArchetypeUtils.particles(false), true,
                  AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("third_rail", player)));
         }
      }
      
      ServerLevel stormWorld = player.level();
      boolean stormBuffed = Conditions.getConditionInstance(player.getUUID(), Conditions.MIGHT, archetypesId("storm_charged_might")) != null
            || Conditions.getConditionInstance(player.getUUID(), Conditions.CELERITY, archetypesId("storm_charged_speed")) != null;
      if(profile.hasAbility(ArchetypeRegistry.STORM_CHARGED) && stormBuffed && stormWorld.isThundering() && stormWorld.canSeeSky(player.blockPosition())
            && player.getRandom().nextInt(200) <= stormWorld.getGameTime() % 200L && player.getRandom().nextInt(6) == 0){
         stormWorld.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + player.getBbHeight() / 2, player.getZ(), 1 + player.getRandom().nextInt(2), player.getBbWidth() / 2, player.getBbHeight() / 2, player.getBbWidth() / 2, 0.1);
      }

      MinecraftUtils.attributeEffect(player, Attributes.SNEAKING_SPEED, ArchetypeConfig.getDouble(player, ArchetypeRegistry.SNEAKY_SPEED_BOOST), AttributeModifier.Operation.ADD_MULTIPLIED_BASE, archetypesId("sneaky"), !profile.hasAbility(ArchetypeRegistry.SNEAKY));
      
      MinecraftUtils.attributeEffect(player, Attributes.JUMP_STRENGTH, ArchetypeConfig.getDouble(player, ArchetypeRegistry.JUMPY_JUMP_BOOST), AttributeModifier.Operation.ADD_VALUE, archetypesId("jumpy"), !profile.hasAbility(ArchetypeRegistry.JUMPY));
      MinecraftUtils.attributeEffect(player, Attributes.SAFE_FALL_DISTANCE, ArchetypeConfig.getDouble(player, ArchetypeRegistry.JUMPY_JUMP_BOOST) * 10, AttributeModifier.Operation.ADD_VALUE, archetypesId("jumpy"), !profile.hasAbility(ArchetypeRegistry.JUMPY));
      
      MinecraftUtils.attributeEffect(player, Attributes.ATTACK_KNOCKBACK, ArchetypeConfig.getDouble(player, ArchetypeRegistry.HARD_HITTER_KNOCKBACK_INCREASE), AttributeModifier.Operation.ADD_VALUE, archetypesId("hard_hitter"), !profile.hasAbility(ArchetypeRegistry.HARD_HITTER));
      
      if(profile.hasAbility(ArchetypeRegistry.SOFT_HITTER)){
         ArchetypeUtils.passiveMultiplier(player, Conditions.MIGHT, Conditions.FEEBLE, "soft_hitter", "soft_hitter", ArchetypeConfig.getDouble(player, ArchetypeRegistry.SOFT_HITTER_DAMAGE_REDUCTION));
      }

      if(profile.hasAbility(ArchetypeRegistry.HARD_HITTER)){
         ArchetypeUtils.passiveMultiplier(player, Conditions.MIGHT, Conditions.FEEBLE, "hard_hitter", "hard_hitter", ArchetypeConfig.getDouble(player, ArchetypeRegistry.HARD_HITTER_DAMAGE_INCREASE));
      }

      if(profile.hasAbility(ArchetypeRegistry.HASTY)){
         ArchetypeUtils.passiveCondition(player, Conditions.FERVOR, "hasty", "hasty", ArchetypeConfig.getFloat(player, ArchetypeRegistry.HASTY_ATTACK_SPEED_INCREASE), AttributeModifier.Operation.ADD_VALUE);
         ArchetypeUtils.passiveMultiplier(player, Conditions.ALACRITY, Conditions.LETHARGY, "hasty", "hasty", ArchetypeConfig.getDouble(player, ArchetypeRegistry.HASTY_MINING_MODIFIER));
      }

      double knockbackTaken = 1;
      if(profile.hasAbility(ArchetypeRegistry.INCREASED_KNOCKBACK)) knockbackTaken *= ArchetypeConfig.getDouble(player, ArchetypeRegistry.KNOCKBACK_INCREASE);
      if(profile.hasAbility(ArchetypeRegistry.LIGHTWEIGHT)) knockbackTaken *= ArchetypeConfig.getDouble(player, ArchetypeRegistry.LIGHTWEIGHT_INCREASED_KNOCKBACK);
      if(profile.hasAbility(ArchetypeRegistry.REDUCED_KNOCKBACK)) knockbackTaken *= ArchetypeConfig.getDouble(player, ArchetypeRegistry.KNOCKBACK_DECREASE);
      if(profile.getMetamorph() == MetamorphTypes.NETHERITE) knockbackTaken *= ArchetypeConfig.getDouble(player, ArchetypeRegistry.METAMORPH_NETHERITE_KNOCKBACK_MODIFIER);
      if(profile.getMetamorph() == MetamorphTypes.IRON) knockbackTaken *= ArchetypeConfig.getDouble(player, ArchetypeRegistry.METAMORPH_IRON_KNOCKBACK_MODIFIER);
      ArchetypeUtils.passiveMultiplier(player, Conditions.FALTER, Conditions.POISE, "knockback_taken", "knockback_taken", knockbackTaken);
      
      MinecraftUtils.attributeEffect(player, Attributes.SAFE_FALL_DISTANCE, ArchetypeConfig.getDouble(player, ArchetypeRegistry.RESILIENT_JOINTS_EXTRA_FALL_BLOCKS), AttributeModifier.Operation.ADD_VALUE, archetypesId("resilient_joints"), !profile.hasAbility(ArchetypeRegistry.RESILIENT_JOINTS));
      
      MinecraftUtils.attributeEffect(player, Attributes.STEP_HEIGHT, -ArchetypeConfig.getDouble(player, ArchetypeRegistry.SHORT_LEGGED_STEP_REDUCTION), AttributeModifier.Operation.ADD_VALUE, archetypesId("short_legged"), !profile.hasAbility(ArchetypeRegistry.SHORT_LEGGED));
      MinecraftUtils.attributeEffect(player, Attributes.STEP_HEIGHT, ArchetypeConfig.getDouble(player, ArchetypeRegistry.LONG_LEGGED_STEP_INCREASE), AttributeModifier.Operation.ADD_VALUE, archetypesId("long_legged"), !profile.hasAbility(ArchetypeRegistry.LONG_LEGGED));
      
      long timeOfDay = player.level().getOverworldClockTime();
      int day = (int) (timeOfDay / 24000L % Integer.MAX_VALUE);
      int curPhase = day % 8;
      int moonLevel = Math.abs(-curPhase + 4); // 0 - new moon, 4 - full moon
      for(int i = 0; i <= 4; i++){
         Identifier slimeId = archetypesId("slime_moonlit_" + i);
         Identifier frogId = archetypesId("frog_moonlit_" + i);
         if(moonLevel == i && profile.hasAbility(ArchetypeRegistry.MOONLIT_SLIME) && profile.hasAbility(ArchetypeRegistry.SLIME_TOTEM)){
            MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, ArchetypeConfig.getDouble(player, ArchetypeRegistry.MOONLIT_SLIME_HEALTH_PER_PHASE) * i, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, slimeId, false);
            MinecraftUtils.attributeEffect(player, Attributes.SCALE, ArchetypeConfig.getDouble(player, ArchetypeRegistry.MOONLIT_SLIME_SIZE_PER_PHASE) * i, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, slimeId, false);
         }else{
            MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, ArchetypeConfig.getDouble(player, ArchetypeRegistry.MOONLIT_SLIME_HEALTH_PER_PHASE) * i, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, slimeId, true);
            MinecraftUtils.attributeEffect(player, Attributes.SCALE, ArchetypeConfig.getDouble(player, ArchetypeRegistry.MOONLIT_SLIME_SIZE_PER_PHASE) * i, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, slimeId, true);
         }
         
         MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, ArchetypeConfig.getDouble(player, ArchetypeRegistry.MOONLIT_FROG_HEALTH_PER_MOON_PHASE) * i, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, frogId, moonLevel != i || !profile.hasAbility(ArchetypeRegistry.MOONLIT_FROG));
      }
   }
   
   private static void packHunterSkiddish(PlayerArchetypeData profile, ServerPlayer player){
      if(profile.hasAbility(ArchetypeRegistry.PACK_HUNTER)){
         Pair<Integer, Integer> pack = ArchetypeUtils.getNearbyPackHunterAllies(player);
         double strengthPerAlly = ArchetypeConfig.getDouble(player, ArchetypeRegistry.PACK_HUNTER_STRENGTH_PER_ALLY);
         double strengthPerHunter = ArchetypeConfig.getDouble(player, ArchetypeRegistry.PACK_HUNTER_STRENGTH_PER_PACK_HUNTER);
         double strengthMax = ArchetypeConfig.getDouble(player, ArchetypeRegistry.PACK_HUNTER_STRENGTH_MAX);
         double speedPerAlly = ArchetypeConfig.getDouble(player, ArchetypeRegistry.PACK_HUNTER_SPEED_PER_ALLY);
         double speedPerHunter = ArchetypeConfig.getDouble(player, ArchetypeRegistry.PACK_HUNTER_SPEED_PER_PACK_HUNTER);
         double speedMax = ArchetypeConfig.getDouble(player, ArchetypeRegistry.PACK_HUNTER_SPEED_MAX);
         double strength = Math.min(strengthMax, strengthPerAlly * pack.getSecond() + strengthPerHunter * pack.getFirst());
         double speed = Math.min(speedMax, speedPerAlly * pack.getSecond() + speedPerHunter * pack.getFirst());
         
         if(strength == 0){
            Conditions.removeCondition(player.level().getServer(), player, Conditions.MIGHT, archetypesId("pack_hunter_might"));
         }else{
            Conditions.addCondition(player.level().getServer(), player, new ConditionInstance(
                  Conditions.MIGHT, archetypesId("pack_hunter_might"), 10,
                  (float) strength, true, ArchetypeUtils.particles(true), true,
                  AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("pack_hunter", player)));
         }
         if(speed == 0){
            Conditions.removeCondition(player.level().getServer(), player, Conditions.CELERITY, archetypesId("pack_hunter_celerity"));
         }else{
            Conditions.addCondition(player.level().getServer(), player, new ConditionInstance(
                  Conditions.CELERITY, archetypesId("pack_hunter_celerity"), 10,
                  (float) speed, true, ArchetypeUtils.particles(false), true,
                  AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("pack_hunter", player)));
         }
      }else{
         Conditions.removeCondition(player.level().getServer(), player, Conditions.MIGHT, archetypesId("pack_hunter_might"));
         Conditions.removeCondition(player.level().getServer(), player, Conditions.CELERITY, archetypesId("pack_hunter_celerity"));
      }
      
      if(profile.hasAbility(ArchetypeRegistry.SKIDDISH) && ArchetypeUtils.shouldProcSkiddish(player)){
         double weakness = ArchetypeConfig.getDouble(player, ArchetypeRegistry.SKIDDISH_WEAKNESS);
         double speed = ArchetypeConfig.getDouble(player, ArchetypeRegistry.SKIDDISH_SPEED);
         Conditions.addCondition(player.level().getServer(), player, new ConditionInstance(
               Conditions.FEEBLE, archetypesId("skiddish_feeble"), 10,
               (float) weakness, true, ArchetypeUtils.particles(false), true,
               AttributeModifier.Operation.ADD_MULTIPLIED_BASE, null, ArchetypeUtils.conditionName("skiddish", player)));
         Conditions.addCondition(player.level().getServer(), player, new ConditionInstance(
               Conditions.CELERITY, archetypesId("skiddish_celerity"), 10,
               (float) speed, true, ArchetypeUtils.particles(false), true,
               AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("skiddish", player)));
      }else{
         Conditions.removeCondition(player.level().getServer(), player, Conditions.FEEBLE, archetypesId("skiddish_feeble"));
         Conditions.removeCondition(player.level().getServer(), player, Conditions.CELERITY, archetypesId("skiddish_celerity"));
      }
   }
   
   public static void deathReductionSize(PlayerArchetypeData profile, ServerPlayer player){
      if(profile.getHealthUpdate() != 0){
         double scale = -(1 - Math.pow(0.5, profile.getDeathReductionSizeLevel()));
         MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, scale, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, archetypesId("death_reduction_size_level"), true);
         MinecraftUtils.attributeEffect(player, Attributes.SCALE, scale, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, archetypesId("death_reduction_size_level"), true);
         MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, scale, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, archetypesId("death_reduction_size_level"), false);
         MinecraftUtils.attributeEffect(player, Attributes.SCALE, scale, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, archetypesId("death_reduction_size_level"), false);
         if(player.getMaxHealth() >= profile.getHealthUpdate()){
            player.setHealth(profile.getHealthUpdate());
            profile.setHealthUpdate(0);
         }
      }
   }
   
   public static void inventoryItem(PlayerArchetypeData profile, ServerPlayer player, ItemStack stack){
      HashMap<Item, Pair<Float, Integer>> map = null;
      boolean unusualFood = ArchetypeRegistry.TUFF_FOODS.containsKey(stack.getItem())
            || ArchetypeRegistry.COPPER_FOODS.containsKey(stack.getItem())
            || ArchetypeRegistry.IRON_FOODS.containsKey(stack.getItem())
            || stack.is(ArchetypeRegistry.MAGMA_CUBE_GROW_ITEMS)
            || stack.is(ArchetypeRegistry.SLIME_GROW_ITEMS)
            || stack.is(ArchetypeRegistry.SULFUR_GROW_ITEMS)
            || stack.is(Items.WARPED_FUNGUS)
            || stack.is(Items.HONEYCOMB)
            || stack.is(ArchetypeRegistry.SCRAPE_OXIDATION_ITEMS)
            || ArchetypeRegistry.METAMORPH_ITEMS.values().stream().anyMatch(stack::is);
      float durationMod = 1.0f;
      
      if(profile.hasAbility(ArchetypeRegistry.TUFF_EATER) && ArchetypeRegistry.TUFF_FOODS.containsKey(stack.getItem())){
         map = ArchetypeRegistry.TUFF_FOODS;
         durationMod = (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.TUFF_FOOD_DURATION_MODIFIER);
      }
      if(profile.hasAbility(ArchetypeRegistry.COPPER_EATER) && ArchetypeRegistry.COPPER_FOODS.containsKey(stack.getItem())){
         map = ArchetypeRegistry.COPPER_FOODS;
         durationMod = (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.COPPER_FOOD_DURATION_MODIFIER);
      }
      if(profile.hasAbility(ArchetypeRegistry.IRON_EATER) && ArchetypeRegistry.IRON_FOODS.containsKey(stack.getItem())){
         map = ArchetypeRegistry.IRON_FOODS;
         durationMod = (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.IRON_FOOD_DURATION_MODIFIER);
      }
      
      ItemStack mainhand = player.getMainHandItem();
      ItemStack offhand = player.getOffhandItem();
      boolean inHand = stack.equals(mainhand) || stack.equals(offhand);
      boolean shouldHaveGolemEatComponent = (inHand && map != null && player.getHealth() < player.getMaxHealth());
      boolean shouldHaveGelatianEatComponent = inHand && profile.getDeathReductionSizeLevel() != 0 && !profile.isMetamorphed()
            && ((profile.hasAbility(ArchetypeRegistry.SLIME_TOTEM) && stack.is(ArchetypeRegistry.SLIME_GROW_ITEMS))
            || (profile.hasAbility(ArchetypeRegistry.MAGMA_TOTEM) && stack.is(ArchetypeRegistry.MAGMA_CUBE_GROW_ITEMS))
            || (profile.hasAbility(ArchetypeRegistry.SULFUR_TOTEM) && stack.is(ArchetypeRegistry.SULFUR_GROW_ITEMS)));
      boolean shouldHaveFungusEatComponent = inHand && profile.hasAbility(ArchetypeRegistry.FUNGUS_SPEED_BOOST) && stack.is(Items.WARPED_FUNGUS);
      boolean canWaxShield = profile.hasAbility(ArchetypeRegistry.WAX_SHIELD) && player.getAbsorptionAmount() < ArchetypeConfig.getDouble(player, ArchetypeRegistry.WAX_SHIELD_MAX_HEALTH);
      boolean canWaxOxidation = profile.hasAbility(ArchetypeRegistry.OXIDIZES);
      boolean shouldHaveWaxEatComponent = inHand && stack.is(Items.HONEYCOMB) && (canWaxShield || canWaxOxidation);
      boolean shouldHaveScrapeComponent = inHand && stack.is(ArchetypeRegistry.SCRAPE_OXIDATION_ITEMS) && profile.hasAbility(ArchetypeRegistry.OXIDIZES) && profile.getOxidation() > 0 && map == null;
      boolean shouldHaveMetamorphEatComponent = inHand && profile.hasAbility(ArchetypeRegistry.METAMORPH) && profile.getDeathReductionSizeLevel() == 0 &&
            ArchetypeRegistry.METAMORPH_ITEMS.values().stream().anyMatch(stack::is) && profile.getMetamorphFuseTime() == 0;
      if(shouldHaveGolemEatComponent){ // Add component
         if(!stack.has(DataComponents.CONSUMABLE)){
            Pair<Float, Integer> pair = map.get(stack.getItem());
            Consumable comp = Consumable.builder().sound(SoundEvents.GENERIC_EAT).animation(ItemUseAnimation.EAT).consumeSeconds(pair.getSecond() / 20.0f * durationMod).hasConsumeParticles(true).build();
            stack.set(DataComponents.CONSUMABLE, comp);
         }
      }else if(shouldHaveGelatianEatComponent){
         if(!stack.has(DataComponents.CONSUMABLE)){
            Consumable comp = Consumable.builder().sound(SoundEvents.GENERIC_EAT).animation(ItemUseAnimation.EAT).consumeSeconds(ArchetypeConfig.getInt(player, ArchetypeRegistry.GELATIAN_GROW_ITEM_EAT_DURATION) / 20.0f).hasConsumeParticles(true).build();
            stack.set(DataComponents.CONSUMABLE, comp);
         }
      }else if(shouldHaveMetamorphEatComponent){
         if(!stack.has(DataComponents.CONSUMABLE)){
            Consumable comp = Consumable.builder().sound(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.HONEY_BLOCK_SLIDE)).animation(ItemUseAnimation.DRINK).consumeSeconds(ArchetypeConfig.getInt(player, ArchetypeRegistry.METAMORPH_EAT_DURATION) / 20.0f).hasConsumeParticles(true).build();
            stack.set(DataComponents.CONSUMABLE, comp);
         }
      }else if(shouldHaveFungusEatComponent){
         if(!stack.has(DataComponents.CONSUMABLE)){
            Consumable comp = Consumable.builder().sound(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.STRIDER_EAT)).animation(ItemUseAnimation.EAT).consumeSeconds(ArchetypeConfig.getInt(player, ArchetypeRegistry.FUNGUS_SPEED_BOOST_CONSUME_DURATION) / 20.0f).hasConsumeParticles(true).build();
            stack.set(DataComponents.CONSUMABLE, comp);
         }
      }else if(shouldHaveWaxEatComponent){
         if(!stack.has(DataComponents.CONSUMABLE)){
            Consumable comp = Consumable.builder().sound(SoundEvents.HONEYCOMB_WAX_ON).animation(ItemUseAnimation.EAT).consumeSeconds(ArchetypeConfig.getInt(player, ArchetypeRegistry.WAX_SHIELD_CONSUME_DURATION) / 20.0f).hasConsumeParticles(true).build();
            stack.set(DataComponents.CONSUMABLE, comp);
         }
      }else if(shouldHaveScrapeComponent){
         if(!stack.has(DataComponents.CONSUMABLE)){
            Consumable comp = Consumable.builder().sound(SoundEvents.AXE_SCRAPE).animation(ItemUseAnimation.BRUSH).consumeSeconds(ArchetypeConfig.getInt(player, ArchetypeRegistry.SCRAPE_OXIDATION_DURATION) / 20.0f).hasConsumeParticles(false).build();
            stack.set(DataComponents.CONSUMABLE, comp);
         }
      }else if(unusualFood && stack.has(DataComponents.CONSUMABLE)){ // Remove component
         stack.remove(DataComponents.CONSUMABLE);
      }
      
      String hiddenHelmetModel = archetypes$ITEM_DATA.getStringProperty(stack, METAMORPH_HIDDEN_MODEL);
      if(!hiddenHelmetModel.isEmpty()){
         if(!player.getItemBySlot(EquipmentSlot.HEAD).equals(stack) || !profile.isMetamorphed()){
            ArchetypeUtils.removeMetamorphHelmetTags(stack);
         }
      }
   }
   
   private static void stopEat(PlayerArchetypeData profile, ServerPlayer player){
      if(player.isUsingItem()){
         if(player.getUseItem().has(DataComponents.FOOD)){
            if(profile.hasAbility(ArchetypeRegistry.BERRY_EATER) && (player.getUseItem().is(Items.GLOW_BERRIES) || player.getUseItem().is(Items.SWEET_BERRIES))){
               return;
            }
            if(profile.hasAbility(ArchetypeRegistry.FISH_LOVER) && player.getUseItem().is(ArchetypeRegistry.FISH_LOVER_FOODS)){
               return;
            }
            boolean stopUsing = false;
            if(profile.hasAbility(ArchetypeRegistry.CARNIVORE) && !player.getUseItem().is(ArchetypeRegistry.CARNIVORE_FOODS)){
               stopUsing = true;
            }else if(profile.hasAbility(ArchetypeRegistry.COPPER_EATER) || profile.hasAbility(ArchetypeRegistry.IRON_EATER) || profile.hasAbility(ArchetypeRegistry.TUFF_EATER)){
               stopUsing = true;
            }
            
            if(stopUsing){
               player.getCooldowns().addCooldown(player.getUseItem(), 20);
               player.releaseUsingItem();
               player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.cannot_eat").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
               SoundUtils.playSongToPlayer(player, SoundEvents.PLAYER_BURP, 1, 0.5f);
            }
         }
      }
   }
}
