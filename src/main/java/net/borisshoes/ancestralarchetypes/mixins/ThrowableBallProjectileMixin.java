package net.borisshoes.ancestralarchetypes.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.borisshoes.ancestralarchetypes.ArchetypeConfig;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.PlayerArchetypeData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.IceBall;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableBallProjectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.profile;

@Mixin(ThrowableBallProjectile.class)
public class ThrowableBallProjectileMixin {
   
   @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
   private boolean archetypes$coldProjectileDamage(Entity entity, ServerLevel level, DamageSource source, float amount, Operation<Boolean> original){
      ThrowableBallProjectile proj = (ThrowableBallProjectile) (Object) this;
      if((proj instanceof Snowball || proj instanceof IceBall) && entity instanceof ServerPlayer player){
         PlayerArchetypeData profile = profile(player);
         if(profile.hasAbility(ArchetypeRegistry.DAMAGED_BY_COLD)){
            amount += (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.SNOWBALL_DAMAGE);
         }
      }
      return original.call(entity, level, source, amount);
   }
}
