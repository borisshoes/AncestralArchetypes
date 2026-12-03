package net.borisshoes.ancestralarchetypes;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.CONFIG;
import static net.borisshoes.ancestralarchetypes.TestUtil.*;

public class ArchetypeConfigTests {

   @GameTest
   public void overridesResolveInOrder(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         Archetype archetype = customClass("ct_class");
         SubArchetype subArchetype = customArchetype("ct_arch", archetype, ArchetypeRegistry.LEAP);
         int global = CONFIG.getInt(ArchetypeRegistry.LEAP_COOLDOWN);

         assertEquals(helper, ArchetypeConfig.getInt(subArchetype, ArchetypeRegistry.LEAP_COOLDOWN), global, "no override uses the global value");
         assertEquals(helper, ArchetypeConfig.getInt((SubArchetype) null, ArchetypeRegistry.LEAP_COOLDOWN), global, "no archetype uses the global value");

         subArchetype.withConfigDefault(ArchetypeRegistry.LEAP_COOLDOWN, global + 10);
         assertEquals(helper, ArchetypeConfig.getInt(subArchetype, ArchetypeRegistry.LEAP_COOLDOWN), global + 10, "archetype default beats the global value");

         ArchetypeServerData.setConfig(subArchetype, ArchetypeRegistry.LEAP_COOLDOWN, global + 20);
         assertEquals(helper, ArchetypeConfig.getInt(subArchetype, ArchetypeRegistry.LEAP_COOLDOWN), global + 20, "admin override beats the archetype default");

         ArchetypeServerData.setConfig(subArchetype, ArchetypeRegistry.LEAP_COOLDOWN, null);
         assertEquals(helper, ArchetypeConfig.getInt(subArchetype, ArchetypeRegistry.LEAP_COOLDOWN), global + 10, "clearing the admin override falls back to the default");

         ArchetypeServerData.setConfig(subArchetype, ArchetypeRegistry.LEAP_JUMP_POWER_MODIFIER, 2.5);
         helper.assertTrue(ArchetypeServerData.resetConfigs(subArchetype), "reset reports that overrides were removed");
         helper.assertTrue(!ArchetypeServerData.resetConfigs(subArchetype), "a second reset has nothing to remove");
         assertEquals(helper, ArchetypeConfig.getInt(subArchetype, ArchetypeRegistry.LEAP_COOLDOWN), global + 10, "reset keeps code defaults");
      }finally{
         cleanUp(server, "ct_arch", "ct_class");
      }
      helper.succeed();
   }

   @GameTest
   public void onlyAbilityConfigsAreOverridable(GameTestHelper helper){
      helper.assertTrue(ArchetypeConfig.isOverridable(ArchetypeRegistry.LEAP_COOLDOWN), "an ability's reliant config is overridable");
      helper.assertTrue(!ArchetypeConfig.isOverridable(ArchetypeRegistry.ARCHETYPE_CHANGE_COOLDOWN), "a server-wide config is not overridable");
      helper.assertTrue(ArchetypeConfig.getOverridable("LEAPCOOLDOWN") == ArchetypeRegistry.LEAP_COOLDOWN, "lookup ignores case");
      helper.assertTrue(ArchetypeConfig.getOverridable("notAConfig") == null, "unknown names aren't found");
      helper.succeed();
   }

   @GameTest
   public void valuesAreCheckedAgainstTypeAndLimits(GameTestHelper helper){
      assertEquals(helper, ArchetypeConfig.checkValue(ArchetypeRegistry.LEAP_COOLDOWN, 5), 5, "an int config takes an int");
      assertEquals(helper, ArchetypeConfig.checkValue(ArchetypeRegistry.LEAP_JUMP_POWER_MODIFIER, 2), 2.0, "a double config widens an int");
      expectIllegal(helper, () -> ArchetypeConfig.checkValue(ArchetypeRegistry.LEAP_COOLDOWN, -1), "below the int minimum");
      expectIllegal(helper, () -> ArchetypeConfig.checkValue(ArchetypeRegistry.LEAP_COOLDOWN, 1.5), "a double for an int config");
      expectIllegal(helper, () -> ArchetypeConfig.checkValue(ArchetypeRegistry.LEAP_COOLDOWN, true), "a boolean for an int config");
      expectIllegal(helper, () -> ArchetypeConfig.checkValue(ArchetypeRegistry.OXIDATION_PERIOD, 0), "below a minimum of 1");
      expectIllegal(helper, () -> ArchetypeRegistry.FOX.withConfigDefault(ArchetypeRegistry.LEAP_COOLDOWN, -5), "an invalid code default");
      helper.assertTrue(!ArchetypeRegistry.FOX.getDefaultConfigs().containsKey("leapCooldown"), "an invalid code default isn't stored");
      helper.succeed();
   }

   @GameTest
   public void valuesAreParsedFromText(GameTestHelper helper){
      try{
         assertEquals(helper, ArchetypeConfig.parse(ArchetypeRegistry.LEAP_COOLDOWN, " 40 "), 40, "parsed int");
         assertEquals(helper, ArchetypeConfig.parse(ArchetypeRegistry.LEAP_JUMP_POWER_MODIFIER, "1.25"), 1.25, "parsed double");
      }catch(CommandSyntaxException e){
         helper.fail("valid input failed to parse: " + e.getMessage());
      }
      expectSyntax(helper, ArchetypeRegistry.LEAP_COOLDOWN, "40abc");
      expectSyntax(helper, ArchetypeRegistry.LEAP_COOLDOWN, "ten");
      helper.succeed();
   }

   private static void expectIllegal(GameTestHelper helper, Runnable action, String what){
      try{
         action.run();
      }catch(IllegalArgumentException e){
         return;
      }
      helper.fail("Expected " + what + " to be rejected");
   }

   private static void expectSyntax(GameTestHelper helper, net.borisshoes.borislib.config.IConfigSetting<?> setting, String input){
      try{
         ArchetypeConfig.parse(setting, input);
      }catch(CommandSyntaxException | IllegalArgumentException e){
         return;
      }
      helper.fail("Expected '" + input + "' to fail to parse for " + setting.getName());
   }
}
