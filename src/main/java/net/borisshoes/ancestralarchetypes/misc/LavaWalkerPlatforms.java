package net.borisshoes.ancestralarchetypes.misc;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ManualAttachment;
import eu.pb4.polymer.virtualentity.api.elements.SimpleEntityElement;
import net.borisshoes.ancestralarchetypes.ArchetypeConfig;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.PlayerArchetypeData;
import net.borisshoes.borislib.conditions.Conditions;
import net.borisshoes.borislib.tracker.PlayerMovementEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.archetypesId;
import static net.borisshoes.borislib.BorisLib.PLAYER_MOVEMENT_TRACKER;

/**
 * Lets Lava Walkers stand on lava without a client mod.
 *
 * <p>The client simulates its own movement, so the server can't make lava solid for it, and pushing it around with
 * velocity packets always fights the client's lava physics. The client does collide with shulkers though. Every lava
 * surface near the player gets an invisible shulker, sent only to that player, with its top just above the lava, and
 * the client walks across it with ordinary ground physics.</p>
 *
 * <p>A shulker that overlaps the player doesn't block them, so a player rising out of the lava passes up through the
 * platform and then lands on top of it.</p>
 */
public final class LavaWalkerPlatforms {
   // Lava columns this close to the player, or to where they'll be LOOKAHEAD_TICKS from now, get a platform
   private static final double RADIUS = 2.5;
   private static final double LOOKAHEAD_TICKS = 6.0;
   // How many blocks below the player's feet lava surfaces are looked for
   private static final int SCAN_DEPTH = 4;
   // Platforms sit this far above the lava, so float rounding in the shulker's scale can't leave a platform's top under the surface
   private static final double SURFACE_GAP = 0.01;
   // Landing speed in blocks per tick above which a Lava Walker plunges into the lava instead of landing on it
   private static final double PLUNGE_SPEED = 0.6;
   // How high above a platform a Lava Walker keeps their lava speed, so jumping doesn't flicker it
   private static final double STRIDE_HEIGHT = 1.5;
   // Upward speed in blocks per tick given to a Lava Walker below the surface
   private static final double RISE_SPEED = 0.2;

   private static final Map<UUID, LavaWalkerPlatforms> WALKERS = new HashMap<>();

   private final ServerPlayer player;
   private final ServerLevel world;
   private final ElementHolder holder;
   // Keyed by column, a column only ever has one lava surface with a platform
   private final Map<Long, Platform> platforms = new HashMap<>();

   private LavaWalkerPlatforms(ServerPlayer player){
      this.player = player;
      this.world = player.level();
      this.holder = new ElementHolder();
      new ManualAttachment(this.holder, this.world, () -> Vec3.ZERO);
      this.holder.startWatching(player);
   }

   public static void tick(PlayerArchetypeData profile, ServerPlayer player){
      boolean active = profile.hasAbility(ArchetypeRegistry.LAVA_WALKER) && player.isAlive() && !player.isSpectator()
            && !player.isShiftKeyDown() && !player.isPassenger();
      LavaWalkerPlatforms walker = WALKERS.get(player.getUUID());
      if(!active){
         if(walker != null){
            walker.destroy();
            WALKERS.remove(player.getUUID());
            stopStriding(player);
         }
         return;
      }

      // The client drops its entities on respawn and world change, so the platforms are rebuilt for the new player
      if(walker == null || walker.player != player || walker.world != player.level() || !walker.holder.getWatchingPlayers().contains(player.connection)){
         if(walker != null) walker.destroy();
         walker = new LavaWalkerPlatforms(player);
         WALKERS.put(player.getUUID(), walker);
      }
      walker.update();
   }

   public static void tickAll(){
      if(WALKERS.isEmpty()) return;
      Iterator<LavaWalkerPlatforms> it = WALKERS.values().iterator();
      while(it.hasNext()){
         LavaWalkerPlatforms walker = it.next();
         if(walker.player.hasDisconnected() || walker.player.isRemoved()){
            walker.destroy();
            it.remove();
         }
      }
   }

   public static boolean isOnPlatform(ServerPlayer player){
      LavaWalkerPlatforms walker = WALKERS.get(player.getUUID());
      if(walker == null || walker.player != player) return false;
      Platform platform = walker.platformUnder();
      return platform != null && Math.abs(player.getY() - platform.top()) < 0.05;
   }

