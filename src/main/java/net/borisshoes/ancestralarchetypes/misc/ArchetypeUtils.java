package net.borisshoes.ancestralarchetypes.misc;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.DynamicOps;
import net.borisshoes.ancestralarchetypes.AncestralArchetypes;
import net.borisshoes.ancestralarchetypes.ArchetypeAbility;
import net.borisshoes.ancestralarchetypes.ArchetypeConfig;
import net.borisshoes.ancestralarchetypes.PlayerArchetypeData;
import net.borisshoes.ancestralarchetypes.SubArchetype;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.callbacks.StormShieldCallback;
import net.borisshoes.ancestralarchetypes.mixins.EntityAccessor;
import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.config.ConfigValue;
import net.minecraft.ChatFormatting;
import net.borisshoes.borislib.utils.MinecraftUtils;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Items;
import net.borisshoes.borislib.conditions.Condition;
import net.borisshoes.borislib.conditions.ConditionInstance;
import net.borisshoes.borislib.conditions.ConditionParticles;
import net.borisshoes.borislib.conditions.Conditions;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;
import xyz.nucleoid.server.translations.api.Localization;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.archetypes$ITEM_DATA;
import static net.borisshoes.ancestralarchetypes.items.MetamorphHeadItem.*;

public class ArchetypeUtils {
   public static final double HALF_SIZED_HEALTH_REDUCTION = 0.5;
   public static final float STUN_TORPOR = Float.POSITIVE_INFINITY;

   // Condition names take the color of the source's subarchetype, an uncolored name is used when it has none
   // Lore doesn't render line breaks, so translate in the viewer's language and split into one component per line
   public static List<MutableComponent> translatedLines(ServerPlayer player, String key, Component... args){
      String text = Localization.raw(key, player);
      if(text == null){
         text = Component.translatable(key, (Object[]) args).getString();
      }else{
         for(int i = 0; i < args.length; i++){
            String value = translatedText(player, args[i]);
            text = text.replace("%" + (i + 1) + "$s", value).replaceFirst("%s", Matcher.quoteReplacement(value));
         }
         text = text.replace("%%", "%");
      }
      return Arrays.stream(text.split("\n")).map(Component::literal).toList();
   }

   // Same as translatedLines, but for a component that is either a translation key or literal text (admin supplied names and descriptions)
   public static List<MutableComponent> componentLines(ServerPlayer player, Component component, Component... args){
      if(component.getContents() instanceof TranslatableContents contents){
         return translatedLines(player, contents.getKey(), args);
      }
      return Arrays.stream(component.getString().split("\n")).map(Component::literal).toList();
   }

   public static Component clickLine(String actionKey){
      return Component.translatable("text.borislib.two_elements",
            Component.translatable("gui.borislib.click").withStyle(ChatFormatting.AQUA),
            Component.translatable(actionKey).withStyle(ChatFormatting.BLUE));
   }

   public static List<Component> configLines(SubArchetype subArchetype, ArchetypeAbility ability){
      return Arrays.stream(ability.reliantConfigs()).<Component>map(config -> Component.translatable("text.ancestralarchetypes.list_item",
            Component.translatable(ConfigValue.getTranslation(config.getName(), AncestralArchetypes.MOD_ID, "getter_setter"), ArchetypeConfig.format(ArchetypeConfig.get(subArchetype, config))))
            .withStyle(ChatFormatting.DARK_GREEN)).toList();
   }

   public static String translatedText(ServerPlayer player, Component component){
      if(component.getContents() instanceof TranslatableContents contents){
         String text = Localization.raw(contents.getKey(), player);
         if(text != null) return text;
      }
      return component.getString();
   }

   public static Component conditionName(String key, Entity source){
      MutableComponent name = Component.translatable("text.ancestralarchetypes.condition." + key);
      if(source instanceof ServerPlayer player){
         SubArchetype subArchetype = AncestralArchetypes.profile(player).getSubArchetype();
         if(subArchetype != null) name.withColor(subArchetype.getColor());
      }
      return name;
   }

   // Particles are the condition's defaults when shown, none otherwise
   public static Optional<ConditionParticles> particles(boolean show){
      return show ? Optional.empty() : Optional.of(ConditionParticles.NONE);
   }

   // Refreshes the condition behind a passive ability, it lapses half a second after the last call
   public static void passiveCondition(ServerPlayer player, Holder<Condition> condition, String id, String nameKey, float value, AttributeModifier.Operation operation){
      if(!(value > 0)) return;
      Conditions.addCondition(player.level().getServer(), player, new ConditionInstance(
            condition, AncestralArchetypes.archetypesId(id), 10, value,
            true, particles(false), true,
            operation, null, conditionName(nameKey, player)));
   }

