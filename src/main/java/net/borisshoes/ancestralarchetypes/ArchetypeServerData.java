package net.borisshoes.ancestralarchetypes;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.OptionalDynamic;
import com.mojang.serialization.RecordBuilder;
import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.config.IConfigSetting;
import net.borisshoes.borislib.datastorage.DataAccess;
import net.borisshoes.borislib.datastorage.DataKey;
import net.borisshoes.borislib.datastorage.DataRegistry;
import net.borisshoes.borislib.datastorage.StorableData;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.storage.ValueInput;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.*;

/**
 * World-saved state for archetype classes and archetypes: edits to built-in entries and the full definitions of
 * custom ones. The live state is held by the models in {@link ArchetypeLookup}; this class only moves it between
 * the lookup and the save file, and between the lookup and export files.
 * <p>
 * Built-in entries are saved as differences from their code defaults (abilities as added/removed sets), so changes
 * to the defaults in a mod update still reach worlds that only edited other fields.
 * <p>
 * Layout, under {@code data} (exports of the whole setup use the same layout under {@code setup}):
 * <pre>
 * version: 1
 * classes:          { &lt;id&gt;: { id, name?, description?, displayItem?, color? } }       edits to built-in classes
 * archetypes:       { &lt;id&gt;: { id, name?, description?, displayItem?, color?, class?,
 *                            entityType?, addedAbilities?, removedAbilities?, enabled?, configs? } }  edits to built-in archetypes
 * customClasses:    [ { id, name, description, displayItem, color } ]
 * customArchetypes: [ { id, name, description, displayItem, color, class, entityType, abilities, enabled, configs } ]
 * </pre>
 * An {@code entityType} of {@code ""} means no entity type. {@code configs} maps config names to admin overrides.
 * Single class and archetype exports hold one of these entries plus a {@code builtIn} flag, and an archetype export
 * also holds its class when that class is custom.
 */
public class ArchetypeServerData implements StorableData {

   public static final DataKey<ArchetypeServerData> KEY = DataRegistry.register(DataKey.ofGlobal(archetypesId("archetype_server_data"), ArchetypeServerData::new));

   private static final int VERSION = 1;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   private static final Pattern FILE_NAME = Pattern.compile("[A-Za-z0-9_.+-]+");

   // Data read from disk that has not been applied to the lookup yet. Written back unchanged until it is, so a save
   // before the server finishes starting can't overwrite it with whatever the lookup holds (defaults or another world's edits).
   private CompoundTag pending;
   private boolean applied;

   private ArchetypeServerData(){}

   @Override
   public void read(ValueInput view){
      this.pending = view.read("data", CompoundTag.CODEC).orElse(new CompoundTag());
      this.applied = false;
   }

   @Override
   public void writeNbt(CompoundTag tag){
      if(!applied){
         if(pending != null) tag.put("data", pending.copy());
         return;
      }
      if(BorisLib.SERVER == null){
         LOGGER.warn("Tried to save archetype data without a running server, skipping");
         return;
      }
      tag.put("data", encodeSetup(ops(BorisLib.SERVER, NbtOps.INSTANCE)));
   }

   public static void load(MinecraftServer server){
      ArchetypeServerData data = DataAccess.getGlobal(KEY);
      ArchetypeLookup.resetToDefaults();
      boolean fresh = data.pending == null || !data.pending.contains("version");
      if(!fresh){
         decodeSetup(new Dynamic<>(ops(server, NbtOps.INSTANCE), data.pending), note -> LOGGER.warn(note.getString()));
      }
      data.pending = null;
      data.applied = true;
      if(fresh){
         LegacyAbilityStorage.migrate();
      }
      DataAccess.markGlobalDirty();
      ArchetypeLookup.invalidate();
      for(SubArchetype subArchetype : ArchetypeLookup.subArchetypes()){
         pushUpdateToPlayers(server, subArchetype);
      }
   }

   public static boolean addAbility(MinecraftServer server, SubArchetype subArchetype, ArchetypeAbility ability){
      boolean changed = subArchetype.addAbility(ability);
      if(changed) changed(server, subArchetype);
      return changed;
   }

