package net.borisshoes.ancestralarchetypes;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;

import static net.borisshoes.ancestralarchetypes.TestUtil.*;

public class CopperGolemTests {

   private static PlayerArchetypeData copperGolem(ServerPlayer player){
      PlayerArchetypeData profile = AncestralArchetypes.profile(player);
      profile.changeArchetype(player, ArchetypeRegistry.COPPER_GOLEM, true);
      profile.setOxidationTicks(0);
      profile.clearOxidationTimers();
      return profile;
   }

   @GameTest
   public void oxidationAdvancesWithBoostsAndPauses(GameTestHelper helper){
      ServerPlayer player = player(helper);
      try{
         PlayerArchetypeData profile = copperGolem(player);
         for(int i = 0; i < 10; i++) profile.tick(player);
         assertEquals(helper, profile.getOxidationTicks(), 10, "oxidation after 10 plain ticks");

         profile.boostOxidation(2.0, 5);
         for(int i = 0; i < 10; i++) profile.tick(player);
         assertEquals(helper, profile.getOxidationTicks(), 25, "5 boosted ticks at 2x and 5 plain ticks");

         profile.boostOxidation(1.5, 4);
         for(int i = 0; i < 4; i++) profile.tick(player);
         assertEquals(helper, profile.getOxidationTicks(), 31, "fractional rates add up");

         // Waxing pauses oxidation, and a boost eaten during the pause waits for it to end
         profile.setOxidationPauseTicks(5);
         profile.boostOxidation(3.0, 4);
         for(int i = 0; i < 5; i++) profile.tick(player);
         assertEquals(helper, profile.getOxidationTicks(), 31, "no oxidation while paused");
         assertEquals(helper, profile.getOxidationBoostTicks(), 4, "the boost doesn't run down during a pause");
         for(int i = 0; i < 4; i++) profile.tick(player);
         assertEquals(helper, profile.getOxidationTicks(), 43, "the boost applies after the pause");

         profile.setOxidation(2.0);
         assertEquals(helper, profile.getOxidation(), 1.0, "oxidation is clamped to fully oxidized");
         profile.setOxidation(-1.0);
         assertEquals(helper, profile.getOxidationTicks(), 0, "oxidation is clamped to fresh");
      }finally{
         removePlayer(player);
      }
      helper.succeed();
   }

   @GameTest
   public void strongerBoostsReplaceWeakerOnes(GameTestHelper helper){
      ServerPlayer player = player(helper);
      try{
         PlayerArchetypeData profile = copperGolem(player);
         profile.boostOxidation(2.0, 100);
         profile.boostOxidation(4.0, 10);
         assertEquals(helper, profile.getOxidationBoostTicks(), 10, "a stronger boost replaces the time left");
         assertEquals(helper, profile.getOxidationBoostMultiplier(), 4.0, "a stronger boost replaces the rate");
         profile.boostOxidation(4.0, 10);
         assertEquals(helper, profile.getOxidationBoostTicks(), 20, "an equal boost extends the time");
         profile.boostOxidation(2.0, 50);
         assertEquals(helper, profile.getOxidationBoostTicks(), 20, "a weaker boost is ignored");
         assertEquals(helper, profile.getOxidationBoostMultiplier(), 4.0, "a weaker boost keeps the rate");
         profile.boostOxidation(8.0, 0);
         assertEquals(helper, profile.getOxidationBoostMultiplier(), 4.0, "an empty boost is ignored");
      }finally{
         removePlayer(player);
      }
      helper.succeed();
   }

   @GameTest
   public void oxidationHealthScalesWithOxidation(GameTestHelper helper){
      ServerPlayer player = player(helper);
      try{
         PlayerArchetypeData profile = copperGolem(player);
         assertEquals(helper, profile.getOxidationHealthMultiplier(), 0.0, "fresh copper has no bonus");
         profile.setOxidation(1.0);
         assertEquals(helper, profile.getOxidationHealthMultiplier(), 0.5, "fully oxidized copper restores the Half-Sized health");
         profile.setOxidation(0.33);
         double stepped = profile.getOxidationHealthMultiplier();
         helper.assertTrue(Math.abs(stepped * 10 - Math.round(stepped * 10)) < 1e-9, "the bonus moves in steps of 0.1, was " + stepped);
         helper.assertTrue(profile.getWaxShieldHealthMultiplier() < 1.0, "oxidation weakens the wax shield");

         profile.changeArchetype(player, ArchetypeRegistry.IRON_GOLEM, true);
         assertEquals(helper, profile.getOxidationHealthMultiplier(), 0.0, "archetypes without Oxidizes get no bonus");
         assertEquals(helper, profile.getWaxShieldHealthMultiplier(), 1.0, "archetypes without Oxidizes have a full wax shield");
      }finally{
         removePlayer(player);
      }
      helper.succeed();
   }

   // Honeycomb stayed edible at full absorption for the oxidation pause, and every one added another shield
   @GameTest
   public void waxShieldStopsAtItsMaximum(GameTestHelper helper){
      ServerPlayer player = player(helper);
      try{
         PlayerArchetypeData profile = copperGolem(player);
         double max = ArchetypeConfig.getDouble(player, ArchetypeRegistry.WAX_SHIELD_MAX_HEALTH);
         for(int i = 0; i < 40; i++) eat(player, Items.HONEYCOMB);
         float absorption = player.getAbsorptionAmount();
         helper.assertTrue(absorption > 0, "honeycomb gives a shield");
         helper.assertTrue(absorption <= max + 1e-4, "shield stopped at " + max + " but was " + absorption);

         profile.setOxidationPauseTicks(0);
         eat(player, Items.HONEYCOMB);
         helper.assertTrue(profile.isOxidationPaused(), "honeycomb at full absorption still pauses oxidation");
      }finally{
         removePlayer(player);
      }
      helper.succeed();
   }

   // Windrider ran inside the every-5-ticks attribute update, so it took 5 times its configured activation time
   @GameTest(maxTicks = 60)
   public void windriderCountsEveryAirborneTick(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      SubArchetype subArchetype = customArchetype("cg_windrider", customClass("cg_windrider_class"), ArchetypeRegistry.WINDRIDER);
      PlayerArchetypeData profile = AncestralArchetypes.profile(player);
      profile.changeArchetype(player, subArchetype, true);
      player.teleportTo(player.getX(), player.getY() + 50, player.getZ());
      player.setOnGround(false);
      player.getAbilities().flying = true;
      helper.runAfterDelay(20, () -> {
         try{
            int airTicks = profile.getWindriderAirTicks();
            helper.assertTrue(airTicks >= 18 && airTicks <= 22, "expected about 20 airborne ticks but counted " + airTicks);
         }finally{
            removePlayer(player);
            cleanUp(server, "cg_windrider", "cg_windrider_class");
         }
         helper.succeed();
      });
   }

   private static void eat(ServerPlayer player, net.minecraft.world.item.Item item){
      ItemStack stack = new ItemStack(item);
      stack.set(DataComponents.CONSUMABLE, Consumable.builder().build());
      stack.finishUsingItem(player.level(), player);
   }
}