   // Applies a multiplier as an additive magnitude of the amplifier above 1, or an additive percentage of the attenuator below 1
   public static void passiveMultiplier(ServerPlayer player, Holder<Condition> amplifier, Holder<Condition> attenuator, String id, String nameKey, double multiplier){
      if(multiplier > 1){
         passiveCondition(player, amplifier, id, nameKey, (float) (multiplier - 1), AttributeModifier.Operation.ADD_VALUE);
      }else{
         passiveCondition(player, attenuator, id, nameKey, (float) (1 - Math.max(0, multiplier)), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
      }
   }

   // Lightning heals nothing and hurts nothing, it charges the player instead and starts them over as fresh copper
   public static void stormStrike(ServerPlayer player, LightningBolt bolt){
      PlayerArchetypeData profile = AncestralArchetypes.profile(player);
      if(bolt.getUUID().equals(profile.getLastStormBolt())) return; // A bolt hits for several ticks
      profile.setLastStormBolt(bolt.getUUID());
      // The health oxidation was giving is held as absorption instead of being lost the moment the player is reset
      float lostHealth = profile.getOxidationHealthBonus(player);
      profile.setOxidation(0.0);

      MinecraftServer server = player.level().getServer();
      int strengthTime = ArchetypeConfig.getInt(player, ArchetypeRegistry.STORM_CHARGED_STRENGTH_DURATION);
      int speedTime = ArchetypeConfig.getInt(player, ArchetypeRegistry.STORM_CHARGED_SPEED_DURATION);
      int shieldTime = ArchetypeConfig.getInt(player, ArchetypeRegistry.STORM_CHARGED_SHIELD_DURATION);

      if(strengthTime > 0){
         Conditions.addCondition(server, player, new ConditionInstance(
               Conditions.MIGHT, AncestralArchetypes.archetypesId("storm_charged_might"), strengthTime,
               ArchetypeConfig.getFloat(player, ArchetypeRegistry.STORM_CHARGED_STRENGTH_MODIFIER), true, particles(true), false,
               AttributeModifier.Operation.ADD_VALUE, null, conditionName("storm_charged", player)));
      }
      if(speedTime > 0){
         Conditions.addCondition(server, player, new ConditionInstance(
               Conditions.CELERITY, AncestralArchetypes.archetypesId("storm_charged_speed"), speedTime,
               ArchetypeConfig.getFloat(player, ArchetypeRegistry.STORM_CHARGED_SPEED_MODIFIER), true, particles(true), false,
               AttributeModifier.Operation.ADD_VALUE, null, conditionName("storm_charged", player)));
      }
      if(shieldTime > 0 && lostHealth > 0){
         float curAbs = player.getAbsorptionAmount();
         BorisLib.addTickTimerCallback(new StormShieldCallback(shieldTime, player, lostHealth));
         MinecraftUtils.addMaxAbsorption(player, AncestralArchetypes.archetypesId(ArchetypeRegistry.STORM_CHARGED.id()), lostHealth);
         player.setAbsorptionAmount(curAbs + lostHealth);
      }
      player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + player.getBbHeight() / 2, player.getZ(), 40, 0.4, 0.5, 0.4, 0.3);
   }

   // Items whose tooltip gets extra lore for some archetype
   public static boolean hasCustomTooltip(ItemStack stack){
      if(stack.isEmpty()) return false;
      return ArchetypeRegistry.TUFF_FOODS.containsKey(stack.getItem())
            || ArchetypeRegistry.COPPER_FOODS.containsKey(stack.getItem())
            || ArchetypeRegistry.IRON_FOODS.containsKey(stack.getItem())
            || stack.is(ArchetypeRegistry.SLIME_GROW_ITEMS)
            || stack.is(ArchetypeRegistry.MAGMA_CUBE_GROW_ITEMS)
            || stack.is(ArchetypeRegistry.SULFUR_GROW_ITEMS)
            || stack.is(ArchetypeRegistry.FISH_LOVER_FOODS)
            || stack.is(ArchetypeRegistry.OXIDIZED_COPPER_FOODS)
            || stack.is(ArchetypeRegistry.WEATHERED_COPPER_FOODS)
            || stack.is(ArchetypeRegistry.EXPOSED_COPPER_FOODS)
            || stack.is(ArchetypeRegistry.SCRAPE_OXIDATION_ITEMS)
            || stack.is(Items.WARPED_FUNGUS)
            || stack.is(Items.HONEYCOMB)
            || stack.is(Items.GLOW_BERRIES)
            || stack.is(Items.SWEET_BERRIES)
            || ArchetypeRegistry.METAMORPH_ITEMS.values().stream().anyMatch(stack::is);
   }