   public static boolean removeAbility(MinecraftServer server, SubArchetype subArchetype, ArchetypeAbility ability){
      boolean changed = subArchetype.removeAbility(ability);
      if(changed) changed(server, subArchetype);
      return changed;
   }

   public static int setEnabled(MinecraftServer server, SubArchetype subArchetype, boolean enabled){
      if(subArchetype.isEnabled() == enabled) return -1;
      subArchetype.setEnabled(enabled);
      DataAccess.markGlobalDirty();
      ArchetypeLookup.invalidate();
      return enabled ? 0 : revokeFromPlayers(server, subArchetype);
   }

   public static int revokeFromPlayers(MinecraftServer server, SubArchetype subArchetype){
      int count = 0;
      for(ServerPlayer player : server.getPlayerList().getPlayers()){
         PlayerArchetypeData data = AncestralArchetypes.profile(player);
         if(!subArchetype.getId().equals(data.getSubArchetypeId())) continue;
         data.archetypeUnavailable(player);
         count++;
      }
      return count;
   }

   public static void setConfig(SubArchetype subArchetype, IConfigSetting<?> setting, Object value){
      subArchetype.setConfig(setting.getName(), value);
      DataAccess.markGlobalDirty();
   }

   public static boolean resetConfigs(SubArchetype subArchetype){
      boolean changed = subArchetype.resetConfigs();
      if(changed) DataAccess.markGlobalDirty();
      return changed;
   }

   public static boolean createClass(Archetype archetype){
      if(!ArchetypeLookup.addCustom(archetype)) return false;
      DataAccess.markGlobalDirty();
      return true;
   }

   public static boolean createArchetype(SubArchetype subArchetype){
      if(!ArchetypeLookup.addCustom(subArchetype)) return false;
      DataAccess.markGlobalDirty();
      return true;
   }

   public static boolean deleteClass(Archetype archetype){
      if(!ArchetypeLookup.subArchetypesOf(archetype).isEmpty()) return false;
      if(!ArchetypeLookup.removeCustom(archetype)) return false;
      DataAccess.markGlobalDirty();
      return true;
   }

   public static int deleteArchetype(MinecraftServer server, SubArchetype subArchetype){
      int reverted = revokeFromPlayers(server, subArchetype);
      if(!ArchetypeLookup.removeCustom(subArchetype)) return -1;
      DataAccess.markGlobalDirty();
      return reverted;
   }

   public static void edited(){
      DataAccess.markGlobalDirty();
      ArchetypeLookup.invalidate();
   }

   public static void resetToDefaults(MinecraftServer server, SubArchetype subArchetype){
      boolean enabled = subArchetype.isEnabled();
      subArchetype.resetToDefaults();
      subArchetype.setEnabled(enabled);
      changed(server, subArchetype);
   }
   
   public static void resetToDefaults(Archetype archetype){
      archetype.resetToDefaults();
      edited();
   }

   public static void resetAbilities(MinecraftServer server, SubArchetype subArchetype){
      subArchetype.resetAbilities();
      changed(server, subArchetype);
   }

   public static void changed(MinecraftServer server, SubArchetype subArchetype){
      DataAccess.markGlobalDirty();
      ArchetypeLookup.invalidate();
      pushUpdateToPlayers(server, subArchetype);
   }

   public static void pushUpdateToPlayers(MinecraftServer server, SubArchetype subArchetype){
      for(ServerPlayer player : server.getPlayerList().getPlayers()){
         PlayerArchetypeData data = AncestralArchetypes.profile(player);
         if(!subArchetype.equals(data.getSubArchetype())) continue;
         data.changeArchetype(player, data.getSubArchetype(), true);
      }
   }

   public static class ImportException extends RuntimeException {
      private final Component text;

      public ImportException(Component text){
         super(text.getString());
         this.text = text;
      }

      public Component text(){
         return text;
      }
   }

   public static Path exportDirectory(){
      return FabricLoader.getInstance().getConfigDir().resolve(MOD_ID).resolve("exports");
   }

   public static JsonObject exportClass(MinecraftServer server, Archetype archetype){
      JsonObject root = exportRoot("class", archetype.isBuiltIn());
      root.add("class", encodeClass(ops(server, JsonOps.INSTANCE), archetype));
      return root;
   }

