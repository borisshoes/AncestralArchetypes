package net.borisshoes.ancestralarchetypes.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import net.borisshoes.ancestralarchetypes.AncestralArchetypes;
import net.borisshoes.ancestralarchetypes.ArchetypeAbility;
import net.borisshoes.ancestralarchetypes.ArchetypeConfig;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.PlayerArchetypeData;
import net.borisshoes.ancestralarchetypes.gui.MountInventoryGui;
import net.borisshoes.ancestralarchetypes.items.AbilityItem;
import net.borisshoes.ancestralarchetypes.misc.ArchetypeUtils;
import net.borisshoes.ancestralarchetypes.misc.MetamorphTypes;
import net.borisshoes.borislib.conditions.ConditionInstance;
import net.borisshoes.borislib.conditions.Conditions;
import net.borisshoes.borislib.gui.GraphicalItem;
import net.borisshoes.borislib.utils.MinecraftUtils;
import net.borisshoes.borislib.utils.SoundUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatEntry;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.UUID;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.*;

@Mixin(value = LivingEntity.class)
public abstract class LivingEntityMixin {
   
   @Shadow
   public abstract void makeSound(@Nullable SoundEvent sound);
   
   @Shadow
   public abstract void remove(Entity.RemovalReason reason);
   
   @Inject(method = "onEquipItem", at = @At("HEAD"), cancellable = true)
   private void archetypes$equipSoundSpam(EquipmentSlot slot, ItemStack oldStack, ItemStack newStack, CallbackInfo ci){
      if(oldStack.getItem() instanceof AbilityItem && newStack.getItem() instanceof AbilityItem){
         ci.cancel();
      }
   }
   
   @ModifyReturnValue(method = "shouldDropExperience", at = @At("RETURN"))
   private boolean archetypes$mountDropsXP(boolean original){
      if(!original) return false;
      LivingEntity entity = (LivingEntity) (Object) this;
      List<String> tags = entity.entityTags().stream().filter(s -> s.contains("$" + MOD_ID + ".spirit_mount")).toList();
      if(!tags.isEmpty()) return false;
      return original;
   }
   
   @ModifyReturnValue(method = "shouldDropLoot", at = @At("RETURN"))
   private boolean archetypes$mountDropsLoot(boolean original){
      if(!original) return false;
      LivingEntity entity = (LivingEntity) (Object) this;
      List<String> tags = entity.entityTags().stream().filter(s -> s.contains("$" + MOD_ID + ".spirit_mount")).toList();
      if(!tags.isEmpty()) return false;
      return original;
   }
   
   // Player#isHurt is gone in 26.4, food regeneration checks LivingEntity#canHealNaturally instead
   @ModifyReturnValue(method = "canHealNaturally", at = @At("RETURN"))
   private boolean archetypes$canFoodHeal(boolean original){
      if(!original) return false;
      LivingEntity entity = (LivingEntity) (Object) this;
      if(entity.level().isClientSide() || !(entity instanceof ServerPlayer serverPlayer)) return original;
      PlayerArchetypeData profile = profile(serverPlayer);
      if(profile.hasAbility(ArchetypeRegistry.NO_REGEN)) return false;
      return original;
   }
   
   @Inject(method = "remove", at = @At("HEAD"))
   private void archetypes$removeMount(Entity.RemovalReason reason, CallbackInfo ci){
      LivingEntity entity = (LivingEntity) (Object) this;
      List<String> tags = entity.entityTags().stream().filter(s -> s.contains("$" + MOD_ID + ".spirit_mount")).toList();
      if(tags.isEmpty()) return;
      
      if(entity instanceof OwnableEntity tameable && tameable.getOwner() instanceof ServerPlayer player && entity.level() instanceof ServerLevel entityWorld){
         PlayerArchetypeData profile = profile(player);
         ArchetypeAbility ability = AncestralArchetypes.abilityFromTag(tags.getFirst());
         
         if(ability != null){
            UUID mountId = profile.getMountEntity(ability);
            if(mountId != null && entity.getUUID().equals(mountId)){
               if(reason == Entity.RemovalReason.KILLED){
                  profile.setMountHealth(ability, 0);
                  profile.setAbilityCooldown(ability, ArchetypeConfig.getInt(player, ArchetypeRegistry.SPIRIT_MOUNT_KILL_COOLDOWN));
               }
               player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.spirit_mount_unsummon").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
            }
         }
      }
   }
   