   // Marks the player's stacks with custom tooltips as unsent, so the next sync rebuilds them
   public static void refreshTooltips(ServerPlayer player){
      refreshTooltips(player.inventoryMenu);
      if(player.containerMenu != player.inventoryMenu) refreshTooltips(player.containerMenu);
   }

   private static void refreshTooltips(AbstractContainerMenu menu){
      for(int i = 0; i < menu.slots.size(); i++){
         if(hasCustomTooltip(menu.getSlot(i).getItem())){
            menu.setRemoteSlot(i, ItemStack.EMPTY);
         }
      }
   }

   public static void addMetamorphHelmetTags(ItemStack stack, MetamorphTypes type){
      if(stack.isEmpty()) return;
      try{
         if(type == null){
            removeMetamorphHelmetTags(stack);
            return;
         }
         Identifier modelId = type.getBlock().asItem().getDefaultInstance().get(DataComponents.ITEM_MODEL);
         if(Objects.equals(stack.get(DataComponents.ITEM_MODEL), modelId)) return;
         if(archetypes$ITEM_DATA.getStringProperty(stack, METAMORPH_HIDDEN_ASSET).isEmpty()){
            if(stack.has(DataComponents.EQUIPPABLE)){
               Equippable equip = stack.get(DataComponents.EQUIPPABLE);
               if(equip.assetId().isPresent()){
                  archetypes$ITEM_DATA.putProperty(stack, METAMORPH_HIDDEN_ASSET, equip.assetId().get().identifier().toString());
                  DynamicOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, BorisLib.SERVER.registryAccess());
                  CompoundTag tag = (CompoundTag) Equippable.CODEC.encodeStart(ops, equip).getOrThrow();
                  tag.remove("asset_id");
                  stack.set(DataComponents.EQUIPPABLE, Equippable.CODEC.parse(ops, tag).getOrThrow());
               }
            }
         }
         if(archetypes$ITEM_DATA.getStringProperty(stack, METAMORPH_HIDDEN_MODEL).isEmpty()){
            archetypes$ITEM_DATA.putProperty(stack, METAMORPH_HIDDEN_MODEL, stack.get(DataComponents.ITEM_MODEL).toString());
         }
         archetypes$ITEM_DATA.putProperty(stack, METAMORPH_HELMET_TYPE, type.toString());
         archetypes$ITEM_DATA.putProperty(stack, METAMORPH_VISIBLE_MODEL, modelId.toString());
         stack.set(DataComponents.ITEM_MODEL, modelId);
      }catch(Exception e){
         AncestralArchetypes.LOGGER.error("Error setting metamorph helmet tags: {} {}", stack.toString(), type.toString());
      }
   }
   
   public static void removeMetamorphHelmetTags(ItemStack stack){
      if(stack.isEmpty()) return;
      String hiddenHelmetModel = archetypes$ITEM_DATA.getStringProperty(stack, METAMORPH_HIDDEN_MODEL);
      if(hiddenHelmetModel.isEmpty()) return;
      String assetId = archetypes$ITEM_DATA.getStringProperty(stack, METAMORPH_HIDDEN_ASSET);
      stack.set(DataComponents.ITEM_MODEL, Identifier.parse(hiddenHelmetModel));
      if(stack.has(DataComponents.EQUIPPABLE) && !assetId.isEmpty()){
         try{
            Equippable equip = stack.get(DataComponents.EQUIPPABLE);
            DynamicOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, BorisLib.SERVER.registryAccess());
            CompoundTag tag = (CompoundTag) Equippable.CODEC.encodeStart(ops, equip).getOrThrow();
            tag.putString("asset_id", assetId);
            stack.set(DataComponents.EQUIPPABLE, Equippable.CODEC.parse(ops, tag).getOrThrow());
         }catch(Exception e){
            AncestralArchetypes.LOGGER.error("Error decoding metamorph helmet asset id: {}", assetId);
         }
      }
      archetypes$ITEM_DATA.removeProperty(stack, METAMORPH_HIDDEN_MODEL);
      archetypes$ITEM_DATA.removeProperty(stack, METAMORPH_VISIBLE_MODEL);
      archetypes$ITEM_DATA.removeProperty(stack, METAMORPH_HIDDEN_ASSET);
      archetypes$ITEM_DATA.removeProperty(stack, METAMORPH_HELMET_TYPE);
   }
   
   public static void addGlow(ServerPlayer viewer, Entity target, TeamColor color){
      String teamName = "glow_" + viewer.getStringUUID() + "_" + target.getId();
      PlayerTeam team = new PlayerTeam(new Scoreboard(), teamName);
      team.setColor(Optional.of(color));
      team.setAllowFriendlyFire(true);
      team.setSeeFriendlyInvisibles(false);
      team.getPlayers().add(target.getScoreboardName());
      byte flags = target.getEntityData().get(EntityAccessor.getFLAGS());
      byte glowing = (byte) (flags | (1 << 6));
      List<SynchedEntityData.DataValue<?>> entries = List.of(SynchedEntityData.DataValue.create(EntityAccessor.getFLAGS(), glowing));
      viewer.connection.send(new ClientboundSetEntityDataPacket(target.getId(), entries));
      viewer.connection.send(ClientboundSetPlayerTeamPacket.createRemovePacket(team));
      viewer.connection.send(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team, true));
   }
   
   public static void removeGlow(ServerPlayer viewer, Entity target){
      if((target instanceof LivingEntity living && living.isDeadOrDying()) || target.isRemoved()) return;
      String teamName = "glow_" + viewer.getStringUUID() + "_" + target.getId();
      PlayerTeam team = new PlayerTeam(new Scoreboard(), teamName);
      byte flags = target.getEntityData().get(EntityAccessor.getFLAGS());
      viewer.connection.send(ClientboundSetPlayerTeamPacket.createRemovePacket(team));
      viewer.connection.send(new ClientboundSetEntityDataPacket(target.getId(), List.of(SynchedEntityData.DataValue.create(EntityAccessor.getFLAGS(), flags))));
   }
   
   public static boolean shouldProcSkiddish(ServerPlayer player){
      double range = ArchetypeConfig.getDouble(player, ArchetypeRegistry.SKIDDISH_RANGE);
      boolean allyUnteamedWithRogue = ArchetypeConfig.getBoolean(player, ArchetypeRegistry.SKIDDISH_ALLY_UNTEAMED_WITH_ROGUE);
      boolean allyTeamedWithRogue = ArchetypeConfig.getBoolean(player, ArchetypeRegistry.SKIDDISH_ALLY_TEAMED_WITH_ROGUE);
      boolean allyUnteamedWithTeamed = ArchetypeConfig.getBoolean(player, ArchetypeRegistry.SKIDDISH_ALLY_UNTEAMED_WITH_TEAMED);
      
      PlayerTeam myTeam = player.getTeam();
      List<ServerPlayer> players = player.level().getPlayers(other -> {
         if(other.getUUID().equals(player.getUUID())) return false;
         if(other.distanceTo(player) > range) return false;
         return true;
      });
      for(ServerPlayer other : players){
         PlayerTeam otherTeam = other.getTeam();
         if(myTeam != null){
            if(otherTeam == null && !allyTeamedWithRogue){
               return true;
            }else if(otherTeam != null && !otherTeam.isAlliedTo(myTeam)){
               return true;
            }
         }else{
            if(otherTeam == null && !allyUnteamedWithRogue){
               return true;
            }else if(otherTeam != null && !allyUnteamedWithTeamed){
               return true;
            }
         }
      }
      return false;
   }
   
   public static Pair<Integer, Integer> getNearbyPackHunterAllies(ServerPlayer player){
      double range = ArchetypeConfig.getDouble(player, ArchetypeRegistry.PACK_HUNTER_RANGE);
      boolean allyUnteamedWithRogue = ArchetypeConfig.getBoolean(player, ArchetypeRegistry.PACK_HUNTER_ALLY_UNTEAMED_WITH_ROGUE);
      boolean allyTeamedWithRogue = ArchetypeConfig.getBoolean(player, ArchetypeRegistry.PACK_HUNTER_ALLY_TEAMED_WITH_ROGUE);
      boolean allyUnteamedWithTeamed = ArchetypeConfig.getBoolean(player, ArchetypeRegistry.PACK_HUNTER_ALLY_UNTEAMED_WITH_TEAMED);
      
      PlayerTeam myTeam = player.getTeam();
      List<ServerPlayer> players = player.level().getPlayers(other -> {
         if(other.getUUID().equals(player.getUUID())) return false;
         if(other.distanceTo(player) > range) return false;
         PlayerTeam otherTeam = other.getTeam();
         if(myTeam != null){
            if(otherTeam == null){
               return allyTeamedWithRogue;
            }else{
               return otherTeam.isAlliedTo(myTeam);
            }
         }else{
            if(otherTeam == null){
               return allyUnteamedWithRogue;
            }else{
               return allyUnteamedWithTeamed;
            }
         }
      });
      
      int nonPackHunter = 0;
      int packHunter = 0;
      for(ServerPlayer other : players){
         if(AncestralArchetypes.profile(other).hasAbility(ArchetypeRegistry.PACK_HUNTER)){
            packHunter++;
         }else{
            nonPackHunter++;
         }
      }
      return new Pair<>(packHunter, nonPackHunter);
   }
}
