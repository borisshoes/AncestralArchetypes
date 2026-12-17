package net.borisshoes.ancestralarchetypes;

import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.tracker.PlayerMovementEntry;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;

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

         // Waxing pauses oxidation, and a boost keeps running down during the pause
         profile.setOxidationPauseTicks(5);
         profile.boostOxidation(3.0, 7);
         for(int i = 0; i < 5; i++) profile.tick(player);
         assertEquals(helper, profile.getOxidationTicks(), 31, "no oxidation while paused");
         assertEquals(helper, profile.getOxidationBoostTicks(), 2, "the boost runs down during a pause");
         for(int i = 0; i < 4; i++) profile.tick(player);
         assertEquals(helper, profile.getOxidationTicks(), 39, "2 boosted ticks at 3x and 2 plain ticks after the pause");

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
      // A mock player sends no movement packets, so the tracked fall speed stays put
      BorisLib.PLAYER_MOVEMENT_TRACKER.put(player, new PlayerMovementEntry(player, player.position(), new Vec3(0, -0.5, 0), System.nanoTime()));
      helper.runAfterDelay(20, () -> {
         boolean done = false;
         try{
            int airTicks = profile.getWindriderAirTicks();
            helper.assertTrue(airTicks >= 18 && airTicks <= 22, "expected about 20 airborne ticks but counted " + airTicks);
            player.getAbilities().flying = true;
            done = true;
         }finally{
            if(!done) windriderCleanUp(server, player);
         }
         helper.runAfterDelay(2, () -> {
            try{
               helper.assertTrue(profile.getWindriderAirTicks() == 0, "creative flight should reset Windrider but counted " + profile.getWindriderAirTicks());
               helper.assertTrue(player.getAttributeValue(Attributes.AIR_DRAG_MODIFIER) == 1.0, "Windrider drag should be off in creative flight");
            }finally{
               windriderCleanUp(server, player);
            }
            helper.succeed();
         });
      });
   }

   private static void windriderCleanUp(MinecraftServer server, ServerPlayer player){
      BorisLib.PLAYER_MOVEMENT_TRACKER.remove(player);
      removePlayer(player);
      cleanUp(server, "cg_windrider", "cg_windrider_class");
   }

   @GameTest
   public void depositKeepsTheHotbar(GameTestHelper helper){
      ServerPlayer player = player(helper);
      try{
         ChestBlockEntity chest = chestWithDirt(helper);
         Vec3 pos = helper.absoluteVec(new Vec3(2.5, 1, 2.5));
         player.teleportTo(pos.x, pos.y, pos.z);
         Inventory inventory = player.getInventory();
         inventory.clearContent();
         inventory.setSelectedSlot(8);
         inventory.setItem(0, new ItemStack(Items.DIRT, 10));
         inventory.setItem(15, new ItemStack(Items.DIRT, 20));

         ArchetypeRegistry.SEARCH_AND_DEPOSIT_ITEM.use(player.level(), player, InteractionHand.MAIN_HAND);
         assertEquals(helper, inventory.getItem(0).getCount(), 10, "hotbar stack is kept");
         helper.assertTrue(inventory.getItem(15).isEmpty(), "inventory stack is deposited");
         assertEquals(helper, chest.countItem(Items.DIRT), 21, "dirt in the chest");
      }finally{
         removePlayer(player);
      }
      helper.succeed();
   }

   // Containers the player couldn't open by hand, like ones inside spawn protection, used to take deposits anyway
   @GameTest
   public void depositSkipsContainersThePlayerCantReach(GameTestHelper helper){
      ServerPlayer player = player(helper);
      WorldBorder border = helper.getLevel().getWorldBorder();
      double centerX = border.getCenterX(), centerZ = border.getCenterZ(), size = border.getSize();
      try{
         ChestBlockEntity chest = chestWithDirt(helper);
         Vec3 pos = helper.absoluteVec(new Vec3(2.5, 1, 2.5));
         player.teleportTo(pos.x, pos.y, pos.z);
         Inventory inventory = player.getInventory();
         inventory.clearContent();
         inventory.setSelectedSlot(8);
         inventory.setItem(15, new ItemStack(Items.DIRT, 20));

         // The chest is outside the border, which the same check as spawn protection refuses
         border.setCenter(pos.x + 1000, pos.z + 1000);
         border.setSize(10);
         ArchetypeRegistry.SEARCH_AND_DEPOSIT_ITEM.use(player.level(), player, InteractionHand.MAIN_HAND);
         assertEquals(helper, inventory.getItem(15).getCount(), 20, "nothing deposited");
         assertEquals(helper, chest.countItem(Items.DIRT), 1, "chest unchanged");
      }finally{
         border.setCenter(centerX, centerZ);
         border.setSize(size);
         removePlayer(player);
      }
      helper.succeed();
   }

   // Shield timers aren't saved, so a restart used to leave the shield on for good
   @GameTest
   public void shieldsExpireWhenTheServerStops(GameTestHelper helper){
      ServerPlayer player = player(helper);
      try{
         copperGolem(player);
         eat(player, Items.HONEYCOMB);
         helper.assertTrue(player.getAbsorptionAmount() > 0 && player.getMaxAbsorption() > 0, "wax shield is up");
         AncestralArchetypes.expireShields(helper.getLevel().getServer());
         assertEquals(helper, player.getAbsorptionAmount(), 0f, "absorption removed");
         assertEquals(helper, player.getMaxAbsorption(), 0f, "max absorption removed");
         helper.assertTrue(BorisLib.SERVER_TIMER_CALLBACKS.stream().noneMatch(callback -> callback.getPlayer() == player), "timer removed");
      }finally{
         removePlayer(player);
      }
      helper.succeed();
   }

   // Glow berry shields were added under Berry Eater's id but removed under Wax Shield's, so the max stayed raised
   @GameTest
   public void glowBerryShieldRemovesItsMaxAbsorption(GameTestHelper helper){
      ServerPlayer player = player(helper);
      try{
         AncestralArchetypes.profile(player).changeArchetype(player, ArchetypeRegistry.FOX, true);
         eat(player, Items.GLOW_BERRIES);
         helper.assertTrue(player.getMaxAbsorption() > 0, "glow berry shield is up");
         AncestralArchetypes.expireShields(helper.getLevel().getServer());
         assertEquals(helper, player.getMaxAbsorption(), 0f, "max absorption removed");
         assertEquals(helper, player.getAbsorptionAmount(), 0f, "absorption removed");
      }finally{
         removePlayer(player);
      }
      helper.succeed();
   }

   private static ChestBlockEntity chestWithDirt(GameTestHelper helper){
      BlockPos pos = new BlockPos(1, 1, 1);
      helper.setBlock(pos, Blocks.CHEST);
      ChestBlockEntity chest = helper.getBlockEntity(pos, ChestBlockEntity.class);
      chest.setItem(0, new ItemStack(Items.DIRT, 1));
      return chest;
   }

   private static void eat(ServerPlayer player, net.minecraft.world.item.Item item){
      ItemStack stack = new ItemStack(item);
      stack.set(DataComponents.CONSUMABLE, Consumable.builder().build());
      stack.finishUsingItem(player.level(), player);
   }
}
