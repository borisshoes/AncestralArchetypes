package net.borisshoes.ancestralarchetypes.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.borisshoes.ancestralarchetypes.AncestralArchetypes;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.PlayerArchetypeData;
import net.borisshoes.ancestralarchetypes.misc.LavaWalkerPlatforms;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
   @Shadow
   public ServerPlayer player;

   @Inject(method = "handlePlayerInput", at = @At("HEAD"))
   private void onPlayerInput(ServerboundPlayerInputPacket pkt, CallbackInfo ci){
      PlayerArchetypeData profile = AncestralArchetypes.profile(player);
      Input input = pkt.input();
      if(input.jump() && profile.hasAbility(ArchetypeRegistry.LEAP) && profile.getLeapCharge() > 0){
         profile.leap(player);
      }
   }

   // Lava Walker platforms only exist on the client, so the server would otherwise think the player is standing on air and log it
   @ModifyExpressionValue(method = "handlePlayerPositionChange", at = @At(value = "FIELD", target = "Lnet/minecraft/server/level/ServerPlayer;verticalCollisionBelow:Z"))
   private boolean archetypes$lavaWalkerSupport(boolean original){
      return original || LavaWalkerPlatforms.isOnPlatform(player);
   }

   @Inject(method = "handlePlayerPositionChange", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
   private void archetypes$climb(double requestedX, double requestedY, double requestedZ, float requestedYRot, float requestedXRot, boolean isOnGround, boolean horizontalCollision, CallbackInfo ci){
      PlayerArchetypeData profile = AncestralArchetypes.profile(player);
      if(horizontalCollision && !player.getAbilities().flying && player.isShiftKeyDown() && profile.hasAbility(ArchetypeRegistry.CLIMBING)){
         player.setDeltaMovement(new Vec3(player.getDeltaMovement().x(), 0.2, player.getDeltaMovement().z()));
         player.connection.send(new ClientboundSetEntityMotionPacket(player));
         player.connection.aboveGroundTickCount = 0;
      }
   }
}
