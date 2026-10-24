package net.borisshoes.ancestralarchetypes.mixins;

import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.CONFIG;
import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.profile;

@Mixin(LightningBolt.class)
public class LightningBoltMixin {
   
   @Inject(method = "spawnFire", at = @At("HEAD"), cancellable = true)
   private void archetypes$stormChargedFire(int additionalSources, CallbackInfo ci){
      if(CONFIG.getBoolean(ArchetypeRegistry.STORM_CHARGED_BOLTS_IGNITE)) return;
      LightningBolt bolt = (LightningBolt) (Object) this;
      if(!(bolt.level() instanceof ServerLevel world)) return;

      for(ServerPlayer player : world.players()){
         if(player.distanceToSqr(bolt) <= 16.0 && profile(player).hasAbility(ArchetypeRegistry.STORM_CHARGED)){
            ci.cancel();
            return;
         }
      }
   }
}