   @Inject(method = "tick", at = @At("HEAD"))
   private void archetypes$tickMount(CallbackInfo ci){
      LivingEntity entity = (LivingEntity) (Object) this;
      List<String> tags = entity.entityTags().stream().filter(s -> s.contains("$" + MOD_ID + ".spirit_mount")).toList();
      if(tags.isEmpty()) return;
      if(entity instanceof Animal animal){
         if(animal.getInLoveTime() > 0){
            animal.setInLoveTime(0);
         }
      }
      
      boolean remove = false;
      block:
      {
         if(!(entity instanceof OwnableEntity tameable) || !(tameable.getOwner() instanceof ServerPlayer player) || !(entity.level() instanceof ServerLevel entityWorld)){
            remove = true;
            break block;
         }
         
         remove = !player.level().dimension().identifier().equals(entityWorld.dimension().identifier());
         PlayerArchetypeData profile = profile(player);
         ArchetypeAbility ability = AncestralArchetypes.abilityFromTag(tags.getFirst());
         if(!profile.hasAbility(ability)){
            remove = true;
            break block;
         }
         if(entity.getControllingPassenger() != null && !entity.getControllingPassenger().equals(tameable.getOwner()))
            entity.ejectPassengers();
         List<Entity> passengers = entity.getPassengers();
         for(Entity passenger : passengers){
            if(passenger instanceof ServerPlayer otherPlayer){
               if(otherPlayer.containerMenu instanceof HorseInventoryMenu){
                  otherPlayer.closeContainer();
                  if(tags.getFirst().contains(ArchetypeRegistry.DONKEY_SPIRIT_MOUNT.id())){
                     MountInventoryGui gui = new MountInventoryGui(player, profile.getMountInventory());
                     gui.open();
                  }else{
                     SimpleGui gui = new SimpleGui(MenuType.HOPPER, player, false);
                     for(int i = 0; i < gui.getSize(); i++){
                        gui.setSlot(i, GuiElementBuilder.from(GraphicalItem.with(GraphicalItem.BLACK)).hideTooltip());
                     }
                     gui.setTitle(Component.translatable("container.inventory"));
                     gui.open();
                  }
                  
               }
            }
         }
         
         if(ability == null || player.distanceTo(entity) > 64){
            remove = true;
            break block;
         }
         UUID mountId = profile.getMountEntity(ability);
         if(mountId == null || !mountId.equals(entity.getUUID())){
            remove = true;
         }
      }
      
      if(remove){
         entity.discard();
      }else if(entity.tickCount % 100 == 0){
         entity.heal((float) ArchetypeConfig.getDouble(entity, ArchetypeRegistry.SPIRIT_MOUNT_REGENERATION_RATE));
      }
   }
   
