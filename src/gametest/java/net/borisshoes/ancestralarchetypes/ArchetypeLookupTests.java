package net.borisshoes.ancestralarchetypes;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

import static net.borisshoes.ancestralarchetypes.TestUtil.*;

public class ArchetypeLookupTests {

   @GameTest
   public void idValidation(GameTestHelper helper){
      helper.assertTrue(ArchetypeLookup.idError("my_archetype_2") == null, "a lowercase id is valid");
      assertEquals(helper, ArchetypeLookup.idError("Bad"), "command.ancestralarchetypes.id_invalid", "uppercase id");
      assertEquals(helper, ArchetypeLookup.idError("has space"), "command.ancestralarchetypes.id_invalid", "id with a space");
      assertEquals(helper, ArchetypeLookup.idError(""), "command.ancestralarchetypes.id_invalid", "empty id");
      assertEquals(helper, ArchetypeLookup.idError("a".repeat(33)), "command.ancestralarchetypes.id_invalid", "33 character id");
      helper.assertTrue(ArchetypeLookup.idError("a".repeat(32)) == null, "a 32 character id is valid");
      for(String reserved : List.of("all", "none", "reset", "resetall", "hand")){
         assertEquals(helper, ArchetypeLookup.idError(reserved), "command.ancestralarchetypes.id_reserved", "reserved id " + reserved);
      }
      // Config names are reserved so /archetypes config <name> can't mean both a config and an archetype
      assertEquals(helper, ArchetypeLookup.idError("leapcooldown"), "command.ancestralarchetypes.id_reserved", "config name as id");
      helper.succeed();
   }

   @GameTest
   public void customEntriesAreAddedAndRemoved(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         int generation = ArchetypeLookup.generation();
         Archetype archetype = customClass("lt_class");
         helper.assertTrue(ArchetypeLookup.generation() != generation, "adding a class changes the generation");
         SubArchetype subArchetype = customArchetype("lt_arch", archetype);

         helper.assertTrue(ArchetypeLookup.getArchetype("lt_class") == archetype, "custom class is looked up by id");
         helper.assertTrue(ArchetypeLookup.subArchetypesOf(archetype).contains(subArchetype), "custom archetype is listed under its class");
         helper.assertTrue(ArchetypeLookup.selectableArchetypes().contains(archetype), "a class with an enabled archetype is selectable");

         helper.assertTrue(!ArchetypeServerData.createClass(new Archetype("lt_class", false, Component.literal("x"), Component.empty(), new ItemStackTemplate(Items.DIRT), 0)), "duplicate class id is refused");
         helper.assertTrue(!ArchetypeLookup.addCustom(ArchetypeRegistry.AXOLOTL), "a built-in archetype can't be added as custom");
         helper.assertTrue(!ArchetypeLookup.removeCustom(ArchetypeRegistry.AXOLOTL), "a built-in archetype can't be removed");
         helper.assertTrue(!ArchetypeServerData.deleteClass(archetype), "a class with archetypes can't be deleted");

         ArchetypeServerData.setEnabled(server, subArchetype, false);
         helper.assertTrue(!ArchetypeLookup.selectableArchetypes().contains(archetype), "a class with only disabled archetypes isn't selectable");
         helper.assertTrue(ArchetypeLookup.enabledSubArchetypesOf(archetype).isEmpty(), "disabled archetype isn't listed as enabled");

         helper.assertTrue(ArchetypeServerData.deleteArchetype(server, subArchetype) >= 0, "custom archetype is deleted");
         helper.assertTrue(ArchetypeLookup.getSubArchetype("lt_arch") == null, "deleted archetype is gone");
         helper.assertTrue(ArchetypeServerData.deleteClass(archetype), "empty custom class is deleted");
         helper.assertTrue(ArchetypeLookup.getArchetype("lt_class") == null, "deleted class is gone");
      }finally{
         cleanUp(server, "lt_arch", "lt_class");
      }
      helper.succeed();
   }

   @GameTest
   public void overridingAbilitiesAreDropped(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         SubArchetype subArchetype = customArchetype("lt_override", customClass("lt_override_class"),
               ArchetypeRegistry.TALL_SIZED, ArchetypeRegistry.GIANT_SIZED, ArchetypeRegistry.HALVED_FALL_DAMAGE, ArchetypeRegistry.NO_FALL_DAMAGE, ArchetypeRegistry.SPEEDY);
         assertSetEquals(helper, subArchetype.getActualAbilities(), Set.of(ArchetypeRegistry.GIANT_SIZED, ArchetypeRegistry.NO_FALL_DAMAGE, ArchetypeRegistry.SPEEDY), "overridden abilities are dropped");
         helper.assertTrue(subArchetype.getRawAbilities().contains(ArchetypeRegistry.TALL_SIZED), "raw abilities keep overridden ones");
         // Salmon has Good and Great Swimmer on purpose, Great Swimmer doesn't override it
         helper.assertTrue(ArchetypeRegistry.SALMON.getActualAbilities().contains(ArchetypeRegistry.GOOD_SWIMMER), "abilities without an override are kept");
      }finally{
         cleanUp(server, "lt_override", "lt_override_class");
      }
      helper.succeed();
   }

   @GameTest
   public void builtInEditsAreTrackedAndReset(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      SubArchetype fox = ArchetypeRegistry.FOX;
      try{
         helper.assertTrue(!fox.hasEdits() && !fox.isModified(), "fox starts unedited");
         int defaultColor = fox.getColor();
         fox.setColor(0xFF0000);
         helper.assertTrue(fox.hasEdits(), "a color override is an edit");
         assertEquals(helper, fox.getColor(), 0xFF0000, "overridden color");
         ArchetypeServerData.resetToDefaults(server, fox);
         assertEquals(helper, fox.getColor(), defaultColor, "color is reset");
         helper.assertTrue(!fox.hasEdits(), "reset removes edits");

         ArchetypeServerData.setEnabled(server, fox, false);
         helper.assertTrue(fox.isModified() && !fox.hasEdits(), "disabling is a modification but not an edit");
         ArchetypeServerData.resetToDefaults(server, fox);
         helper.assertTrue(!fox.isEnabled(), "resetting an archetype keeps it disabled");

         fox.setEntityType(null);
         helper.assertTrue(fox.getEntityType() == null && fox.hasEdits(), "entity type can be overridden to none");
         fox.resetEntityType();
         helper.assertTrue(fox.getEntityType() != null && !fox.hasEdits(), "entity type override is cleared");

         ArchetypeServerData.addAbility(server, fox, ArchetypeRegistry.LEAP);
         helper.assertTrue(fox.hasEdits(), "an added ability is an edit");
         ArchetypeServerData.removeAbility(server, fox, ArchetypeRegistry.LEAP);
         helper.assertTrue(!fox.hasEdits(), "removing the added ability is no longer an edit");
      }finally{
         resetBuiltIn(server, "fox");
      }
      helper.succeed();
   }
}