   public static JsonObject exportArchetype(MinecraftServer server, SubArchetype subArchetype){
      RegistryOps<JsonElement> ops = ops(server, JsonOps.INSTANCE);
      JsonObject root = exportRoot("archetype", subArchetype.isBuiltIn());
      root.add("archetype", encodeArchetype(ops, subArchetype));
      Archetype archetype = subArchetype.getArchetype();
      if(archetype != null && !archetype.isBuiltIn()) root.add("class", encodeClass(ops, archetype));
      return root;
   }

   public static JsonObject exportSetup(MinecraftServer server){
      JsonObject root = exportRoot("setup", null);
      root.add("setup", encodeSetup(ops(server, JsonOps.INSTANCE)));
      return root;
   }

   private static JsonObject exportRoot(String type, Boolean builtIn){
      JsonObject root = new JsonObject();
      root.addProperty("type", type);
      root.addProperty("version", VERSION);
      root.addProperty("modVersion", modVersion());
      if(builtIn != null) root.addProperty("builtIn", builtIn);
      return root;
   }

   private static String modVersion(){
      return FabricLoader.getInstance().getModContainer(MOD_ID).map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
   }

   public static Path writeExport(String name, JsonObject json) throws IOException{
      Path directory = exportDirectory();
      Files.createDirectories(directory);
      Path file = directory.resolve(name + ".json");
      Files.writeString(file, GSON.toJson(json), StandardCharsets.UTF_8);
      return file;
   }

   public static String freeExportName(String base){
      String name = base;
      for(int i = 2; Files.exists(exportDirectory().resolve(name + ".json")); i++){
         name = base + "-" + i;
      }
      return name;
   }

   // Gzipped and URL-safe Base64 encoded, so it fits a single word argument
   public static String shareString(JsonObject json){
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      try(GZIPOutputStream gzip = new GZIPOutputStream(bytes)){
         gzip.write(json.toString().getBytes(StandardCharsets.UTF_8));
      }catch(IOException e){
         throw new UncheckedIOException(e);
      }
      return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
   }

   public static List<String> exportFiles(){
      try(Stream<Path> files = Files.list(exportDirectory())){
         return files.filter(Files::isRegularFile)
               .map(file -> file.getFileName().toString())
               .filter(name -> name.endsWith(".json"))
               .map(name -> name.substring(0, name.length() - 5))
               .filter(name -> FILE_NAME.matcher(name).matches())
               .sorted().toList();
      }catch(IOException e){
         return List.of();
      }
   }