   @ModifyReturnValue(method = "checkTotemDeathProtection", at = @At("RETURN"))
   private boolean archetypes$deathProtector(boolean original){
      LivingEntity entity = (LivingEntity) (Object) this;
      if(original) return true;
      
      if(entity instanceof ServerPlayer player){
         PlayerArchetypeData profile = profile(player);
         if(profile.getMetamorph() == MetamorphTypes.TNT && profile.canMetamorphTntDeathShield()){
            profile.metamorphIgniteDeath(player);
            player.setHealth(1.0f);
            return true;
         }
         if(profile.isMetamorphed()) return original;
         if(profile.hasAbility(ArchetypeRegistry.MAGMA_TOTEM) && profile.getDeathReductionSizeLevel() <= 1){
            profile.changeDeathReductionSizeLevel(player, false);
            player.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + player.getBbHeight() / 2, player.getZ(), 100, 0.15, 0.15, 0.15, 0.3);
            makeSound(SoundEvents.ZOMBIE_VILLAGER_CURE);
            return true;
         }else if(profile.hasAbility(ArchetypeRegistry.SLIME_TOTEM) && profile.getDeathReductionSizeLevel() <= 1){
            profile.changeDeathReductionSizeLevel(player, false);
            player.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + player.getBbHeight() / 2, player.getZ(), 100, 0.15, 0.15, 0.15, 0.3);
            makeSound(SoundEvents.ZOMBIE_VILLAGER_CURE);
            return true;
         }else if(profile.hasAbility(ArchetypeRegistry.SULFUR_TOTEM) && profile.getDeathReductionSizeLevel() <= 0){
            profile.changeDeathReductionSizeLevel(player, false);
            player.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + player.getBbHeight() / 2, player.getZ(), 100, 0.15, 0.15, 0.15, 0.3);
            makeSound(SoundEvents.ZOMBIE_VILLAGER_CURE);
            return true;
         }
      }
      return original;
   }
   
   @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
   private void archetypes$damage(ServerLevel world, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir){
      LivingEntity entity = (LivingEntity) (Object) this;
      
      if(entity instanceof ServerPlayer player){
         PlayerArchetypeData profile = profile(player);
         if(profile.hasAbility(ArchetypeRegistry.STORM_CHARGED) && source.is(DamageTypeTags.IS_LIGHTNING)){
            cir.setReturnValue(false);
            return;
         }else if(profile.hasAbility(ArchetypeRegistry.NO_FALL_DAMAGE) && source.is(DamageTypeTags.IS_FALL)){
            cir.setReturnValue(false);
            return;
         }else if(profile.hasAbility(ArchetypeRegistry.BOUNCY) && source.is(DamageTypeTags.IS_FALL) && !player.isShiftKeyDown()){
            cir.setReturnValue(false);
            return;
         }
         
         if(profile.getMetamorph() == MetamorphTypes.TNT && profile.getMetamorphFuseTime() <= 0){
            if(source.is(DamageTypeTags.IS_EXPLOSION)){
               profile.metamorphIgniteExplosion(player);
            }else if(source.is(DamageTypeTags.IS_FIRE)){
               profile.metamorphIgniteFire(player);
            }
         }else if(source.is(DamageTypeTags.BURN_FROM_STEPPING) && profile.getMetamorph() == MetamorphTypes.ICE){
            cir.setReturnValue(false);
            return;
         }
      }
   }
   
   @ModifyReturnValue(method = "canBeAffected", at = @At("RETURN"))
   private boolean archetypes$effectImmunity(boolean original, MobEffectInstance effect){
      LivingEntity entity = (LivingEntity) (Object) this;
      if(entity instanceof ServerPlayer player){
         PlayerArchetypeData profile = profile(player);
         if(profile.hasAbility(ArchetypeRegistry.ANTIVENOM) && effect.is(MobEffects.POISON)){
            return false;
         }else if(profile.hasAbility(ArchetypeRegistry.WITHERING) && effect.is(MobEffects.WITHER)){
            return false;
         }
      }
      return original;
   }
   
   @ModifyReturnValue(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"))
   private float archetypes$modifyDamage(float original, DamageSource source, float amount){
      float newReturn = original;
      LivingEntity entity = (LivingEntity) (Object) this;
      Entity attacker = source.getEntity();
      
      if(attacker instanceof ServerPlayer player){
         PlayerArchetypeData profile = profile(player);
         ItemStack weapon = source.getWeaponItem();
         
         if(profile.hasAbility(ArchetypeRegistry.SNEAK_ATTACK)){
            if(entity instanceof ServerPlayer target){
               Vec3 targetEyePos = target.getEyePosition();
               Vec3 targetRot = target.getForward();
               Vec3 attackerEyePos = player.getEyePosition();
               Vec3 eyeDiff = attackerEyePos.subtract(targetEyePos).normalize();
               double thresh = Math.cos(Math.toRadians(60));
               double dp = eyeDiff.dot(targetRot.normalize().reverse());
               boolean behind = dp >= thresh;
               if(behind){
                  newReturn *= (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.PLAYER_SNEAK_ATTACK_MODIFIER);
                  DustColorTransitionOptions particle = new DustColorTransitionOptions(0xee1c1c, 0x621313, 1.0f);
                  player.level().sendParticles(particle, entity.getX(), entity.getY() + entity.getBbHeight() / 2, entity.getZ(), 25, 0.25, 0.25, 0.25, 0.5);
               }
            }else{
               boolean foundAttacker = false;
               for(CombatEntry damageRecord : entity.getCombatTracker().entries){
                  if(player.equals(damageRecord.source().getEntity()) || player.equals(damageRecord.source().getDirectEntity())){
                     foundAttacker = true;
                     break;
                  }
               }
               if(!foundAttacker){
                  newReturn *= (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.MOB_SNEAK_ATTACK_MODIFIER);
                  DustColorTransitionOptions particle = new DustColorTransitionOptions(0xee1c1c, 0x621313, 1.0f);
                  player.level().sendParticles(particle, entity.getX(), entity.getY() + entity.getBbHeight() / 2, entity.getZ(), 25, 0.25, 0.25, 0.25, 0.5);
               }
            }
         }
      }
      
      if(entity instanceof ServerPlayer player){
         PlayerArchetypeData profile = profile(player);
         ItemStack weapon = source.getWeaponItem();
         
         if(profile.getMetamorph() == MetamorphTypes.WOOL && source.is(DamageTypeTags.IS_FALL)){
            newReturn *= (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.METAMORPH_WOOL_FALL_MODIFIER);
         }
         if(profile.getMetamorph() == MetamorphTypes.IRON && source.is(DamageTypeTags.IS_PROJECTILE)){
            newReturn *= (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.METAMORPH_IRON_PROJECTILE_MODIFIER);
         }
         if(profile.getMetamorph() == MetamorphTypes.IRON && source.is(DamageTypeTags.IS_EXPLOSION)){
            newReturn *= (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.METAMORPH_IRON_BLAST_MODIFIER);
         }
         if(profile.getMetamorph() == MetamorphTypes.NETHERITE && source.is(DamageTypeTags.IS_EXPLOSION)){
            newReturn *= (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.METAMORPH_NETHERITE_BLAST_MODIFIER);
         }
         
         if(profile.hasAbility(ArchetypeRegistry.IMPALE_VULNERABLE) && weapon != null){
            int impaleLvl = EnchantmentHelper.getItemEnchantmentLevel(MinecraftUtils.getEnchantment(Enchantments.IMPALING), weapon);
            newReturn += (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.IMPALE_VULNERABLE_MODIFIER) * impaleLvl;
         }
         if(profile.hasAbility(ArchetypeRegistry.SMITE_VULNERABLE) && weapon != null){
            int smiteLvl = EnchantmentHelper.getItemEnchantmentLevel(MinecraftUtils.getEnchantment(Enchantments.SMITE), weapon);
            newReturn += (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.SMITE_VULNERABLE_MODIFIER) * smiteLvl;
         }
         if(profile.hasAbility(ArchetypeRegistry.BANE_VULNERABLE) && weapon != null){
            int baneLvl = EnchantmentHelper.getItemEnchantmentLevel(MinecraftUtils.getEnchantment(Enchantments.BANE_OF_ARTHROPODS), weapon);
            newReturn += (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.BANE_VULNERABLE_MODIFIER) * baneLvl;
         }
         if(profile.hasAbility(ArchetypeRegistry.DAMAGED_BY_COLD) && source.is(DamageTypeTags.IS_FREEZING)){
            newReturn *= (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.COLD_DAMAGE_MODIFIER);
         }
         if(profile.hasAbility(ArchetypeRegistry.HALVED_FALL_DAMAGE) && source.is(DamageTypeTags.IS_FALL)){
            newReturn *= (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.FALL_DAMAGE_REDUCTION);
         }
         if(profile.hasAbility(ArchetypeRegistry.PROJECTILE_RESISTANT) && source.is(DamageTypeTags.IS_PROJECTILE)){
            newReturn *= (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.PROJECTILE_RESISTANT_REDUCTION);
         }
         if(profile.hasAbility(ArchetypeRegistry.FORTIFY) && profile.isFortifyActive() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)){
            newReturn *= (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.FORTIFY_DAMAGE_MODIFIER);
            SoundUtils.playSound(player.level(), player.blockPosition(), SoundEvents.HEAVY_CORE.stepSound().orElseThrow(), SoundSource.PLAYERS, 2f, player.getRandom().nextFloat() + 0.5F);
         }
         if(profile.hasAbility(ArchetypeRegistry.INSATIABLE) && source.is(DamageTypes.STARVE)){
            newReturn += (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.ADDED_STARVE_DAMAGE);
         }
         if(profile.hasAbility(ArchetypeRegistry.STUNNED_BY_DAMAGE) && amount > ArchetypeConfig.getDouble(player, ArchetypeRegistry.STARTLE_MIN_DAMAGE) && !source.is(ArchetypeRegistry.NO_STARTLE)){
            Conditions.addCondition(player.level().getServer(), player, new ConditionInstance(
                  Conditions.TORPOR, archetypesId("damage_stun"), ArchetypeConfig.getInt(player, ArchetypeRegistry.DAMAGE_STUN_DURATION), ArchetypeUtils.STUN_TORPOR,
                  true, ArchetypeUtils.particles(false), false,
                  AttributeModifier.Operation.ADD_VALUE, null, ArchetypeUtils.conditionName("damage_stun", player)));
         }
      }
      
      return newReturn;
   }
   
   
   @ModifyReturnValue(method = "getVisibilityPercent", at = @At("RETURN"))
   private double archetypes$attackRangeScale(double original, final ServerLevel serverLevel, final @Nullable Entity targetingEntity){
      LivingEntity livingEntity = (LivingEntity) (Object) this;
      if(!CONFIG.getBoolean(ArchetypeRegistry.IGNORED_BY_MOB_TYPE)) return original;
      if(livingEntity instanceof ServerPlayer player && targetingEntity != null){
         PlayerArchetypeData profile = profile(player);
         if(profile.getSubArchetype() != null && profile.getSubArchetype().getEntityType() != null && profile.getSubArchetype().getEntityType().equals(targetingEntity.getType())){
            return original * 0.01;
         }
      }
      return original;
   }
   
   @ModifyReturnValue(method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("RETURN"))
   private boolean archetypes$canTarget(boolean original, LivingEntity target){
      LivingEntity livingEntity = (LivingEntity) (Object) this;
      if(!CONFIG.getBoolean(ArchetypeRegistry.IGNORED_BY_MOB_TYPE)) return original;
      if(target instanceof ServerPlayer player){
         PlayerArchetypeData profile = profile(player);
         if(profile.getSubArchetype() != null && profile.getSubArchetype().getEntityType() != null && profile.getSubArchetype().getEntityType().equals(livingEntity.getType())){
            return false;
         }
      }
      return original;
   }
}
