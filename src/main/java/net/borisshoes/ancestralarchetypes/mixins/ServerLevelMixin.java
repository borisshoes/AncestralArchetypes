package net.borisshoes.ancestralarchetypes.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.borisshoes.ancestralarchetypes.ArchetypeConfig;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.misc.EcholocationVibrationSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.profile;

@Mixin(ServerLevel.class)
public class ServerLevelMixin {

   @Inject(method = "gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V", at = @At("HEAD"))
   private void archetypes$echolocationDispatch(Holder<GameEvent> event, Vec3 pos, GameEvent.Context context, CallbackInfo ci){
      EcholocationVibrationSystem.dispatchGameEvent((ServerLevel) (Object) this, event, pos, context);
   }

   @ModifyReturnValue(method = "findLightningTargetAround", at = @At("RETURN"))
   private BlockPos archetypes$stormChargedAttraction(BlockPos original){
      ServerLevel world = (ServerLevel) (Object) this;

      ServerPlayer closest = null;
      double closestDistance = Double.MAX_VALUE;
      for(ServerPlayer player : world.players()){
         if(!player.isAlive() || player.isSpectator()) continue;
         if(!profile(player).hasAbility(ArchetypeRegistry.STORM_CHARGED)) continue;
         if(!world.canSeeSky(player.blockPosition())) continue;

         double dx = player.getX() - original.getX();
         double dz = player.getZ() - original.getZ();
         double distance = dx * dx + dz * dz;
         double range = ArchetypeConfig.getDouble(player, ArchetypeRegistry.STORM_CHARGED_ATTRACTION_RANGE);
         if(distance > range * range) continue;
         if(distance <= closestDistance){
            closest = player;
            closestDistance = distance;
         }
      }

      return closest == null ? original : closest.blockPosition();
   }
}
