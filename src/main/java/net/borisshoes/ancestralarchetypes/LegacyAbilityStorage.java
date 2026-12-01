package net.borisshoes.ancestralarchetypes;

import net.borisshoes.borislib.datastorage.DataAccess;
import net.borisshoes.borislib.datastorage.DataKey;
import net.borisshoes.borislib.datastorage.DataRegistry;
import net.borisshoes.borislib.datastorage.StorableData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.storage.ValueInput;

import java.util.HashSet;
import java.util.Set;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.LOGGER;
import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.archetypesId;

/**
 * Reads the pre-2.0 {@code archetype_abilities} global data so it can be moved into {@link ArchetypeServerData}.
 * <p>
 * The old format saved every archetype's full ability set. Migration applies those sets to the lookup as-is, so
 * existing worlds keep exactly the abilities they had; from then on only differences from the defaults are saved.
 * Once migrated, this key is saved empty.
 */
public class LegacyAbilityStorage implements StorableData {

   public static final DataKey<LegacyAbilityStorage> KEY = DataRegistry.register(DataKey.ofGlobal(archetypesId("archetype_abilities"), LegacyAbilityStorage::new));

   private CompoundTag storedAbilities = new CompoundTag();

   private LegacyAbilityStorage(){}

   @Override
   public void read(ValueInput view){
      this.storedAbilities = view.read("storedAbilities", CompoundTag.CODEC).orElse(new CompoundTag());
   }

   @Override
   public void writeNbt(CompoundTag tag){
      tag.put("storedAbilities", storedAbilities.copy());
   }

   /**
    * Applies any legacy ability sets to the lookup and clears them.
    */
   static void migrate(){
      LegacyAbilityStorage legacy = DataAccess.getGlobal(KEY);
      if(legacy.storedAbilities.isEmpty()) return;

      int changed = 0;
      for(String subArchetypeId : legacy.storedAbilities.keySet()){
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(subArchetypeId);
         if(subArchetype == null){
            LOGGER.warn("Unknown archetype '{}' in legacy ability storage, skipping", subArchetypeId);
            continue;
         }
         Set<ArchetypeAbility> abilities = new HashSet<>();
         ListTag abilityList = legacy.storedAbilities.getListOrEmpty(subArchetypeId);
         for(Tag tag : abilityList){
            if(!(tag instanceof StringTag(String abilityId))) continue;
            ArchetypeAbility ability = ArchetypeRegistry.ABILITIES.getValue(archetypesId(abilityId));
            if(ability != null){
               abilities.add(ability);
            }else{
               LOGGER.warn("Unknown ability '{}' for archetype '{}' in legacy ability storage, skipping", abilityId, subArchetypeId);
            }
         }
         if(abilities.isEmpty() || abilities.equals(subArchetype.getDefaultAbilities())) continue;
         subArchetype.setAbilities(abilities);
         changed++;
         LOGGER.info("Migrated ability edits for archetype '{}'", subArchetypeId);
      }

      legacy.storedAbilities = new CompoundTag();
      DataAccess.markGlobalDirty();
      LOGGER.info("Migrated legacy archetype ability storage ({} archetypes differ from their defaults)", changed);
   }
}
