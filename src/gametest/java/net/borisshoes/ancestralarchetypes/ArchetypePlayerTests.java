package net.borisshoes.ancestralarchetypes;

import com.google.gson.JsonObject;
import net.borisshoes.ancestralarchetypes.misc.EcholocationEntityGlowEvent;
import net.borisshoes.ancestralarchetypes.misc.EcholocationVibrationSystem;
import net.borisshoes.borislib.conditions.ConditionInstance;
import net.borisshoes.borislib.conditions.Conditions;
import net.borisshoes.borislib.events.Event;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.projectile.throwableitemprojectile.IceBall;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableBallProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.List;

import static net.borisshoes.ancestralarchetypes.TestUtil.*;

public class ArchetypePlayerTests {

   // Ice balls are new in 26.4 and hurt players Damaged By Cold like snowballs, on top of their own damage
   @GameTest
   public void coldProjectilesHurtPlayersDamagedByCold(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      try{
         player.setGameMode(GameType.SURVIVAL);
         player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket()); // Players are invulnerable until their client has loaded
         SubArchetype subArchetype = customArchetype("pt_cold", customClass("pt_cold_class"), ArchetypeRegistry.DAMAGED_BY_COLD);
         AncestralArchetypes.profile(player).changeArchetype(player, subArchetype, false);
         float coldDamage = (float) ArchetypeConfig.getDouble(player, ArchetypeRegistry.SNOWBALL_DAMAGE);
         helper.assertTrue(coldDamage > 0, "snowballDamage is 0, so this test proves nothing");
         
         Snowball snowball = new Snowball(helper.getLevel(), player.getX(), player.getY() + 1, player.getZ(), new ItemStack(Items.SNOWBALL));
         assertEquals(helper, projectileDamage(player, snowball), coldDamage, "snowball damage");
         
         IceBall iceBall = new IceBall(helper.getLevel(), player.getX(), player.getY() + 1, player.getZ(), new ItemStack(Items.ICE_BALL));
         iceBall.setDeltaMovement(0, 0, 1); // ceil(1 * 1.3) = 2 damage of its own
         assertEquals(helper, projectileDamage(player, iceBall), 2 + coldDamage, "ice ball damage");
      }finally{
         removePlayer(player);
         cleanUp(server, "pt_cold", "pt_cold_class");
      }
      helper.succeed();
   }
   
   private static float projectileDamage(ServerPlayer player, ThrowableBallProjectile projectile){
      player.setHealth(player.getMaxHealth());
      player.damageCooldownTime = 0; // So the ice ball isn't reduced by the snowball's damage cooldown
      try{
         Method onHitEntity = ThrowableBallProjectile.class.getDeclaredMethod("onHitEntity", EntityHitResult.class);
         onHitEntity.setAccessible(true);
         onHitEntity.invoke(projectile, new EntityHitResult(player));
      }catch(ReflectiveOperationException e){
         throw new IllegalStateException("Could not hit the player with " + projectile, e);
      }
      return player.getMaxHealth() - player.getHealth();
   }
   
   @GameTest
   public void repeatedEcholocationGlowRestartsTimer(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      Entity pig = EntityTypes.PIG.create(helper.getLevel(), EntitySpawnReason.COMMAND);
      try{
         SubArchetype subArchetype = customArchetype("pt_echo", customClass("pt_echo_class"), ArchetypeRegistry.ECHOLOCATION);
         AncestralArchetypes.profile(player).changeArchetype(player, subArchetype, false);
         player.snapTo(helper.absoluteVec(new Vec3(1, 1, 1)));
         pig.snapTo(helper.absoluteVec(new Vec3(1, 1, 4)));
         helper.getLevel().addFreshEntity(pig);
         Event.RECENT_EVENTS.removeIf(event -> event instanceof EcholocationEntityGlowEvent);
         
         EcholocationEntityGlowEvent first = soundGlow(helper, player, pig);
         tick(first, first.lifespan - 20);
         helper.assertTrue(soundGlow(helper, player, pig) == first, "repeat sound reuses the running glow");
         tick(first, first.lifespan - 1);
         helper.assertTrue(!first.isExpired(), "repeat sound restarted the full duration");
         tick(first, 1);
         helper.assertTrue(first.isExpired(), "glow ends once the restarted duration is over");
         
         Event.RECENT_EVENTS.remove(first);
         helper.assertTrue(soundGlow(helper, player, pig) != first, "a sound after the glow ended starts a new one");
      }finally{
         Event.RECENT_EVENTS.removeIf(event -> event instanceof EcholocationEntityGlowEvent);
         EcholocationEntityGlowEvent.clearActive();
         pig.discard();
         removePlayer(player);
         cleanUp(server, "pt_echo", "pt_echo_class");
      }
      helper.succeed();
   }
   
   private static EcholocationEntityGlowEvent soundGlow(GameTestHelper helper, ServerPlayer player, Entity source){
      EcholocationVibrationSystem.handleSoundAt(player, source.getX(), source.getY(), source.getZ());
      List<EcholocationEntityGlowEvent> events = Event.getEventsOfType(EcholocationEntityGlowEvent.class);
      assertEquals(helper, events.size(), 1, "glow events after a sound");
      return events.getFirst();
   }
   
   private static void tick(Event event, int ticks){
      for(int i = 0; i < ticks; i++) event.tick();
   }
   
   @GameTest
   public void riderLogoutKeepsCarrierInWorld(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer carrier = player(helper);
      ServerPlayer rider = player(helper);
      try{
         ride(helper, "pt_rider_quit", carrier, rider);
         logout(rider);
         helper.assertTrue(!carrier.isRemoved() && helper.getLevel().getEntity(carrier.getUUID()) == carrier, "carrier is still in the world");
         helper.assertTrue(!carrier.isVehicle(), "carrier has no rider left");
         helper.assertTrue(rider.isRemoved(), "rider left the world");
      }finally{
         removePlayer(rider);
         removePlayer(carrier);
         cleanUp(server, "pt_rider_quit", "pt_rider_quit_class");
      }
      helper.succeed();
   }
   
   @GameTest
   public void carrierLogoutKeepsRiderInWorld(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer carrier = player(helper);
      ServerPlayer rider = player(helper);
      try{
         ride(helper, "pt_carrier_quit", carrier, rider);
         logout(carrier);
         helper.assertTrue(!rider.isRemoved() && helper.getLevel().getEntity(rider.getUUID()) == rider, "rider is still in the world");
         helper.assertTrue(!rider.isPassenger(), "rider was dismounted");
         helper.assertTrue(carrier.isRemoved(), "carrier left the world");
      }finally{
         removePlayer(carrier);
         removePlayer(rider);
         cleanUp(server, "pt_carrier_quit", "pt_carrier_quit_class");
      }
      helper.succeed();
   }
   
   // Vanilla saves a ridden mob with its player, so it has to leave the world with them
   @GameTest
   public void riderLogoutStillTakesMobVehicle(GameTestHelper helper){
      ServerPlayer rider = player(helper);
      Entity horse = EntityTypes.HORSE.create(helper.getLevel(), EntitySpawnReason.COMMAND);
      try{
         horse.snapTo(rider.position());
         helper.getLevel().addFreshEntity(horse);
         helper.assertTrue(rider.startRiding(horse, true, true), "rider mounted the horse");
         logout(rider);
         helper.assertTrue(horse.isRemoved(), "horse left the world with its rider");
      }finally{
         removePlayer(rider);
         horse.discard();
      }
      helper.succeed();
   }
   
   private static void ride(GameTestHelper helper, String id, ServerPlayer carrier, ServerPlayer rider){
      SubArchetype subArchetype = customArchetype(id, customClass(id + "_class"), ArchetypeRegistry.RIDEABLE);
      AncestralArchetypes.profile(carrier).changeArchetype(carrier, subArchetype, false);
      helper.assertTrue(rider.startRiding(carrier), "rider mounted the carrier");
   }
   
   private static void logout(ServerPlayer player){
      player.connection.onDisconnect(new DisconnectionDetails(Component.literal("Quit")));
   }
   
   @GameTest
   public void disablingRevertsAndRefundsPlayers(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      try{
         SubArchetype subArchetype = customArchetype("pt_disable", customClass("pt_disable_class"), ArchetypeRegistry.SPEEDY);
         PlayerArchetypeData profile = AncestralArchetypes.profile(player);
         profile.changeArchetype(player, subArchetype, false);
         helper.assertTrue(profile.hasAbility(ArchetypeRegistry.SPEEDY), "player has the archetype's ability");
         helper.assertTrue(!profile.canChangeArchetype(), "the player's only change was used");

         assertEquals(helper, ArchetypeServerData.setEnabled(server, subArchetype, false), 1, "players reverted");
         helper.assertTrue(profile.getSubArchetype() == null && profile.getSubArchetypeId().isEmpty(), "player lost the disabled archetype");
         helper.assertTrue(!profile.hasAbility(ArchetypeRegistry.SPEEDY), "player lost its abilities");
         helper.assertTrue(profile.canChangeArchetype(), "the change is refunded and can be used right away");
         assertEquals(helper, ArchetypeServerData.setEnabled(server, subArchetype, false), -1, "disabling again reports no change");
      }finally{
         removePlayer(player);
         cleanUp(server, "pt_disable", "pt_disable_class");
      }
      helper.succeed();
   }

   @GameTest
   public void deletingRevertsPlayers(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      try{
         SubArchetype subArchetype = customArchetype("pt_delete", customClass("pt_delete_class"));
         PlayerArchetypeData profile = AncestralArchetypes.profile(player);
         profile.changeArchetype(player, subArchetype, true);
         assertEquals(helper, ArchetypeServerData.deleteArchetype(server, subArchetype), 1, "players reverted");
         helper.assertTrue(profile.getSubArchetypeId().isEmpty(), "player lost the deleted archetype");
      }finally{
         removePlayer(player);
         cleanUp(server, "pt_delete", "pt_delete_class");
      }
      helper.succeed();
   }

   @GameTest
   public void joiningWithUnavailableArchetypeReverts(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      try{
         SubArchetype subArchetype = customArchetype("pt_join", customClass("pt_join_class"));
         PlayerArchetypeData profile = AncestralArchetypes.profile(player);
         profile.changeArchetype(player, subArchetype, true);

         profile.playerJoin(player);
         assertEquals(helper, profile.getSubArchetypeId(), "pt_join", "an available archetype is kept on join");

         // Disabled while the player was offline
         subArchetype.setEnabled(false);
         ArchetypeLookup.invalidate();
         profile.playerJoin(player);
         helper.assertTrue(profile.getSubArchetypeId().isEmpty(), "a disabled archetype is removed on join");
      }finally{
         removePlayer(player);
         cleanUp(server, "pt_join", "pt_join_class");
      }
      helper.succeed();
   }

   @GameTest
   public void abilityEditsReachOnlinePlayers(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      try{
         SubArchetype subArchetype = customArchetype("pt_edit", customClass("pt_edit_class"), ArchetypeRegistry.SPEEDY);
         PlayerArchetypeData profile = AncestralArchetypes.profile(player);
         profile.changeArchetype(player, subArchetype, true);

         ArchetypeServerData.addAbility(server, subArchetype, ArchetypeRegistry.GOOD_SWIMMER);
         helper.assertTrue(profile.hasAbility(ArchetypeRegistry.GOOD_SWIMMER), "added ability applies");
         ArchetypeServerData.addAbility(server, subArchetype, ArchetypeRegistry.TALL_SIZED);
         ArchetypeServerData.addAbility(server, subArchetype, ArchetypeRegistry.GIANT_SIZED);
         helper.assertTrue(profile.hasAbility(ArchetypeRegistry.GIANT_SIZED) && !profile.hasAbility(ArchetypeRegistry.TALL_SIZED), "overriding ability applies");
         ArchetypeServerData.removeAbility(server, subArchetype, ArchetypeRegistry.SPEEDY);
         helper.assertTrue(!profile.hasAbility(ArchetypeRegistry.SPEEDY), "removed ability no longer applies");
      }finally{
         removePlayer(player);
         cleanUp(server, "pt_edit", "pt_edit_class");
      }
      helper.succeed();
   }

   @GameTest
   public void configOverridesFollowOwners(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      Wolf wolf = null;
      Wolf netherWolf = null;
      try{
         SubArchetype subArchetype = customArchetype("pt_config", customClass("pt_config_class"), ArchetypeRegistry.PACK_HUNTER);
         ArchetypeServerData.setConfig(subArchetype, ArchetypeRegistry.LEAP_COOLDOWN, 3);
         PlayerArchetypeData profile = AncestralArchetypes.profile(player);
         profile.changeArchetype(player, subArchetype, true);

         assertEquals(helper, ArchetypeConfig.getInt(player, ArchetypeRegistry.LEAP_COOLDOWN), 3, "player override");
         assertEquals(helper, ArchetypeConfig.getInt(profile, ArchetypeRegistry.LEAP_COOLDOWN), 3, "profile override");

         wolf = EntityTypes.WOLF.create(helper.getLevel(), EntitySpawnReason.COMMAND);
         helper.assertTrue(wolf != null, "wolf created");
         int global = AncestralArchetypes.CONFIG.getInt(ArchetypeRegistry.LEAP_COOLDOWN);
         assertEquals(helper, ArchetypeConfig.getInt(wolf, ArchetypeRegistry.LEAP_COOLDOWN), global, "an untamed mob uses the global value");
         wolf.tame(player);
         assertEquals(helper, ArchetypeConfig.getInt(wolf, ArchetypeRegistry.LEAP_COOLDOWN), 3, "a tamed mob uses its owner's override");

         // getOwner only searches the mob's own level, so an owner in another dimension used to fall back to global
         netherWolf = EntityTypes.WOLF.create(server.getLevel(Level.NETHER), EntitySpawnReason.COMMAND);
         helper.assertTrue(netherWolf != null, "nether wolf created");
         netherWolf.tame(player);
         assertEquals(helper, ArchetypeConfig.getInt(netherWolf, ArchetypeRegistry.LEAP_COOLDOWN), 3, "an owner in another dimension still applies");
      }finally{
         if(wolf != null) wolf.discard();
         if(netherWolf != null) netherWolf.discard();
         removePlayer(player);
         cleanUp(server, "pt_config", "pt_config_class");
      }
      helper.succeed();
   }

   // Leap's cooldown bar used the archetype's color every tick, which crashed once the archetype was gone
   @GameTest
   public void leapCooldownSurvivesLosingArchetype(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      try{
         SubArchetype subArchetype = customArchetype("pt_leap", customClass("pt_leap_class"), ArchetypeRegistry.LEAP);
         PlayerArchetypeData profile = AncestralArchetypes.profile(player);
         profile.changeArchetype(player, subArchetype, true);
         profile.leap(player);
         profile.tick(player);

         ArchetypeServerData.setEnabled(server, subArchetype, false);
         helper.assertTrue(profile.getSubArchetype() == null, "player was reverted");
         for(int i = 0; i < 5; i++) profile.tick(player);
      }finally{
         removePlayer(player);
         cleanUp(server, "pt_leap", "pt_leap_class");
      }
      helper.succeed();
   }

   // A custom archetype keeps no class if its class failed to load, which crashed anything coloring text by class
   @GameTest
   public void classlessArchetypeDoesNotCrash(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      try{
         SubArchetype subArchetype = new SubArchetype("pt_classless", false, Component.literal("Classless"), Component.empty(),
               null, new ItemStackTemplate(Items.STONE), 0xABCDEF, null, List.of(ArchetypeRegistry.LEAP));
         ArchetypeServerData.createArchetype(subArchetype);
         PlayerArchetypeData profile = AncestralArchetypes.profile(player);
         profile.changeArchetype(player, subArchetype, true);
         assertEquals(helper, profile.getClassColor(), 0xABCDEF, "class color falls back to the archetype color");

         player.setShiftKeyDown(true);
         player.setOnGround(true);
         for(int i = 0; i < 3; i++) profile.tick(player);
         helper.assertTrue(profile.getLeapCharge() > 0, "leap charges without a class");
         assertEquals(helper, command(helper, "archetypes abilities pt_classless"), -1, "abilities needs a player, so the console is refused");
      }finally{
         removePlayer(player);
         cleanUp(server, "pt_classless");
      }
      helper.succeed();
   }

   @GameTest
   public void setupImportRevertsMissingArchetypes(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer kept = player(helper);
      ServerPlayer lost = player(helper);
      try{
         JsonObject withoutCustom = ArchetypeServerData.exportSetup(server);
         SubArchetype custom = customArchetype("pt_setup", customClass("pt_setup_class"));
         AncestralArchetypes.profile(kept).changeArchetype(kept, ArchetypeRegistry.FOX, true);
         AncestralArchetypes.profile(lost).changeArchetype(lost, custom, true);

         int reverted = ArchetypeServerData.importSetup(server, withoutCustom, note -> {});
         assertEquals(helper, reverted, 1, "players reverted");
         assertEquals(helper, AncestralArchetypes.profile(kept).getSubArchetypeId(), "fox", "built-in archetype is kept");
         helper.assertTrue(AncestralArchetypes.profile(lost).getSubArchetypeId().isEmpty(), "removed archetype is reverted");
      }finally{
         removePlayer(kept);
         removePlayer(lost);
         cleanUp(server, "pt_setup", "pt_setup_class");
      }
      helper.succeed();
   }

   @GameTest
   public void passiveAbilitiesApplyTheirEffects(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      SubArchetype subArchetype = customArchetype("pt_passive", customClass("pt_passive_class"),
            ArchetypeRegistry.FAST_HITTER, ArchetypeRegistry.RESISTANT, ArchetypeRegistry.NIGHT_VISION, ArchetypeRegistry.INVISIBILITY);
      AncestralArchetypes.profile(player).changeArchetype(player, subArchetype, true);
      helper.runAfterDelay(10, () -> {
         try{
            ConditionInstance fervor = Conditions.getConditionInstance(player.getUUID(), Conditions.FERVOR, AncestralArchetypes.archetypesId("fast_hitter"));
            ConditionInstance fortitude = Conditions.getConditionInstance(player.getUUID(), Conditions.FORTITUDE, AncestralArchetypes.archetypesId("resistant"));
            helper.assertTrue(fervor != null && Math.abs(fervor.getValue() - 0.25f) < 1e-4, "Fast Hitter gives its bonus as the magnitude");
            // A 20% reduction is the attenuating magnitude 0.25
            helper.assertTrue(fortitude != null && Math.abs(fortitude.getValue() - 0.25f) < 1e-4, "Resistant converts its reduction to a magnitude");
            helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION) && player.getEffect(MobEffects.NIGHT_VISION).getDuration() > 200, "Night Vision is applied without flickering");
            helper.assertTrue(player.hasEffect(MobEffects.INVISIBILITY), "Invisibility is applied");
         }finally{
            removePlayer(player);
            cleanUp(server, "pt_passive", "pt_passive_class");
         }
         helper.succeed();
      });
   }
}