   // Reads an export file name (with or without .json) or a share string
   public static JsonObject readImport(String source){
      Path file = importFile(source);
      String text;
      if(file != null){
         try{
            text = Files.readString(file, StandardCharsets.UTF_8);
         }catch(IOException e){
            throw new ImportException(note("read_failed", file.getFileName().toString(), String.valueOf(e.getMessage())));
         }
      }else{
         try(GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(Base64.getUrlDecoder().decode(source)))){
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
         }catch(IllegalArgumentException | IOException e){
            throw new ImportException(note("not_found", source.length() > 40 ? source.substring(0, 40) + "..." : source));
         }
      }
      try{
         JsonElement json = JsonParser.parseString(text);
         if(!json.isJsonObject()) throw new JsonParseException("not a JSON object");
         return json.getAsJsonObject();
      }catch(JsonParseException e){
         throw new ImportException(note("invalid_json", String.valueOf(e.getMessage())));
      }
   }

   private static Path importFile(String name){
      if(!FILE_NAME.matcher(name).matches()) return null;
      Path directory = exportDirectory().toAbsolutePath().normalize();
      for(String candidate : List.of(name, name + ".json")){
         Path file = directory.resolve(candidate).normalize();
         if(directory.equals(file.getParent()) && Files.isRegularFile(file)) return file;
      }
      return null;
   }

   public static Archetype importClass(MinecraftServer server, JsonObject root, boolean overwrite, Consumer<Component> notes){
      Dynamic<JsonElement> entry = section(server, root, "class", notes);
      String id = requireId(entry);
      Archetype existing = ArchetypeLookup.getArchetype(id);
      if(isBuiltInExport(root)){
         if(existing == null || !existing.isBuiltIn()) throw new ImportException(note("not_built_in", id));
         if(existing.isModified() && !overwrite) throw new ImportException(note("class_exists", id));
      }else if(existing != null){
         if(existing.isBuiltIn()) throw new ImportException(note("built_in_id", id));
         if(!overwrite) throw new ImportException(note("class_exists", id));
      }else{
         checkNewId(id);
         Archetype archetype = decodeCustomClass(entry, notes);
         createClass(archetype);
         return archetype;
      }
      existing.resetToDefaults();
      applyClass(existing, entry, notes);
      edited();
      return existing;
   }

   public static SubArchetype importArchetype(MinecraftServer server, JsonObject root, boolean overwrite, Consumer<Component> notes){
      Dynamic<JsonElement> entry = section(server, root, "archetype", notes);
      String id = requireId(entry);
      SubArchetype existing = ArchetypeLookup.getSubArchetype(id);
      if(isBuiltInExport(root)){
         if(existing == null || !existing.isBuiltIn()) throw new ImportException(note("not_built_in", id));
         if(existing.hasEdits() && !overwrite) throw new ImportException(note("archetype_exists", id));
      }else if(existing != null){
         if(existing.isBuiltIn()) throw new ImportException(note("built_in_id", id));
         if(!overwrite) throw new ImportException(note("archetype_exists", id));
      }else{
         checkNewId(id);
         if(entry.get("displayItem").result().isEmpty()) throw new ImportException(note("missing_field", "displayItem"));
         String newClassId = entry.get("class").asString("");
         if(newClassId.isEmpty()) throw new ImportException(note("missing_field", "class"));
         if(ArchetypeLookup.getArchetype(newClassId) == null && !newClassId.equals(includedClassId(root))){
            throw new ImportException(note("unknown_class", newClassId, id));
         }
      }
      importIncludedClass(server, root, notes);
      // The bundled class may have failed to import, and an archetype without a class can't be picked or shown
      String classId = entry.get("class").asString("");
      if(existing == null && ArchetypeLookup.getArchetype(classId) == null){
         throw new ImportException(note("unknown_class", classId, id));
      }

      SubArchetype subArchetype;
      if(existing != null){
         existing.resetToDefaults();
         applyArchetype(existing, entry, notes);
         subArchetype = existing;
      }else{
         subArchetype = decodeCustomArchetype(entry, notes);
         createArchetype(subArchetype);
      }
      if(!subArchetype.isEnabled()) revokeFromPlayers(server, subArchetype);
      changed(server, subArchetype);
      return subArchetype;
   }

   // Replaces every edit and custom entry with the export's. Returns how many online players lost their archetype.
   public static int importSetup(MinecraftServer server, JsonObject root, Consumer<Component> notes){
      Dynamic<JsonElement> setup = section(server, root, "setup", notes);
      ArchetypeLookup.resetToDefaults();
      decodeSetup(setup, notes);
      DataAccess.markGlobalDirty();
      ArchetypeLookup.invalidate();
      int reverted = 0;
      for(ServerPlayer player : server.getPlayerList().getPlayers()){
         PlayerArchetypeData data = AncestralArchetypes.profile(player);
         if(data.getSubArchetypeId() == null || data.getSubArchetypeId().isEmpty()) continue;
         SubArchetype subArchetype = data.getSubArchetype();
         if(subArchetype == null || !subArchetype.isEnabled()){
            data.archetypeUnavailable(player);
            reverted++;
         }else{
            data.changeArchetype(player, subArchetype, true);
         }
      }
      return reverted;
   }

   private static Dynamic<JsonElement> section(MinecraftServer server, JsonObject root, String type, Consumer<Component> notes){
      String actual = stringProperty(root, "type");
      if(!type.equals(actual)) throw new ImportException(note("wrong_type", type, actual.isEmpty() ? "?" : actual));
      JsonElement version = root.get("version");
      if(version != null && version.isJsonPrimitive() && version.getAsJsonPrimitive().isNumber() && version.getAsInt() > VERSION){
         notes.accept(note("newer_version", stringProperty(root, "modVersion")));
      }
      JsonElement value = root.get(type);
      if(value == null || !value.isJsonObject()) throw new ImportException(note("missing_field", type));
      return new Dynamic<>(ops(server, JsonOps.INSTANCE), value);
   }

   private static String stringProperty(JsonObject root, String key){
      JsonElement value = root.get(key);
      return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
   }

   private static boolean isBuiltInExport(JsonObject root){
      JsonElement value = root.get("builtIn");
      return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() && value.getAsBoolean();
   }

   private static String includedClassId(JsonObject root){
      JsonElement value = root.get("class");
      return value != null && value.isJsonObject() ? stringProperty(value.getAsJsonObject(), "id") : "";
   }

   // Creates the custom class bundled with an archetype export when this server doesn't have one with that id
   private static void importIncludedClass(MinecraftServer server, JsonObject root, Consumer<Component> notes){
      String classId = includedClassId(root);
      if(classId.isEmpty() || ArchetypeLookup.getArchetype(classId) != null) return;
      try{
         checkNewId(classId);
         Archetype archetype = decodeCustomClass(new Dynamic<>(ops(server, JsonOps.INSTANCE), root.get("class")), notes);
         if(createClass(archetype)) notes.accept(note("class_added", archetype.getName().withColor(archetype.color()), classId));
      }catch(ImportException e){
         notes.accept(note("class_failed", classId, e.text()));
      }
   }

   private static void checkNewId(String id){
      String error = ArchetypeLookup.idError(id);
      if(error != null) throw new ImportException(Component.translatable(error, id));
   }

   private static MutableComponent note(String key, Object... args){
      return Component.translatable("text.ancestralarchetypes.data." + key, args);
   }

   // Encoding

   private static <T> RegistryOps<T> ops(MinecraftServer server, DynamicOps<T> delegate){
      return server.registryAccess().createSerializationContext(delegate);
   }

   private static <T> T encodeSetup(RegistryOps<T> ops){
      Map<T, T> classes = new LinkedHashMap<>();
      List<T> customClasses = new ArrayList<>();
      for(Archetype archetype : ArchetypeLookup.archetypes()){
         if(!archetype.isBuiltIn()){
            customClasses.add(encodeClass(ops, archetype));
         }else if(archetype.isModified()){
            classes.put(ops.createString(archetype.id()), encodeClass(ops, archetype));
         }
      }

      Map<T, T> archetypes = new LinkedHashMap<>();
      List<T> customArchetypes = new ArrayList<>();
      for(SubArchetype subArchetype : ArchetypeLookup.subArchetypes()){
         if(!subArchetype.isBuiltIn()){
            customArchetypes.add(encodeArchetype(ops, subArchetype));
         }else if(subArchetype.isModified()){
            archetypes.put(ops.createString(subArchetype.getId()), encodeArchetype(ops, subArchetype));
         }
      }

      RecordBuilder<T> root = ops.mapBuilder();
      root.add("version", ops.createInt(VERSION));
      root.add("classes", ops.createMap(classes));
      root.add("archetypes", ops.createMap(archetypes));
      root.add("customClasses", ops.createList(customClasses.stream()));
      root.add("customArchetypes", ops.createList(customArchetypes.stream()));
      return root.build(ops.emptyMap()).getOrThrow();
   }

   // Built-in entries only hold their edits, custom entries hold every field
   private static <T> T encodeClass(RegistryOps<T> ops, Archetype archetype){
      boolean full = !archetype.isBuiltIn();
      RecordBuilder<T> entry = ops.mapBuilder();
      entry.add("id", ops.createString(archetype.id()));
      put(entry, ops, "name", full ? archetype.getName() : archetype.getNameOverride(), ComponentSerialization.CODEC);
      put(entry, ops, "description", full ? archetype.getRawDescription() : archetype.getDescriptionOverride(), ComponentSerialization.CODEC);
      put(entry, ops, "displayItem", full ? archetype.displayItem() : archetype.getDisplayItemOverride(), ItemStackTemplate.CODEC);
      Integer color = full ? Integer.valueOf(archetype.color()) : archetype.getColorOverride();
      if(color != null) entry.add("color", ops.createInt(color));
      return entry.build(ops.emptyMap()).getOrThrow();
   }

   private static <T> T encodeArchetype(RegistryOps<T> ops, SubArchetype subArchetype){
      RecordBuilder<T> entry = ops.mapBuilder();
      entry.add("id", ops.createString(subArchetype.getId()));
      if(subArchetype.isBuiltIn()){
         put(entry, ops, "name", subArchetype.getNameOverride(), ComponentSerialization.CODEC);
         put(entry, ops, "description", subArchetype.getDescriptionOverride(), ComponentSerialization.CODEC);
         put(entry, ops, "displayItem", subArchetype.getDisplayItemOverride(), ItemStackTemplate.CODEC);
         if(subArchetype.getColorOverride() != null) entry.add("color", ops.createInt(subArchetype.getColorOverride()));
         if(subArchetype.getArchetypeOverride() != null) entry.add("class", ops.createString(subArchetype.getArchetypeOverride().id()));
         if(subArchetype.isEntityTypeOverridden()) entry.add("entityType", ops.createString(entityTypeId(subArchetype.getEntityType())));

         Set<ArchetypeAbility> added = new HashSet<>(subArchetype.getRawAbilities());
         added.removeAll(subArchetype.getDefaultAbilities());
         Set<ArchetypeAbility> removed = new HashSet<>(subArchetype.getDefaultAbilities());
         removed.removeAll(subArchetype.getRawAbilities());
         if(!added.isEmpty()) entry.add("addedAbilities", abilityList(ops, added));
         if(!removed.isEmpty()) entry.add("removedAbilities", abilityList(ops, removed));
         if(!subArchetype.isEnabled()) entry.add("enabled", ops.createBoolean(false));
         if(!subArchetype.getAdminConfigs().isEmpty()) entry.add("configs", configs(ops, subArchetype));
      }else{
         put(entry, ops, "name", subArchetype.getName(), ComponentSerialization.CODEC);
         put(entry, ops, "description", subArchetype.getRawDescription(), ComponentSerialization.CODEC);
         put(entry, ops, "displayItem", subArchetype.getDisplayItem(), ItemStackTemplate.CODEC);
         entry.add("color", ops.createInt(subArchetype.getColor()));
         entry.add("class", ops.createString(subArchetype.getArchetype() == null ? "" : subArchetype.getArchetype().id()));
         entry.add("entityType", ops.createString(entityTypeId(subArchetype.getEntityType())));
         entry.add("abilities", abilityList(ops, subArchetype.getRawAbilities()));
         entry.add("enabled", ops.createBoolean(subArchetype.isEnabled()));
         entry.add("configs", configs(ops, subArchetype));
      }
      return entry.build(ops.emptyMap()).getOrThrow();
   }

   private static <T, V> void put(RecordBuilder<T> entry, DynamicOps<T> ops, String key, V value, Codec<V> codec){
      if(value == null) return;
      codec.encodeStart(ops, value)
            .ifSuccess(encoded -> entry.add(key, encoded))
            .ifError(error -> LOGGER.warn("Failed to save archetype field '{}': {}", key, error.message()));
   }

   private static <T> T configs(DynamicOps<T> ops, SubArchetype subArchetype){
      Map<T, T> configs = new LinkedHashMap<>();
      subArchetype.getAdminConfigs().forEach((name, value) -> configs.put(ops.createString(name), ArchetypeConfig.encode(ops, value)));
      return ops.createMap(configs);
   }

   private static <T> T abilityList(DynamicOps<T> ops, Collection<ArchetypeAbility> abilities){
      return ops.createList(abilities.stream().map(ArchetypeAbility::id).sorted().map(ops::createString));
   }

   private static String entityTypeId(EntityType<?> type){
      return type == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
   }

   // Decoding

   private static <T> void decodeSetup(Dynamic<T> root, Consumer<Component> notes){
      // Custom classes first, since built-in and custom archetypes may be moved into them
      root.get("customClasses").asStream().forEach(entry -> {
         String id = entry.get("id").asString("");
         try{
            if(!ArchetypeLookup.addCustom(decodeCustomClass(entry, notes))) notes.accept(note("class_clash", id));
         }catch(ImportException e){
            notes.accept(note("class_failed", id, e.text()));
         }
      });

      root.get("classes").asMap(key -> key.asString(""), value -> value).forEach((id, entry) -> {
         Archetype archetype = ArchetypeLookup.getArchetype(id);
         if(archetype == null || !archetype.isBuiltIn()){
            notes.accept(note("unknown_built_in_class", id));
            return;
         }
         applyClass(archetype, entry, notes);
      });

      root.get("customArchetypes").asStream().forEach(entry -> {
         String id = entry.get("id").asString("");
         try{
            if(!ArchetypeLookup.addCustom(decodeCustomArchetype(entry, notes))) notes.accept(note("archetype_clash", id));
         }catch(ImportException e){
            notes.accept(note("archetype_failed", id, e.text()));
         }
      });

      root.get("archetypes").asMap(key -> key.asString(""), value -> value).forEach((id, entry) -> {
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(id);
         if(subArchetype == null || !subArchetype.isBuiltIn()){
            notes.accept(note("unknown_built_in_archetype", id));
            return;
         }
         applyArchetype(subArchetype, entry, notes);
      });
   }

   private static <T> String requireId(Dynamic<T> entry){
      String id = entry.get("id").asString("");
      if(id.isEmpty()) throw new ImportException(note("missing_field", "id"));
      return id;
   }

   private static <T> Archetype decodeCustomClass(Dynamic<T> entry, Consumer<Component> notes){
      String id = requireId(entry);
      return new Archetype(id, false,
            read(entry, "name", ComponentSerialization.CODEC, id, notes).orElse(Component.literal(id)),
            read(entry, "description", ComponentSerialization.CODEC, id, notes).orElse(Component.empty()),
            read(entry, "displayItem", ItemStackTemplate.CODEC, id, notes).orElseThrow(() -> new ImportException(note("missing_field", "displayItem"))),
            intField(entry, "color").orElse(0xFFFFFF));
   }

   // Applies whichever fields the entry has, so it works for both edit entries and full custom entries
   private static <T> void applyClass(Archetype archetype, Dynamic<T> entry, Consumer<Component> notes){
      read(entry, "name", ComponentSerialization.CODEC, archetype.id(), notes).ifPresent(archetype::setName);
      read(entry, "description", ComponentSerialization.CODEC, archetype.id(), notes).ifPresent(archetype::setDescription);
      read(entry, "displayItem", ItemStackTemplate.CODEC, archetype.id(), notes).ifPresent(archetype::setDisplayItem);
      intField(entry, "color").ifPresent(archetype::setColor);
   }

   private static <T> SubArchetype decodeCustomArchetype(Dynamic<T> entry, Consumer<Component> notes){
      String id = requireId(entry);
      SubArchetype subArchetype = new SubArchetype(id, false,
            read(entry, "name", ComponentSerialization.CODEC, id, notes).orElse(Component.literal(id)),
            read(entry, "description", ComponentSerialization.CODEC, id, notes).orElse(Component.empty()),
            entityType(entry.get("entityType").asString(""), id, notes),
            read(entry, "displayItem", ItemStackTemplate.CODEC, id, notes).orElseThrow(() -> new ImportException(note("missing_field", "displayItem"))),
            intField(entry, "color").orElse(0xFFFFFF),
            archetypeClass(entry.get("class").asString(""), id, notes),
            abilities(entry.get("abilities"), id, notes));
      booleanField(entry, "enabled").ifPresent(subArchetype::setEnabled);
      readConfigs(subArchetype, entry, notes);
      return subArchetype;
   }

   private static <T> void applyArchetype(SubArchetype subArchetype, Dynamic<T> entry, Consumer<Component> notes){
      String id = subArchetype.getId();
      read(entry, "name", ComponentSerialization.CODEC, id, notes).ifPresent(subArchetype::setName);
      read(entry, "description", ComponentSerialization.CODEC, id, notes).ifPresent(subArchetype::setDescription);
      read(entry, "displayItem", ItemStackTemplate.CODEC, id, notes).ifPresent(subArchetype::setDisplayItem);
      intField(entry, "color").ifPresent(subArchetype::setColor);
      entry.get("class").asString().result().ifPresent(classId -> {
         Archetype archetype = archetypeClass(classId, id, notes);
         if(archetype != null) subArchetype.setArchetype(archetype);
      });
      // An entity type that doesn't exist here (e.g. from a removed mod) is skipped rather than clearing the type
      entry.get("entityType").asString().result().ifPresent(typeId -> {
         EntityType<?> type = entityType(typeId, id, notes);
         if(type != null || typeId.isEmpty()) subArchetype.setEntityType(type);
      });
      if(entry.get("abilities").result().isPresent()){
         subArchetype.setAbilities(new HashSet<>(abilities(entry.get("abilities"), id, notes)));
      }
      subArchetype.getRawAbilities().addAll(abilities(entry.get("addedAbilities"), id, notes));
      subArchetype.getRawAbilities().removeAll(abilities(entry.get("removedAbilities"), id, notes));
      booleanField(entry, "enabled").ifPresent(subArchetype::setEnabled);
      readConfigs(subArchetype, entry, notes);
   }

   private static <T, V> Optional<V> read(Dynamic<T> entry, String key, Codec<V> codec, String owner, Consumer<Component> notes){
      Optional<Dynamic<T>> value = entry.get(key).result();
      if(value.isEmpty()) return Optional.empty();
      return codec.parse(value.get())
            .ifError(error -> notes.accept(note("field_failed", key, owner, error.message())))
            .result();
   }

   private static <T> Optional<Integer> intField(Dynamic<T> entry, String key){
      return entry.get(key).asNumber().result().map(Number::intValue);
   }

   private static <T> Optional<Boolean> booleanField(Dynamic<T> entry, String key){
      return entry.get(key).result().flatMap(value -> value.getOps().getBooleanValue(value.getValue()).result());
   }

   private static <T> void readConfigs(SubArchetype subArchetype, Dynamic<T> entry, Consumer<Component> notes){
      entry.get("configs").asMap(key -> key.asString(""), value -> value).forEach((name, value) -> {
         IConfigSetting<?> setting = ArchetypeConfig.getOverridable(name);
         if(setting == null){
            notes.accept(note("unknown_config", name, subArchetype.getId()));
            return;
         }
         try{
            Object parsed = ArchetypeConfig.decode(value, setting).orElseThrow(() -> new IllegalArgumentException("wrong value type"));
            subArchetype.setConfig(setting.getName(), ArchetypeConfig.checkValue(setting, parsed));
         }catch(IllegalArgumentException e){
            notes.accept(note("config_failed", name, subArchetype.getId(), String.valueOf(e.getMessage())));
         }
      });
   }

   private static <T> List<ArchetypeAbility> abilities(OptionalDynamic<T> list, String owner, Consumer<Component> notes){
      List<ArchetypeAbility> abilities = new ArrayList<>();
      list.asStream().forEach(element -> element.asString().result().ifPresent(abilityId -> {
         ArchetypeAbility ability = ArchetypeRegistry.ABILITIES.getValue(archetypesId(abilityId));
         if(ability != null){
            abilities.add(ability);
         }else{
            notes.accept(note("unknown_ability", abilityId, owner));
         }
      }));
      return abilities;
   }

   private static Archetype archetypeClass(String classId, String owner, Consumer<Component> notes){
      if(classId.isEmpty()) return null;
      Archetype archetype = ArchetypeLookup.getArchetype(classId);
      if(archetype == null) notes.accept(note("unknown_class", classId, owner));
      return archetype;
   }

   private static EntityType<?> entityType(String typeId, String owner, Consumer<Component> notes){
      if(typeId.isEmpty()) return null;
      Identifier identifier = Identifier.tryParse(typeId);
      Optional<EntityType<?>> type = identifier == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(identifier);
      if(type.isEmpty()) notes.accept(note("unknown_entity_type", typeId, owner));
      return type.orElse(null);
   }
}
