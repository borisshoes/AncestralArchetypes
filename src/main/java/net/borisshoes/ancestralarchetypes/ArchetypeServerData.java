package net.borisshoes.ancestralarchetypes;

import com.mojang.serialization.Codec;
import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.config.IConfigSetting;
import net.borisshoes.borislib.datastorage.DataAccess;
import net.borisshoes.borislib.datastorage.DataKey;
import net.borisshoes.borislib.datastorage.DataRegistry;
import net.borisshoes.borislib.datastorage.StorableData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.storage.ValueInput;

import java.util.*;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.LOGGER;
import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.archetypesId;

/**
 * World-saved state for archetype classes and archetypes: edits to built-in entries and the full definitions of
 * custom ones. The live state is held by the models in {@link ArchetypeLookup}; this class only moves it between
 * the lookup and the save file.
 * <p>
 * Built-in entries are saved as differences from their code defaults (abilities as added/removed sets), so changes
 * to the defaults in a mod update still reach worlds that only edited other fields.
 * <p>
 * Layout, under {@code data}:
 * <pre>
 * version: 1
 * classes:          { &lt;id&gt;: { name?, description?, displayItem?, color? } }       edits to built-in classes
 * archetypes:       { &lt;id&gt;: { name?, description?, displayItem?, color?, class?,
 *                            entityType?, addedAbilities?, removedAbilities?, enabled?, configs? } }  edits to built-in archetypes
 * customClasses:    [ { id, name, description, displayItem, color } ]
 * customArchetypes: [ { id, name, description, displayItem, color, class, entityType, abilities, enabled, configs } ]
 * </pre>
 * An {@code entityType} of {@code ""} means no entity type. {@code configs} maps config names to admin overrides.
 */
public class ArchetypeServerData implements StorableData {

   public static final DataKey<ArchetypeServerData> KEY = DataRegistry.register(DataKey.ofGlobal(archetypesId("archetype_server_data"), ArchetypeServerData::new));

