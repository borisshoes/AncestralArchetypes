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
 * The old format saved every archetype's full ability set. Migration applies those sets to the lookup, so existing
 * worlds keep their admin edits, plus any abilities added to the defaults since; from then on only differences from
 * the defaults are saved.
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

   // Abilities first added to built-in archetypes in 2.0. Legacy storage saved every archetype's full set, so one of
   // these missing from it is missing because it didn't exist yet, not because an admin removed it.
   private static final Set<String> ADDED_IN_2_0 = Set.of("fish_lover", "oxidizes", "search_and_deposit", "storm_charged", "third_rail", "windrider");

   /**
    * Applies any legacy ability sets to the lookup and clears them.
    */
   static void migrate(){
      LegacyAbilityStorage legacy = DataAccess.getGlobal(KEY);
      if(legacy.storedAbilities.isEmpty()) return;

      int changed = apply(legacy.storedAbilities);

      legacy.storedAbilities = new CompoundTag();
      DataAccess.markGlobalDirty();
      LOGGER.info("Migrated legacy archetype ability storage ({} archetypes differ from their defaults)", changed);
   }

   // Returns how many archetypes ended up with abilities that differ from their defaults
   static int apply(CompoundTag storedAbilities){
      int changed = 0;
      for(String subArchetypeId : storedAbilities.keySet()){
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(subArchetypeId);
         if(subArchetype == null){
            LOGGER.warn("Unknown archetype '{}' in legacy ability storage, skipping", subArchetypeId);
            continue;
         }
         Set<ArchetypeAbility> abilities = new HashSet<>();
         ListTag abilityList = storedAbilities.getListOrEmpty(subArchetypeId);
         for(Tag tag : abilityList){
            if(!(tag instanceof StringTag(String abilityId))) continue;
            ArchetypeAbility ability = ArchetypeRegistry.ABILITIES.getValue(archetypesId(abilityId));
            if(ability != null){
               abilities.add(ability);
            }else{
               LOGGER.warn("Unknown ability '{}' for archetype '{}' in legacy ability storage, skipping", abilityId, subArchetypeId);
            }
         }
         if(abilities.isEmpty()) continue;
         for(ArchetypeAbility ability : subArchetype.getDefaultAbilities()){
            if(ADDED_IN_2_0.contains(ability.id())) abilities.add(ability);
         }
         if(abilities.equals(subArchetype.getDefaultAbilities())) continue;
         subArchetype.setAbilities(abilities);
         changed++;
         LOGGER.info("Migrated ability edits for archetype '{}'", subArchetypeId);
      }
      return changed;
   }
}
