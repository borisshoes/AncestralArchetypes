package net.borisshoes.ancestralarchetypes;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static net.borisshoes.ancestralarchetypes.TestUtil.*;

public class ArchetypeCommandTests {

   @GameTest
   public void classesAndArchetypesAreCreatedAndModified(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         assertEquals(helper, command(helper, "archetypes customClass create cmd_class \"Test Class\" \"#FF8800\" minecraft:diamond"), 1, "create class");
         Archetype archetype = ArchetypeLookup.getArchetype("cmd_class");
         helper.assertTrue(archetype != null && !archetype.isBuiltIn(), "class exists");
         assertEquals(helper, archetype.color(), 0xFF8800, "hex color");
         helper.assertTrue(archetype.displayItem().item().value() == Items.DIAMOND, "display item");

         assertEquals(helper, command(helper, "archetypes customClass create cmd_class \"Again\" gold minecraft:dirt"), 0, "duplicate class id");
         assertEquals(helper, command(helper, "archetypes customClass create all \"Reserved\" gold minecraft:dirt"), 0, "reserved class id");
         assertEquals(helper, command(helper, "archetypes customClass create cmd_bad_color \"Bad\" notacolor minecraft:dirt"), 0, "bad color");
         helper.assertTrue(ArchetypeLookup.getArchetype("cmd_bad_color") == null, "nothing created for a bad color");

         assertEquals(helper, command(helper, "archetypes customArchetype create cmd_arch \"Test Archetype\" cmd_class 00FF00 minecraft:emerald minecraft:pig"), 1, "create archetype");
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype("cmd_arch");
         helper.assertTrue(subArchetype != null && subArchetype.getArchetype() == archetype, "archetype is in its class");
         assertEquals(helper, subArchetype.getColor(), 0x00FF00, "bare hex color");
         helper.assertTrue(subArchetype.getEntityType() == EntityTypes.PIG, "entity type");
         assertEquals(helper, command(helper, "archetypes customArchetype create cmd_arch2 \"X\" no_such_class gold minecraft:dirt"), 0, "unknown class");

         assertEquals(helper, command(helper, "archetypes customArchetype modify cmd_arch color gold"), 1, "modify color by name");
         assertEquals(helper, subArchetype.getColor(), 0xFFAA00, "gold");
         assertEquals(helper, command(helper, "archetypes customArchetype modify cmd_arch entityType none"), 1, "clear entity type");
         helper.assertTrue(subArchetype.getEntityType() == null, "entity type cleared");
         assertEquals(helper, command(helper, "archetypes customArchetype modify cmd_arch class canid"), 1, "move to a built-in class");
         helper.assertTrue(subArchetype.getArchetype() == ArchetypeRegistry.CANID, "moved class");

         assertEquals(helper, command(helper, "archetypes addArchetypeAbility cmd_arch leap"), 1, "add ability");
         assertEquals(helper, command(helper, "archetypes addArchetypeAbility cmd_arch leap"), 0, "add the same ability again");
         assertEquals(helper, command(helper, "archetypes addArchetypeAbility cmd_arch not_an_ability"), 0, "unknown ability");
         assertSetEquals(helper, subArchetype.getRawAbilities(), Set.of(ArchetypeRegistry.LEAP), "abilities");
         assertEquals(helper, command(helper, "archetypes removeArchetypeAbility cmd_arch leap"), 1, "remove ability");

         assertEquals(helper, command(helper, "archetypes customClass delete canid"), 0, "built-in class can't be deleted");
         assertEquals(helper, command(helper, "archetypes customArchetype delete fox"), 0, "built-in archetype can't be deleted");
         assertEquals(helper, command(helper, "archetypes customArchetype reset cmd_arch"), 0, "custom archetype can't be reset");
         assertEquals(helper, command(helper, "archetypes customArchetype delete cmd_arch"), 1, "delete archetype");
         assertEquals(helper, command(helper, "archetypes customClass delete cmd_class"), 1, "delete empty class");
         helper.assertTrue(ArchetypeLookup.getArchetype("cmd_class") == null && ArchetypeLookup.getSubArchetype("cmd_arch") == null, "both deleted");
      }finally{
         cleanUp(server, "cmd_arch", "cmd_arch2", "cmd_class", "cmd_bad_color");
      }
      helper.succeed();
   }

   @GameTest
   public void nonEmptyClassIsNotDeleted(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         customArchetype("cmd_member", customClass("cmd_full_class"));
         assertEquals(helper, command(helper, "archetypes customClass delete cmd_full_class"), 0, "class with archetypes");
         helper.assertTrue(ArchetypeLookup.getArchetype("cmd_full_class") != null, "class kept");
      }finally{
         cleanUp(server, "cmd_member", "cmd_full_class");
      }
      helper.succeed();
   }

   // A custom archetype's ability defaults were the abilities it was created with (none from commands or the editor),
   // so resetting its abilities wiped them until the next restart
   @GameTest
   public void customArchetypeAbilitiesAreNotReset(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         SubArchetype subArchetype = customArchetype("cmd_reset", customClass("cmd_reset_class"));
         subArchetype.setAbilities(Set.of(ArchetypeRegistry.LEAP, ArchetypeRegistry.SPEEDY));
         assertEquals(helper, command(helper, "archetypes resetArchetypeAbilities cmd_reset"), 0, "reset refused for a custom archetype");
         assertSetEquals(helper, subArchetype.getRawAbilities(), Set.of(ArchetypeRegistry.LEAP, ArchetypeRegistry.SPEEDY), "abilities kept");

         ArchetypeServerData.addAbility(server, ArchetypeRegistry.FOX, ArchetypeRegistry.LEAP);
         assertEquals(helper, command(helper, "archetypes resetArchetypeAbilities fox"), 1, "built-in reset");
         helper.assertTrue(!ArchetypeRegistry.FOX.hasEdits(), "built-in abilities reset");
      }finally{
         resetBuiltIn(server, "fox");
         cleanUp(server, "cmd_reset", "cmd_reset_class");
      }
      helper.succeed();
   }

   @GameTest
   public void enableAndDisableCommands(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      // Mock players all share a name, and a UUID isn't accepted where only players are
      player.addTag("cmd_target");
      try{
         assertEquals(helper, command(helper, "archetypes disableArchetype fox"), 1, "disable");
         assertEquals(helper, command(helper, "archetypes disableArchetype fox"), 0, "already disabled");
         assertEquals(helper, command(helper, "archetypes setArchetype @a[tag=cmd_target] fox"), 0, "a disabled archetype can't be set");
         helper.assertTrue(AncestralArchetypes.profile(player).getSubArchetypeId().isEmpty(), "player wasn't given it");
         assertEquals(helper, command(helper, "archetypes enableArchetype fox"), 1, "enable");
         assertEquals(helper, command(helper, "archetypes enableArchetype fox"), 0, "already enabled");
         assertEquals(helper, command(helper, "archetypes setArchetype @a[tag=cmd_target] fox"), 1, "set archetype");
         assertEquals(helper, AncestralArchetypes.profile(player).getSubArchetypeId(), "fox", "player has it");
         assertEquals(helper, command(helper, "archetypes disableArchetype not_an_archetype"), 0, "unknown archetype");
      }finally{
         removePlayer(player);
         resetBuiltIn(server, "fox");
      }
      helper.succeed();
   }

   @GameTest
   public void perArchetypeConfigCommands(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         assertEquals(helper, command(helper, "archetypes config frog leapCooldown 7"), 1, "set override");
         assertEquals(helper, ArchetypeConfig.getInt(ArchetypeRegistry.FROG, ArchetypeRegistry.LEAP_COOLDOWN), 7, "override applies");
         assertEquals(helper, command(helper, "archetypes config frog leapCooldown"), 1, "get override");
         assertEquals(helper, command(helper, "archetypes config frog leapCooldown -3"), 0, "below the minimum");
         assertEquals(helper, command(helper, "archetypes config frog leapCooldown 1.5"), 0, "a decimal for an int config");
         assertEquals(helper, command(helper, "archetypes config frog archetypeChangeCooldown 5"), 0, "a server-wide config can't be overridden");
         assertEquals(helper, command(helper, "archetypes config frog notAConfig 5"), 0, "unknown config");
         assertEquals(helper, command(helper, "archetypes config not_an_archetype leapCooldown 5"), 0, "unknown archetype");
         assertEquals(helper, ArchetypeConfig.getInt(ArchetypeRegistry.FROG, ArchetypeRegistry.LEAP_COOLDOWN), 7, "rejected values change nothing");

         assertEquals(helper, command(helper, "archetypes config frog leapCooldown reset"), 1, "reset one override");
         assertEquals(helper, command(helper, "archetypes config frog leapCooldown reset"), 0, "nothing left to reset");
         assertEquals(helper, command(helper, "archetypes config frog leapCooldown 9"), 1, "set again");
         assertEquals(helper, command(helper, "archetypes config breeze leapCooldown 9"), 1, "set on another archetype");
         helper.assertTrue(command(helper, "archetypes resetArchetypeConfigs all") >= 2, "reset all");
         helper.assertTrue(ArchetypeRegistry.FROG.getAdminConfigs().isEmpty() && ArchetypeRegistry.BREEZE.getAdminConfigs().isEmpty(), "all overrides removed");
      }finally{
         resetBuiltIn(server, "frog", "breeze");
      }
      helper.succeed();
   }

   // Class edits are cosmetic, but resetting one used to re-apply the archetype to every member, undoing
   // things like a slime's death shrink
   @GameTest
   public void resettingClassLeavesPlayersAlone(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      try{
         PlayerArchetypeData profile = AncestralArchetypes.profile(player);
         profile.changeArchetype(player, ArchetypeRegistry.SLIME, true);
         profile.changeDeathReductionSizeLevel(player, false);
         assertEquals(helper, profile.getDeathReductionSizeLevel(), 1, "slime shrank");

         assertEquals(helper, command(helper, "archetypes customClass modify gelatian color red"), 1, "modify class");
         assertEquals(helper, command(helper, "archetypes customClass reset gelatian"), 1, "reset class");
         helper.assertTrue(!ArchetypeRegistry.GELATIAN.isModified(), "class reset");
         assertEquals(helper, profile.getDeathReductionSizeLevel(), 1, "the member player wasn't re-applied");
         assertEquals(helper, command(helper, "archetypes customClass reset gelatian"), 0, "nothing to reset");
      }finally{
         removePlayer(player);
         resetBuiltIn(server, "gelatian");
      }
      helper.succeed();
   }

   @GameTest
   public void exportAndImportByFile(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Path file = ArchetypeServerData.exportDirectory().resolve("archetype-cmd_export.json");
      try{
         SubArchetype subArchetype = customArchetype("cmd_export", customClass("cmd_export_class"), ArchetypeRegistry.SPEEDY);
         assertEquals(helper, command(helper, "archetypes customArchetype export cmd_export"), 1, "export");
         helper.assertTrue(Files.isRegularFile(file), "export file written");
         helper.assertTrue(ArchetypeServerData.exportFiles().contains("archetype-cmd_export"), "export is listed for import");

         assertEquals(helper, command(helper, "archetypes customArchetype import archetype-cmd_export"), 0, "import refuses an existing archetype");
         subArchetype.setColor(0x111111);
         assertEquals(helper, command(helper, "archetypes customArchetype import archetype-cmd_export overwrite"), 1, "import with overwrite");
         assertEquals(helper, ArchetypeLookup.getSubArchetype("cmd_export").getColor(), 0x654321, "overwritten from the file");

         cleanUp(server, "cmd_export", "cmd_export_class");
         assertEquals(helper, command(helper, "archetypes customArchetype import archetype-cmd_export.json"), 1, "import with the file extension");
         helper.assertTrue(ArchetypeLookup.getArchetype("cmd_export_class") != null, "bundled class imported");
         assertEquals(helper, command(helper, "archetypes customArchetype import .."), 0, "paths outside the export folder are refused");
      }finally{
         cleanUp(server, "cmd_export", "cmd_export_class");
         try{
            Files.deleteIfExists(file);
         }catch(IOException ignored){}
      }
      helper.succeed();
   }
}