   private static final int VERSION = 1;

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
      tag.put("data", encode(ops(BorisLib.SERVER)));
   }
   
   public static void load(MinecraftServer server){
      ArchetypeServerData data = DataAccess.getGlobal(KEY);
      ArchetypeLookup.resetToDefaults();
      boolean fresh = data.pending == null || !data.pending.contains("version");
      if(!fresh){
         data.decode(ops(server), data.pending);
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
   
   public static void resetToDefaults(MinecraftServer server, Archetype archetype){
      archetype.resetToDefaults();
      changed(server, archetype);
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
   
   public static void changed(MinecraftServer server, Archetype archetype){
      DataAccess.markGlobalDirty();
      ArchetypeLookup.invalidate();
      for(SubArchetype subArchetype : ArchetypeLookup.subArchetypesOf(archetype)){
         pushUpdateToPlayers(server, subArchetype);
      }
   }

   public static void pushUpdateToPlayers(MinecraftServer server, SubArchetype subArchetype){
      for(ServerPlayer player : server.getPlayerList().getPlayers()){
         PlayerArchetypeData data = AncestralArchetypes.profile(player);
         if(!subArchetype.equals(data.getSubArchetype())) continue;
         data.changeArchetype(player, data.getSubArchetype(), true);
      }
   }
   
   private static RegistryOps<Tag> ops(MinecraftServer server){
      return server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
   }

   private CompoundTag encode(RegistryOps<Tag> ops){
      CompoundTag root = new CompoundTag();
      root.putInt("version", VERSION);

      CompoundTag classes = new CompoundTag();
      ListTag customClasses = new ListTag();
      for(Archetype archetype : ArchetypeLookup.archetypes()){
         if(archetype.isBuiltIn()){
            if(!archetype.isModified()) continue;
            CompoundTag entry = new CompoundTag();
            putIfSet(entry, "name", archetype.getNameOverride(), ComponentSerialization.CODEC, ops);
            putIfSet(entry, "description", archetype.getDescriptionOverride(), ComponentSerialization.CODEC, ops);
            putIfSet(entry, "displayItem", archetype.getDisplayItemOverride(), ItemStackTemplate.CODEC, ops);
            if(archetype.getColorOverride() != null) entry.putInt("color", archetype.getColorOverride());
            classes.put(archetype.id(), entry);
         }else{
            CompoundTag entry = new CompoundTag();
            entry.putString("id", archetype.id());
            putIfSet(entry, "name", archetype.getName(), ComponentSerialization.CODEC, ops);
            putIfSet(entry, "description", archetype.getRawDescription(), ComponentSerialization.CODEC, ops);
            putIfSet(entry, "displayItem", archetype.displayItem(), ItemStackTemplate.CODEC, ops);
            entry.putInt("color", archetype.color());
            customClasses.add(entry);
         }
      }

      CompoundTag archetypes = new CompoundTag();
      ListTag customArchetypes = new ListTag();
      for(SubArchetype subArchetype : ArchetypeLookup.subArchetypes()){
         if(subArchetype.isBuiltIn()){
            if(!subArchetype.isModified()) continue;
            CompoundTag entry = new CompoundTag();
            putIfSet(entry, "name", subArchetype.getNameOverride(), ComponentSerialization.CODEC, ops);
            putIfSet(entry, "description", subArchetype.getDescriptionOverride(), ComponentSerialization.CODEC, ops);
            putIfSet(entry, "displayItem", subArchetype.getDisplayItemOverride(), ItemStackTemplate.CODEC, ops);
            if(subArchetype.getColorOverride() != null) entry.putInt("color", subArchetype.getColorOverride());
            if(subArchetype.getArchetypeOverride() != null) entry.putString("class", subArchetype.getArchetypeOverride().id());
            if(subArchetype.isEntityTypeOverridden()) entry.putString("entityType", entityTypeId(subArchetype.getEntityType()));

            Set<ArchetypeAbility> added = new HashSet<>(subArchetype.getRawAbilities());
            added.removeAll(subArchetype.getDefaultAbilities());
            Set<ArchetypeAbility> removed = new HashSet<>(subArchetype.getDefaultAbilities());
            removed.removeAll(subArchetype.getRawAbilities());
            if(!added.isEmpty()) entry.put("addedAbilities", abilityList(added));
            if(!removed.isEmpty()) entry.put("removedAbilities", abilityList(removed));
            if(!subArchetype.isEnabled()) entry.putBoolean("enabled", false);
            if(!subArchetype.getAdminConfigs().isEmpty()) entry.put("configs", configs(subArchetype));
            archetypes.put(subArchetype.getId(), entry);
         }else{
            CompoundTag entry = new CompoundTag();
            entry.putString("id", subArchetype.getId());
            putIfSet(entry, "name", subArchetype.getName(), ComponentSerialization.CODEC, ops);
            putIfSet(entry, "description", subArchetype.getRawDescription(), ComponentSerialization.CODEC, ops);
            putIfSet(entry, "displayItem", subArchetype.getDisplayItem(), ItemStackTemplate.CODEC, ops);
            entry.putInt("color", subArchetype.getColor());
            entry.putString("class", subArchetype.getArchetype() == null ? "" : subArchetype.getArchetype().id());
            entry.putString("entityType", entityTypeId(subArchetype.getEntityType()));
            entry.put("abilities", abilityList(subArchetype.getRawAbilities()));
            entry.putBoolean("enabled", subArchetype.isEnabled());
            entry.put("configs", configs(subArchetype));
            customArchetypes.add(entry);
         }
      }

      root.put("classes", classes);
      root.put("archetypes", archetypes);
      root.put("customClasses", customClasses);
      root.put("customArchetypes", customArchetypes);
      return root;
   }

   private void decode(RegistryOps<Tag> ops, CompoundTag root){
      // Custom classes first, since built-in and custom archetypes may be moved into them
      for(Tag tag : root.getListOrEmpty("customClasses")){
         if(!(tag instanceof CompoundTag entry)) continue;
         String id = entry.getStringOr("id", "");
         try{
            if(id.isEmpty()) throw new IllegalArgumentException("missing id");
            Archetype archetype = new Archetype(id, false,
                  read(entry, "name", ComponentSerialization.CODEC, ops).orElse(Component.literal(id)),
                  read(entry, "description", ComponentSerialization.CODEC, ops).orElse(Component.empty()),
                  read(entry, "displayItem", ItemStackTemplate.CODEC, ops).orElseThrow(() -> new IllegalArgumentException("missing display item")),
                  entry.getIntOr("color", 0xFFFFFF));
            if(!ArchetypeLookup.addCustom(archetype)){
               LOGGER.warn("Custom archetype class '{}' clashes with an existing id, skipping", id);
            }
         }catch(Exception e){
            LOGGER.warn("Failed to load custom archetype class '{}': {}", id, e.getMessage());
         }
      }

      CompoundTag classes = root.getCompoundOrEmpty("classes");
      for(String id : classes.keySet()){
         Archetype archetype = ArchetypeLookup.getArchetype(id);
         if(archetype == null || !archetype.isBuiltIn()){
            LOGGER.warn("Unknown built-in archetype class '{}' in saved data, skipping", id);
            continue;
         }
         CompoundTag entry = classes.getCompoundOrEmpty(id);
         read(entry, "name", ComponentSerialization.CODEC, ops).ifPresent(archetype::setName);
         read(entry, "description", ComponentSerialization.CODEC, ops).ifPresent(archetype::setDescription);
         read(entry, "displayItem", ItemStackTemplate.CODEC, ops).ifPresent(archetype::setDisplayItem);
         entry.getInt("color").ifPresent(archetype::setColor);
      }

      for(Tag tag : root.getListOrEmpty("customArchetypes")){
         if(!(tag instanceof CompoundTag entry)) continue;
         String id = entry.getStringOr("id", "");
         try{
            if(id.isEmpty()) throw new IllegalArgumentException("missing id");
            SubArchetype subArchetype = new SubArchetype(id, false,
                  read(entry, "name", ComponentSerialization.CODEC, ops).orElse(Component.literal(id)),
                  read(entry, "description", ComponentSerialization.CODEC, ops).orElse(Component.empty()),
                  entityType(entry.getStringOr("entityType", ""), id),
                  read(entry, "displayItem", ItemStackTemplate.CODEC, ops).orElseThrow(() -> new IllegalArgumentException("missing display item")),
                  entry.getIntOr("color", 0xFFFFFF),
                  archetypeClass(entry.getStringOr("class", ""), id),
                  abilities(entry.getListOrEmpty("abilities"), id));
            subArchetype.setEnabled(entry.getBooleanOr("enabled", true));
            readConfigs(subArchetype, entry.getCompoundOrEmpty("configs"));
            if(!ArchetypeLookup.addCustom(subArchetype)){
               LOGGER.warn("Custom archetype '{}' clashes with an existing id, skipping", id);
            }
         }catch(Exception e){
            LOGGER.warn("Failed to load custom archetype '{}': {}", id, e.getMessage());
         }
      }

      CompoundTag archetypes = root.getCompoundOrEmpty("archetypes");
      for(String id : archetypes.keySet()){
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(id);
         if(subArchetype == null || !subArchetype.isBuiltIn()){
            LOGGER.warn("Unknown built-in archetype '{}' in saved data, skipping", id);
            continue;
         }
         CompoundTag entry = archetypes.getCompoundOrEmpty(id);
         read(entry, "name", ComponentSerialization.CODEC, ops).ifPresent(subArchetype::setName);
         read(entry, "description", ComponentSerialization.CODEC, ops).ifPresent(subArchetype::setDescription);
         read(entry, "displayItem", ItemStackTemplate.CODEC, ops).ifPresent(subArchetype::setDisplayItem);
         entry.getInt("color").ifPresent(subArchetype::setColor);
         entry.getString("class").ifPresent(classId -> {
            Archetype archetype = archetypeClass(classId, id);
            if(archetype != null) subArchetype.setArchetype(archetype);
         });
         entry.getString("entityType").ifPresent(typeId -> subArchetype.setEntityType(entityType(typeId, id)));
         subArchetype.getRawAbilities().addAll(abilities(entry.getListOrEmpty("addedAbilities"), id));
         subArchetype.getRawAbilities().removeAll(abilities(entry.getListOrEmpty("removedAbilities"), id));
         entry.getBoolean("enabled").ifPresent(subArchetype::setEnabled);
         readConfigs(subArchetype, entry.getCompoundOrEmpty("configs"));
      }
   }

   private static <T> void putIfSet(CompoundTag tag, String key, T value, Codec<T> codec, RegistryOps<Tag> ops){
      if(value == null) return;
      codec.encodeStart(ops, value)
            .ifSuccess(encoded -> tag.put(key, encoded))
            .ifError(error -> LOGGER.warn("Failed to save archetype field '{}': {}", key, error.message()));
   }

   private static <T> Optional<T> read(CompoundTag tag, String key, Codec<T> codec, RegistryOps<Tag> ops){
      Tag value = tag.get(key);
      if(value == null) return Optional.empty();
      return codec.parse(ops, value)
            .ifError(error -> LOGGER.warn("Failed to load archetype field '{}': {}", key, error.message()))
            .result();
   }

   private static CompoundTag configs(SubArchetype subArchetype){
      CompoundTag tag = new CompoundTag();
      subArchetype.getAdminConfigs().forEach((name, value) -> ArchetypeConfig.put(tag, name, value));
      return tag;
   }

   private static void readConfigs(SubArchetype subArchetype, CompoundTag tag){
      for(String name : tag.keySet()){
         IConfigSetting<?> setting = ArchetypeConfig.getOverridable(name);
         if(setting == null){
            LOGGER.warn("Unknown ability config '{}' for archetype '{}', skipping", name, subArchetype.getId());
            continue;
         }
         try{
            Object value = ArchetypeConfig.read(tag, setting).orElseThrow(() -> new IllegalArgumentException("wrong value type"));
            subArchetype.setConfig(setting.getName(), ArchetypeConfig.checkValue(setting, value));
         }catch(Exception e){
            LOGGER.warn("Failed to load config '{}' for archetype '{}': {}", name, subArchetype.getId(), e.getMessage());
         }
      }
   }

   private static ListTag abilityList(Collection<ArchetypeAbility> abilities){
      ListTag list = new ListTag();
      abilities.stream().map(ArchetypeAbility::id).sorted().forEach(id -> list.add(StringTag.valueOf(id)));
      return list;
   }

   private static List<ArchetypeAbility> abilities(ListTag list, String owner){
      List<ArchetypeAbility> abilities = new ArrayList<>();
      for(Tag tag : list){
         if(!(tag instanceof StringTag(String abilityId))) continue;
         ArchetypeAbility ability = ArchetypeRegistry.ABILITIES.getValue(archetypesId(abilityId));
         if(ability != null){
            abilities.add(ability);
         }else{
            LOGGER.warn("Unknown ability '{}' for archetype '{}', skipping", abilityId, owner);
         }
      }
      return abilities;
   }

   private static Archetype archetypeClass(String classId, String owner){
      if(classId.isEmpty()) return null;
      Archetype archetype = ArchetypeLookup.getArchetype(classId);
      if(archetype == null) LOGGER.warn("Unknown archetype class '{}' for archetype '{}'", classId, owner);
      return archetype;
   }

   private static String entityTypeId(EntityType<?> type){
      return type == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
   }

   private static EntityType<?> entityType(String typeId, String owner){
      if(typeId.isEmpty()) return null;
      Identifier identifier = Identifier.tryParse(typeId);
      Optional<EntityType<?>> type = identifier == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(identifier);
      if(type.isEmpty()) LOGGER.warn("Unknown entity type '{}' for archetype '{}'", typeId, owner);
      return type.orElse(null);
   }
}