   private void update(){
      Vec3 pos = this.player.position();
      Vec3 velocity = PLAYER_MOVEMENT_TRACKER.getOrDefault(this.player, PlayerMovementEntry.blankEntry(this.player)).velocity();
      Vec3 ahead = pos.add(velocity.x * LOOKAHEAD_TICKS, 0, velocity.z * LOOKAHEAD_TICKS);
      double feetY = this.player.getY();
      // Surfaces higher than a step up are left alone, a platform there would be an invisible wall
      double maxTop = feetY + this.player.maxUpStep();
      // A platform is only sent if the player would land on it slower than PLUNGE_SPEED. The landing speed comes from their speed now
      // plus what gravity adds over the rest of the drop, which barely changes during a fall. So a drop too high to land from is ruled
      // out before the player leaves the ground, rather than partway down when the platform is already on their client
      double gravity = this.player.getGravity();
      int scanTop = Mth.floor(feetY) + 1;

      Map<Long, Surface> surfaces = new HashMap<>();
      BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
      int minX = Mth.floor(Math.min(pos.x, ahead.x) - RADIUS);
      int maxX = Mth.floor(Math.max(pos.x, ahead.x) + RADIUS);
      int minZ = Mth.floor(Math.min(pos.z, ahead.z) - RADIUS);
      int maxZ = Mth.floor(Math.max(pos.z, ahead.z) + RADIUS);
      for(int x = minX; x <= maxX; x++){
         for(int z = minZ; z <= maxZ; z++){
            if(distanceToSegmentSqr(x + 0.5, z + 0.5, pos, ahead) > RADIUS * RADIUS) continue;
            for(int y = scanTop; y >= scanTop - SCAN_DEPTH; y--){
               FluidState fluid = this.world.getFluidState(mutable.set(x, y, z));
               if(!fluid.is(FluidTags.LAVA)) continue;
               float height = fluid.getHeight(this.world, mutable);
               boolean isSurface = !this.world.getFluidState(mutable.move(0, 1, 0)).is(FluidTags.LAVA);
               double top = y + height + SURFACE_GAP;
               double drop = Math.max(0, feetY - top);
               boolean landable = velocity.y * velocity.y + 2 * gravity * drop <= PLUNGE_SPEED * PLUNGE_SPEED;
               if(isSurface && top <= maxTop && landable){
                  surfaces.put(BlockPos.asLong(x, 0, z), new Surface(new BlockPos(x, y, z), height));
               }
               break;
            }
         }
      }

      this.platforms.entrySet().removeIf(entry -> {
         if(entry.getValue().surface.equals(surfaces.get(entry.getKey()))){
            surfaces.remove(entry.getKey());
            return false;
         }
         this.holder.removeElement(entry.getValue());
         return true;
      });
      surfaces.forEach((column, surface) -> this.platforms.put(column, this.holder.addElement(new Platform(surface))));

      // Floats a submerged Lava Walker up to the platforms. Falling lava is skipped so lavafalls don't carry players up them
      FluidState feetFluid = this.world.getFluidState(this.player.blockPosition());
      if(this.player.isInLava() && feetFluid.is(FluidTags.LAVA) && !feetFluid.getValue(FlowingFluid.FALLING)){
         Vec3 motion = new Vec3(velocity.x, Math.max(velocity.y, RISE_SPEED), velocity.z);
         this.player.connection.send(new ClientboundSetEntityMotionPacket(this.player.getId(), motion));
      }

      // Judged from the player's height over the platform, the server's onGround doesn't know about client-only shulkers
      Platform under = platformUnder();
      boolean striding = under != null && !this.player.isInLava() && feetY > under.top() - 0.05 && feetY < under.top() + STRIDE_HEIGHT;
      if(striding){
         ArchetypeUtils.passiveMultiplier(this.player, Conditions.CELERITY, Conditions.TORPOR, "lava_walker", "lava_walker", ArchetypeConfig.getDouble(this.player, ArchetypeRegistry.LAVA_WALKER_SPEED_MULTIPLIER));
      }else{
         stopStriding(this.player);
      }
   }

   private Platform platformUnder(){
      return this.platforms.get(BlockPos.asLong(this.player.getBlockX(), 0, this.player.getBlockZ()));
   }

   private void destroy(){
      this.platforms.clear();
      this.holder.destroy();
   }

   private static void stopStriding(ServerPlayer player){
      MinecraftServer server = player.level().getServer();
      Conditions.removeCondition(server, player, Conditions.CELERITY, archetypesId("lava_walker"));
      Conditions.removeCondition(server, player, Conditions.TORPOR, archetypesId("lava_walker"));
   }

   private static double distanceToSegmentSqr(double x, double z, Vec3 start, Vec3 end){
      double dx = end.x - start.x;
      double dz = end.z - start.z;
      double lengthSqr = dx * dx + dz * dz;
      double t = lengthSqr < 1.0e-7 ? 0 : Mth.clamp(((x - start.x) * dx + (z - start.z) * dz) / lengthSqr, 0, 1);
      double offX = x - (start.x + t * dx);
      double offZ = z - (start.z + t * dz);
      return offX * offX + offZ * offZ;
   }

   private record Surface(BlockPos lavaPos, float height){}

   private static final class Platform extends SimpleEntityElement {
      private final Surface surface;

      private Platform(Surface surface){
         super(EntityTypes.SHULKER);
         this.surface = surface;
         // Shulkers snap to whole blocks, so the shell sits in the block under the lava and is scaled until its top meets the surface.
         // Scaling past one block also keeps neighbouring shells overlapping, leaving no gaps to slip through.
         BlockPos lavaPos = surface.lavaPos();
         this.setOverridePos(new Vec3(lavaPos.getX() + 0.5, lavaPos.getY() - 1, lavaPos.getZ() + 0.5));
         this.setInvisible(true);
         this.setSilent(true);
         this.setNoGravity(true);
         this.ignorePositionUpdates();
      }

      private double top(){
         return this.surface.lavaPos().getY() + this.surface.height() + SURFACE_GAP;
      }

      @Override
      public void startWatching(ServerPlayer player, Consumer<Packet<ClientGamePacketListener>> packetConsumer){
         super.startWatching(player, packetConsumer);
         AttributeInstance scale = new AttributeInstance(Attributes.SCALE, instance -> {});
         scale.setBaseValue(1.0 + this.surface.height() + SURFACE_GAP);
         packetConsumer.accept(new ClientboundUpdateAttributesPacket(this.getEntityId(), List.of(scale)));
      }
   }
}
