package net.borisshoes.ancestralarchetypes;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.borisshoes.borislib.datastorage.DataAccess;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import static net.borisshoes.ancestralarchetypes.TestUtil.*;

public class ArchetypeServerDataTests {

   @GameTest
   public void customArchetypeExportsWithItsClass(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         Archetype archetype = customClass("sd_class");
         SubArchetype subArchetype = customArchetype("sd_arch", archetype, ArchetypeRegistry.LEAP, ArchetypeRegistry.SPEEDY);
         ArchetypeServerData.setConfig(subArchetype, ArchetypeRegistry.LEAP_COOLDOWN, 7);
         subArchetype.setDescription(Component.literal("Custom description"));

         JsonObject json = ArchetypeServerData.exportArchetype(server, subArchetype);
         helper.assertTrue(json.has("class"), "an archetype in a custom class exports the class too");
         helper.assertTrue(!json.get("builtIn").getAsBoolean(), "custom export is not marked built-in");

         // Through the share string, as another server would receive it
         JsonObject received = ArchetypeServerData.readImport(ArchetypeServerData.shareString(json));
         helper.assertTrue(received.equals(json), "share string decodes to the same json");

         cleanUp(server, "sd_arch", "sd_class");
         List<Component> notes = notes();
         SubArchetype imported = ArchetypeServerData.importArchetype(server, received, false, notes::add);

         helper.assertTrue(hasNote(notes, "class_added"), "the bundled class is reported as added");
         Archetype importedClass = ArchetypeLookup.getArchetype("sd_class");
         helper.assertTrue(importedClass != null && !importedClass.isBuiltIn(), "the bundled class is created");
         helper.assertTrue(imported.getArchetype() == importedClass, "archetype is placed in the imported class");
         assertEquals(helper, importedClass.color(), 0x123456, "class color");
         assertEquals(helper, imported.getName().getString(), "Archetype sd_arch", "name");
         assertEquals(helper, imported.getRawDescription().getString(), "Custom description", "description");
         assertEquals(helper, imported.getColor(), 0x654321, "color");
         helper.assertTrue(imported.getEntityType() == EntityTypes.PIG, "entity type");
         helper.assertTrue(imported.getDisplayItem().item().value() == Items.STONE, "display item");
         assertSetEquals(helper, imported.getRawAbilities(), Set.of(ArchetypeRegistry.LEAP, ArchetypeRegistry.SPEEDY), "abilities");
         assertEquals(helper, ArchetypeConfig.getInt(imported, ArchetypeRegistry.LEAP_COOLDOWN), 7, "config override");
         helper.assertTrue(imported.isEnabled(), "enabled");
      }finally{
         cleanUp(server, "sd_arch", "sd_class");
      }
      helper.succeed();
   }

   @GameTest
   public void importRefusesConflicts(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         Archetype archetype = customClass("sd_conflict_class");
         SubArchetype subArchetype = customArchetype("sd_conflict", archetype, ArchetypeRegistry.LEAP);
         JsonObject json = ArchetypeServerData.exportArchetype(server, subArchetype);

         expectImportError(helper, "archetype_exists", () -> ArchetypeServerData.importArchetype(server, json, false, note -> {}));

         subArchetype.setColor(0x000001);
         ArchetypeServerData.importArchetype(server, json, true, note -> {});
         assertEquals(helper, ArchetypeLookup.getSubArchetype("sd_conflict").getColor(), 0x654321, "overwrite restores the exported color");

         expectImportError(helper, "wrong_type", () -> ArchetypeServerData.importClass(server, json, false, note -> {}));

         JsonObject builtInId = json.deepCopy();
         builtInId.getAsJsonObject("archetype").addProperty("id", "axolotl");
         expectImportError(helper, "built_in_id", () -> ArchetypeServerData.importArchetype(server, builtInId, true, note -> {}));

         JsonObject notBuiltIn = json.deepCopy();
         notBuiltIn.addProperty("builtIn", true);
         notBuiltIn.getAsJsonObject("archetype").addProperty("id", "sd_never_existed");
         expectImportError(helper, "not_built_in", () -> ArchetypeServerData.importArchetype(server, notBuiltIn, false, note -> {}));

         JsonObject unknownClass = json.deepCopy();
         unknownClass.remove("class");
         unknownClass.getAsJsonObject("archetype").addProperty("id", "sd_orphan");
         unknownClass.getAsJsonObject("archetype").addProperty("class", "sd_missing_class");
         expectImportError(helper, "unknown_class", () -> ArchetypeServerData.importArchetype(server, unknownClass, false, note -> {}));
         helper.assertTrue(ArchetypeLookup.getSubArchetype("sd_orphan") == null, "a failed import adds nothing");

         JsonObject badId = json.deepCopy();
         badId.remove("class");
         badId.getAsJsonObject("archetype").addProperty("id", "leapCooldown");
         expectAnyImportError(helper, () -> ArchetypeServerData.importArchetype(server, badId, false, note -> {}));

         expectImportError(helper, "not_found", () -> ArchetypeServerData.readImport("definitely-not-a-file-or-share-string"));
      }finally{
         cleanUp(server, "sd_conflict", "sd_orphan", "sd_conflict_class");
      }
      helper.succeed();
   }

   @GameTest
   public void bundledClassThatFailsDoesNotLeaveArchetypeClassless(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         Archetype archetype = customClass("sd_broken_class");
         SubArchetype subArchetype = customArchetype("sd_broken_arch", archetype);
         JsonObject json = ArchetypeServerData.exportArchetype(server, subArchetype);
         cleanUp(server, "sd_broken_arch", "sd_broken_class");

         // A class whose display item doesn't exist on this server can't be created
         json.getAsJsonObject("class").add("displayItem", JsonParser.parseString("{\"id\":\"somemod:missing_item\"}"));
         expectAnyImportError(helper, () -> ArchetypeServerData.importArchetype(server, json, false, note -> {}));
         helper.assertTrue(ArchetypeLookup.getSubArchetype("sd_broken_arch") == null, "the archetype isn't created without its class");
      }finally{
         cleanUp(server, "sd_broken_arch", "sd_broken_class");
      }
      helper.succeed();
   }

   @GameTest
   public void builtInEditsExportAsDifferences(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      SubArchetype axolotl = ArchetypeRegistry.AXOLOTL;
      try{
         axolotl.setName(Component.literal("Mudpuppy"));
         ArchetypeServerData.addAbility(server, axolotl, ArchetypeRegistry.LEAP);
         ArchetypeServerData.removeAbility(server, axolotl, ArchetypeRegistry.SLIPPERY);
         ArchetypeServerData.setConfig(axolotl, ArchetypeRegistry.REGENERATION_RATE, 3.0);
         ArchetypeServerData.setEnabled(server, axolotl, false);

         JsonObject json = ArchetypeServerData.exportArchetype(server, axolotl);
         JsonObject entry = json.getAsJsonObject("archetype");
         helper.assertTrue(json.get("builtIn").getAsBoolean(), "built-in export is marked built-in");
         helper.assertTrue(!entry.has("color") && !entry.has("displayItem") && !entry.has("abilities"), "unedited fields aren't exported");
         assertEquals(helper, entry.getAsJsonArray("addedAbilities").get(0).getAsString(), "leap", "added abilities");
         assertEquals(helper, entry.getAsJsonArray("removedAbilities").get(0).getAsString(), "slippery", "removed abilities");

         ArchetypeServerData.resetToDefaults(server, axolotl);
         ArchetypeServerData.setEnabled(server, axolotl, true);
         helper.assertTrue(!axolotl.isModified(), "axolotl was reset");

         ArchetypeServerData.importArchetype(server, json, false, note -> {});
         assertEquals(helper, axolotl.getName().getString(), "Mudpuppy", "name edit");
         helper.assertTrue(axolotl.getRawAbilities().contains(ArchetypeRegistry.LEAP), "added ability");
         helper.assertTrue(!axolotl.getRawAbilities().contains(ArchetypeRegistry.SLIPPERY), "removed ability");
         helper.assertTrue(axolotl.getRawAbilities().contains(ArchetypeRegistry.GOOD_SWIMMER), "untouched default ability");
         assertEquals(helper, ArchetypeConfig.getDouble(axolotl, ArchetypeRegistry.REGENERATION_RATE), 3.0, "config edit");
         helper.assertTrue(!axolotl.isEnabled(), "disabled state");

         expectImportError(helper, "archetype_exists", () -> ArchetypeServerData.importArchetype(server, json, false, note -> {}));
      }finally{
         resetBuiltIn(server, "axolotl");
      }
      helper.succeed();
   }

   @GameTest
   public void unknownValuesAreSkippedWithNotes(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      SubArchetype fox = ArchetypeRegistry.FOX;
      try{
         EntityType<?> defaultType = fox.getEntityType();
         JsonObject json = JsonParser.parseString("""
               {"type":"archetype","version":1,"builtIn":true,"archetype":{
                  "id":"fox",
                  "entityType":"somemod:missing_mob",
                  "addedAbilities":["leap","somemod_ability"],
                  "configs":{"leapCooldown":-4,"notAConfig":1,"leapMaxChargeTime":"text","fireballCooldown":5}
               }}""").getAsJsonObject();
         List<Component> notes = notes();
         ArchetypeServerData.importArchetype(server, json, false, notes::add);

         helper.assertTrue(hasNote(notes, "unknown_entity_type"), "unknown entity type is noted");
         helper.assertTrue(fox.getEntityType() == defaultType, "an unknown entity type keeps the archetype's entity type");
         helper.assertTrue(hasNote(notes, "unknown_ability"), "unknown ability is noted");
         helper.assertTrue(fox.getRawAbilities().contains(ArchetypeRegistry.LEAP), "known abilities still apply");
         helper.assertTrue(hasNote(notes, "unknown_config"), "unknown config is noted");
         helper.assertTrue(hasNote(notes, "config_failed"), "invalid config values are noted");
         helper.assertTrue(!fox.getAdminConfigs().containsKey("leapCooldown"), "an out of range value isn't applied");
         helper.assertTrue(!fox.getAdminConfigs().containsKey("leapMaxChargeTime"), "a wrong type value isn't applied");
         helper.assertTrue(fox.getAdminConfigs().containsKey("fireballCooldown"), "a valid override for an ability the archetype lacks still applies");
      }finally{
         resetBuiltIn(server, "fox");
      }
      helper.succeed();
   }

   @GameTest
   public void setupRoundTrips(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         Archetype archetype = customClass("sd_setup_class");
         SubArchetype custom = customArchetype("sd_setup_arch", archetype, ArchetypeRegistry.LEAP);
         ArchetypeServerData.setConfig(custom, ArchetypeRegistry.LEAP_COOLDOWN, 12);
         ArchetypeRegistry.WOLF.setArchetype(archetype);
         ArchetypeRegistry.WOLF.setEntityType(null);
         ArchetypeServerData.removeAbility(server, ArchetypeRegistry.WOLF, ArchetypeRegistry.PACK_HUNTER);
         ArchetypeRegistry.CANID.setColor(0x00FF00);
         ArchetypeServerData.setEnabled(server, ArchetypeRegistry.FOX, false);

         JsonObject json = ArchetypeServerData.exportSetup(server);
         resetBuiltIn(server, "wolf", "fox", "canid");
         cleanUp(server, "sd_setup_arch", "sd_setup_class");

         List<Component> notes = notes();
         ArchetypeServerData.importSetup(server, json, notes::add);
         helper.assertTrue(notes.isEmpty(), "a clean setup imports without notes: " + notes);

         Archetype importedClass = ArchetypeLookup.getArchetype("sd_setup_class");
         SubArchetype importedArch = ArchetypeLookup.getSubArchetype("sd_setup_arch");
         helper.assertTrue(importedClass != null && importedArch != null, "custom entries are restored");
         assertEquals(helper, ArchetypeConfig.getInt(importedArch, ArchetypeRegistry.LEAP_COOLDOWN), 12, "custom config");
         helper.assertTrue(ArchetypeRegistry.WOLF.getArchetype() == importedClass, "built-in moved into a custom class");
         helper.assertTrue(ArchetypeRegistry.WOLF.getEntityType() == null, "entity type cleared");
         helper.assertTrue(!ArchetypeRegistry.WOLF.getRawAbilities().contains(ArchetypeRegistry.PACK_HUNTER), "removed ability");
         assertEquals(helper, ArchetypeRegistry.CANID.color(), 0x00FF00, "class color");
         helper.assertTrue(!ArchetypeRegistry.FOX.isEnabled(), "disabled archetype");
      }finally{
         resetBuiltIn(server, "wolf", "fox", "canid");
         cleanUp(server, "sd_setup_arch", "sd_setup_class");
      }
      helper.succeed();
   }

   @GameTest
   public void saveFileRoundTrips(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ArchetypeServerData data = DataAccess.getGlobal(ArchetypeServerData.KEY);
      try{
         Archetype archetype = customClass("sd_save_class");
         customArchetype("sd_save_arch", archetype, ArchetypeRegistry.SPEEDY);
         ArchetypeRegistry.BLAZE.setName(Component.literal("Inferno"));
         ArchetypeServerData.addAbility(server, ArchetypeRegistry.BLAZE, ArchetypeRegistry.LEAP);

         CompoundTag saved = new CompoundTag();
         data.writeNbt(saved);
         resetBuiltIn(server, "blaze");
         cleanUp(server, "sd_save_arch", "sd_save_class");

         data.read(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), saved));
         // Until the server applies the data, a save writes back what was read
         CompoundTag beforeLoad = new CompoundTag();
         data.writeNbt(beforeLoad);
         helper.assertTrue(beforeLoad.equals(saved), "unapplied data is saved unchanged");

         ArchetypeServerData.load(server);
         helper.assertTrue(ArchetypeLookup.getSubArchetype("sd_save_arch") != null, "custom archetype loads");
         assertEquals(helper, ArchetypeRegistry.BLAZE.getName().getString(), "Inferno", "built-in name edit loads");
         helper.assertTrue(ArchetypeRegistry.BLAZE.getRawAbilities().contains(ArchetypeRegistry.LEAP), "built-in ability edit loads");

         CompoundTag resaved = new CompoundTag();
         data.writeNbt(resaved);
         helper.assertTrue(resaved.equals(saved), "loading and saving again gives the same data");
      }finally{
         resetBuiltIn(server, "blaze");
         cleanUp(server, "sd_save_arch", "sd_save_class");
      }
      helper.succeed();
   }

   @GameTest
   public void legacyAbilitiesMigrateWithNewDefaults(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      try{
         // What 1.x saved: every archetype's full ability set. Copper golem's 1.x defaults, with an admin edit
         CompoundTag legacy = new CompoundTag();
         legacy.put("copper_golem", abilityList("copper_eater", "half_sized", "lightweight", "soft_hitter", "resilient_joints",
               "no_regen", "health_based_sprint", "projectile_resistant", "leap"));
         // Cat's 1.x defaults, unedited
         legacy.put("cat", abilityList("carnivore", "cat_scare", "no_fall_damage", "sneaky", "speedy"));
         legacy.put("not_an_archetype", abilityList("leap"));

         int changed = LegacyAbilityStorage.apply(legacy);
         assertEquals(helper, changed, 1, "archetypes with edits");

         Set<ArchetypeAbility> expected = new HashSet<>(ArchetypeRegistry.COPPER_GOLEM.getDefaultAbilities());
         expected.remove(ArchetypeRegistry.WAX_SHIELD);
         expected.add(ArchetypeRegistry.LEAP);
         assertSetEquals(helper, ArchetypeRegistry.COPPER_GOLEM.getRawAbilities(), expected, "copper golem keeps its edits and gains the reworked abilities");
         helper.assertTrue(!ArchetypeRegistry.CAT.hasEdits(), "an unedited 1.x set isn't treated as an edit");
      }finally{
         resetBuiltIn(server, "copper_golem", "cat");
      }
      helper.succeed();
   }

   private static ListTag abilityList(String... ids){
      ListTag list = new ListTag();
      for(String id : ids) list.add(StringTag.valueOf(id));
      return list;
   }

   private static void expectImportError(GameTestHelper helper, String key, Supplier<?> action){
      try{
         action.get();
      }catch(ArchetypeServerData.ImportException e){
         String expected = "text.ancestralarchetypes.data." + key;
         if(e.text().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents contents && contents.getKey().equals(expected)) return;
         helper.fail("Expected import error " + key + " but got " + e.getMessage());
      }
      helper.fail("Expected import error " + key);
   }

   private static void expectAnyImportError(GameTestHelper helper, Supplier<?> action){
      try{
         action.get();
      }catch(ArchetypeServerData.ImportException e){
         return;
      }
      helper.fail("Expected the import to fail");
   }
}
