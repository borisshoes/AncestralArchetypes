package net.borisshoes.ancestralarchetypes.mixins;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Pair;
import net.borisshoes.ancestralarchetypes.ArchetypeConfig;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.PlayerArchetypeData;
import net.borisshoes.ancestralarchetypes.callbacks.GlowBerryShieldCallback;
import net.borisshoes.ancestralarchetypes.callbacks.WaxShieldCallback;
import net.borisshoes.ancestralarchetypes.misc.ArchetypeUtils;
import net.borisshoes.ancestralarchetypes.misc.MetamorphTypes;
import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.conditions.ConditionInstance;
import net.borisshoes.borislib.conditions.Conditions;
import net.borisshoes.borislib.utils.MinecraftUtils;
import net.borisshoes.borislib.utils.SoundUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.*;

@Mixin(Item.class)
public class ItemMixin {
   
   @Inject(method = "finishUsingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/Consumable;onConsume(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"), cancellable = true)
   private void archetypes$onFinishUsing(ItemStack stack, Level world, LivingEntity user, CallbackInfoReturnable<ItemStack> cir, @Local Consumable component){
      if(user instanceof ServerPlayer playerEntity){
         PlayerArchetypeData profile = profile(playerEntity);
         HashMap<Item, Pair<Float, Integer>> map = null;
         float healthMod = 1.0f;

         // Scraping wears the axe down instead of using it up
         if(profile.hasAbility(ArchetypeRegistry.OXIDIZES) && stack.is(ArchetypeRegistry.SCRAPE_OXIDATION_ITEMS) && !(profile.hasAbility(ArchetypeRegistry.IRON_EATER) && ArchetypeRegistry.IRON_FOODS.containsKey(stack.getItem()))){
            profile.setOxidation(profile.getOxidation() - ArchetypeConfig.getDouble(playerEntity, ArchetypeRegistry.SCRAPE_OXIDATION_AMOUNT));
            int durabilityCost = ArchetypeConfig.getInt(playerEntity, ArchetypeRegistry.SCRAPE_DURABILITY_COST);
            if(durabilityCost > 0 && stack.getMaxDamage() > 0){
               stack.hurtAndBreak(durabilityCost, playerEntity, playerEntity.getUsedItemHand());
            }
            playerEntity.level().sendParticles(ParticleTypes.SCRAPE, playerEntity.getX(), playerEntity.getY() + playerEntity.getBbHeight() / 2, playerEntity.getZ(), 20, 0.3, 0.4, 0.3, 0.1);
            SoundUtils.playSound(playerEntity.level(), playerEntity.blockPosition(), SoundEvents.AXE_SCRAPE.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
            cir.setReturnValue(stack);
            playerEntity.connection.send(new ClientboundContainerSetSlotPacket(playerEntity.inventoryMenu.containerId, playerEntity.inventoryMenu.incrementStateId(), playerEntity.getUsedItemHand() == InteractionHand.MAIN_HAND ? 36 + playerEntity.getInventory().getSelectedSlot() : 45, playerEntity.getItemInHand(playerEntity.getUsedItemHand())));
            return;
         }

         if(ArchetypeRegistry.TUFF_FOODS.containsKey(stack.getItem())){
            if(profile.hasAbility(ArchetypeRegistry.TUFF_EATER)){
               map = ArchetypeRegistry.TUFF_FOODS;
               healthMod = (float) ArchetypeConfig.getDouble(playerEntity, ArchetypeRegistry.TUFF_FOOD_HEALTH_MODIFIER);
            }
         }
         if(ArchetypeRegistry.COPPER_FOODS.containsKey(stack.getItem())){
            if(profile.hasAbility(ArchetypeRegistry.COPPER_EATER)){
               map = ArchetypeRegistry.COPPER_FOODS;
               healthMod = (float) ArchetypeConfig.getDouble(playerEntity, ArchetypeRegistry.COPPER_FOOD_HEALTH_MODIFIER);
            }
         }
         if(ArchetypeRegistry.IRON_FOODS.containsKey(stack.getItem())){
            if(profile.hasAbility(ArchetypeRegistry.IRON_EATER)){
               map = ArchetypeRegistry.IRON_FOODS;
               healthMod = (float) ArchetypeConfig.getDouble(playerEntity, ArchetypeRegistry.IRON_FOOD_HEALTH_MODIFIER);
            }
         }
         
         if(map != null){
            Pair<Float, Integer> pair = map.get(stack.getItem());
            playerEntity.heal(pair.getFirst() * healthMod);
            world.playSound(null, playerEntity.getX(), playerEntity.getY(), playerEntity.getZ(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 0.5f, Mth.randomBetween(playerEntity.getRandom(), 0.9f, 1.0f));
         }

         if(profile.hasAbility(ArchetypeRegistry.OXIDIZES)){
            Pair<Double, Integer> boost = ArchetypeRegistry.oxidationFoodBoost(profile, stack);
            if(boost != null) profile.boostOxidation(boost.getFirst(), boost.getSecond());
         }

         if((profile.hasAbility(ArchetypeRegistry.SLIME_TOTEM) && stack.is(ArchetypeRegistry.SLIME_GROW_ITEMS))
               || (profile.hasAbility(ArchetypeRegistry.MAGMA_TOTEM) && stack.is(ArchetypeRegistry.MAGMA_CUBE_GROW_ITEMS))
               || (profile.hasAbility(ArchetypeRegistry.SULFUR_TOTEM) && stack.is(ArchetypeRegistry.SULFUR_GROW_ITEMS))){
            profile.changeDeathReductionSizeLevel(playerEntity, true);
            playerEntity.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, playerEntity.getX(), playerEntity.getY() + playerEntity.getBbHeight() / 2, playerEntity.getZ(), 100, 0.15, 0.15, 0.15, 0.3);
            playerEntity.makeSound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED);
         }
         
         if(profile.hasAbility(ArchetypeRegistry.FUNGUS_SPEED_BOOST) && stack.is(Items.WARPED_FUNGUS)){
            float speedBoost = ArchetypeConfig.getFloat(playerEntity, ArchetypeRegistry.FUNGUS_SPEED_BOOST_MULTIPLIER);
            int speedTime = ArchetypeConfig.getInt(playerEntity, ArchetypeRegistry.FUNGUS_SPEED_BOOST_DURATION);
            
            if(speedTime > 0){
               Conditions.addCondition(playerEntity.level().getServer(), playerEntity, new ConditionInstance(
                     Conditions.CELERITY,
                     archetypesId("fungus_speed"),
                     speedTime, speedBoost,
                     true, ArchetypeUtils.particles(true), false,
                     AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("fungus_speed", playerEntity)));
            }
         }
         
         if(profile.hasAbility(ArchetypeRegistry.BERRY_EATER) && stack.is(Items.SWEET_BERRIES)){
            int damageTime = ArchetypeConfig.getInt(playerEntity, ArchetypeRegistry.BERRY_EATER_SWEET_STRENGTH_DURATION);
            int regenTime = ArchetypeConfig.getInt(playerEntity, ArchetypeRegistry.BERRY_EATER_SWEET_REGEN_DURATION);
            float damageBoost = ArchetypeConfig.getFloat(playerEntity, ArchetypeRegistry.BERRY_EATER_SWEET_STRENGTH);
            float regenRate = ArchetypeConfig.getFloat(playerEntity, ArchetypeRegistry.BERRY_EATER_SWEET_REGEN_RATE);
            
            if(damageTime > 0){
               Conditions.addCondition(playerEntity.level().getServer(), playerEntity, new ConditionInstance(
                     Conditions.MIGHT,
                     archetypesId("sweet_berry_might"),
                     damageTime, damageBoost,
                     true, ArchetypeUtils.particles(true), false,
                     AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("sweet_berry", playerEntity)));
            }
            
            if(regenTime > 0){
               Conditions.addCondition(playerEntity.level().getServer(), playerEntity, new ConditionInstance(
                     Conditions.REJUVENATION,
                     archetypesId("sweet_berry_regen"),
                     regenTime, regenRate * 20, // Config is health per tick, Rejuvenation is health per second
                     true, ArchetypeUtils.particles(true), false,
                     AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("sweet_berry", playerEntity)));
            }
         }
         
         if(profile.hasAbility(ArchetypeRegistry.BERRY_EATER) && stack.is(Items.GLOW_BERRIES)){
            int speedTime = ArchetypeConfig.getInt(playerEntity, ArchetypeRegistry.BERRY_EATER_GLOW_SPEED_DURATION);
            int absTime = ArchetypeConfig.getInt(playerEntity, ArchetypeRegistry.BERRY_EATER_GLOW_ABSORPTION_DURATION);
            float speedBoost = ArchetypeConfig.getFloat(playerEntity, ArchetypeRegistry.BERRY_EATER_GLOW_SPEED);
            float absAmount = ArchetypeConfig.getFloat(playerEntity, ArchetypeRegistry.BERRY_EATER_GLOW_ABSORPTION);
            
            if(speedTime > 0){
               Conditions.addCondition(playerEntity.level().getServer(), playerEntity, new ConditionInstance(
                     Conditions.CELERITY,
                     archetypesId("glow_berry_speed"),
                     speedTime, speedBoost,
                     true, ArchetypeUtils.particles(true), false,
                     AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("glow_berry", playerEntity)));
            }
            
            float curAbs = playerEntity.getAbsorptionAmount();
            float addedAbs = absAmount;
            BorisLib.addTickTimerCallback(new GlowBerryShieldCallback(absTime, playerEntity, addedAbs));
            MinecraftUtils.addMaxAbsorption(playerEntity, archetypesId(ArchetypeRegistry.BERRY_EATER.id()), addedAbs);
            playerEntity.setAbsorptionAmount((curAbs + addedAbs));
         }
         
         if(stack.is(Items.HONEYCOMB) && (profile.hasAbility(ArchetypeRegistry.WAX_SHIELD) || profile.hasAbility(ArchetypeRegistry.OXIDIZES))){
            SoundUtils.playSongToPlayer(playerEntity, SoundEvents.AXE_WAX_OFF, 0.5f, 1.8f);

            if(profile.hasAbility(ArchetypeRegistry.WAX_SHIELD)){
               double maxAbs = ArchetypeConfig.getDouble(playerEntity, ArchetypeRegistry.WAX_SHIELD_MAX_HEALTH);
               float curAbs = playerEntity.getAbsorptionAmount();
               // Players with Oxidizes can eat honeycomb at full absorption for the oxidation pause, so the shield only tops up to the max
               float addedAbs = (float) Math.min(maxAbs - curAbs, ArchetypeConfig.getDouble(playerEntity, ArchetypeRegistry.WAX_SHIELD_HEALTH) * profile.getWaxShieldHealthMultiplier());
               if(addedAbs > 0){
                  int duration = (int) Math.max(1, Math.round(ArchetypeConfig.getInt(playerEntity, ArchetypeRegistry.WAX_SHIELD_DURATION) * profile.getWaxShieldDurationMultiplier()));
                  BorisLib.addTickTimerCallback(new WaxShieldCallback(duration, playerEntity, addedAbs));
                  MinecraftUtils.addMaxAbsorption(playerEntity, archetypesId(ArchetypeRegistry.WAX_SHIELD.id()), addedAbs);
                  playerEntity.setAbsorptionAmount((curAbs + addedAbs));
               }
            }

            if(profile.hasAbility(ArchetypeRegistry.OXIDIZES)){
               profile.setOxidationPauseTicks(ArchetypeConfig.getInt(playerEntity, ArchetypeRegistry.WAX_OXIDATION_PAUSE_DURATION));
            }
         }

         if(profile.hasAbility(ArchetypeRegistry.FISH_LOVER) && stack.is(ArchetypeRegistry.FISH_LOVER_FOODS)){
            int regenTime = ArchetypeConfig.getInt(playerEntity, ArchetypeRegistry.FISH_LOVER_DURATION);
            float regenRate = ArchetypeConfig.getFloat(playerEntity, ArchetypeRegistry.FISH_LOVER_REGENERATION);

            if(regenTime > 0){
               Conditions.addCondition(playerEntity.level().getServer(), playerEntity, new ConditionInstance(
                     Conditions.REJUVENATION,
                     archetypesId("fish_lover_regen"),
                     regenTime, regenRate * 20, // Config is health per tick, Rejuvenation is health per second
                     true, ArchetypeUtils.particles(true), false,
                     AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("fish_lover", playerEntity)));
            }
         }
         
         if(profile.hasAbility(ArchetypeRegistry.CHOCOLATE_ALLERGY) && stack.is(ArchetypeRegistry.CHOCOLATE_ALLERGY_FOODS)){
            playerEntity.addEffect(new MobEffectInstance(MobEffects.POISON, ArchetypeConfig.getInt(playerEntity, ArchetypeRegistry.CHOCOLATE_ALLERGY_DURATION), ArchetypeConfig.getInt(playerEntity, ArchetypeRegistry.CHOCOLATE_ALLERGY_AMPLIFIER), true, true, true), playerEntity);
         }
         
         if(profile.hasAbility(ArchetypeRegistry.HURT_BY_WATER) && stack.has(DataComponents.POTION_CONTENTS) && !playerEntity.hasEffect(MobEffects.WATER_BREATHING)){
            PotionContents potions = stack.get(DataComponents.POTION_CONTENTS);
            if(potions.potion().isPresent() && potions.potion().get().equals(Potions.WATER)){
               playerEntity.hurtServer(playerEntity.level(), world.damageSources().drown(), (float) ArchetypeConfig.getDouble(playerEntity, ArchetypeRegistry.HURT_BY_WATER_SWIM_DAMAGE));
               world.playSound(null, playerEntity.getX(), playerEntity.getY(), playerEntity.getZ(), SoundEvents.GENERIC_BURN, playerEntity.getSoundSource(), 0.4F, 2.0F + playerEntity.getRandom().nextFloat() * 0.4F);
            }
         }
         
         if(profile.hasAbility(ArchetypeRegistry.METAMORPH)){
            for(Map.Entry<MetamorphTypes, TagKey<Item>> entry : ArchetypeRegistry.METAMORPH_ITEMS.entrySet()){
               if(stack.is(entry.getValue())){
                  profile.metamorph(entry.getKey(), playerEntity);
                  SoundUtils.playSongToPlayer(playerEntity, SoundEvents.HONEY_DRINK, 0.5f, 1.3f);
                  user.gameEvent(GameEvent.EQUIP);
                  cir.setReturnValue(stack);
                  playerEntity.connection.send(new ClientboundContainerSetSlotPacket(playerEntity.inventoryMenu.containerId, playerEntity.inventoryMenu.incrementStateId(), playerEntity.getUsedItemHand() == InteractionHand.MAIN_HAND ? 36 + playerEntity.getInventory().getSelectedSlot() : 45, playerEntity.getItemInHand(playerEntity.getUsedItemHand())));
                  return;
               }
            }
         }
      }
   }
}
