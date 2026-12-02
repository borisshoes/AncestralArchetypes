package net.borisshoes.ancestralarchetypes;

import net.borisshoes.borislib.config.ConfigValue;

import java.util.*;
import java.util.regex.Pattern;

public final class ArchetypeLookup {

   private static final Map<String, Archetype> ARCHETYPES = new LinkedHashMap<>();
   private static final Map<String, SubArchetype> SUBARCHETYPES = new LinkedHashMap<>();
   private static volatile int generation = 0;
   private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_]{1,32}");
   private static final Set<String> RESERVED_IDS = Set.of("all", "none", "reset", "resetall", "hand");

   private ArchetypeLookup(){}
   
   static Archetype registerBuiltIn(Archetype archetype){
      if(ARCHETYPES.putIfAbsent(archetype.id(), archetype) != null){
         throw new IllegalStateException("Duplicate archetype class id: " + archetype.id());
      }
      return archetype;
   }

   static SubArchetype registerBuiltIn(SubArchetype subArchetype){
      if(SUBARCHETYPES.putIfAbsent(subArchetype.getId(), subArchetype) != null){
         throw new IllegalStateException("Duplicate archetype id: " + subArchetype.getId());
      }
      return subArchetype;
   }
   
   public static boolean addCustom(Archetype archetype){
      if(archetype.isBuiltIn() || ARCHETYPES.containsKey(archetype.id())) return false;
      ARCHETYPES.put(archetype.id(), archetype);
      invalidate();
      return true;
   }
   
   public static boolean addCustom(SubArchetype subArchetype){
      if(subArchetype.isBuiltIn() || SUBARCHETYPES.containsKey(subArchetype.getId())) return false;
      SUBARCHETYPES.put(subArchetype.getId(), subArchetype);
      invalidate();
      return true;
   }
   
   public static boolean removeCustom(Archetype archetype){
      if(archetype.isBuiltIn() || ARCHETYPES.get(archetype.id()) != archetype) return false;
      ARCHETYPES.remove(archetype.id());
      invalidate();
      return true;
   }
   
   public static boolean removeCustom(SubArchetype subArchetype){
      if(subArchetype.isBuiltIn() || SUBARCHETYPES.get(subArchetype.getId()) != subArchetype) return false;
      SUBARCHETYPES.remove(subArchetype.getId());
      invalidate();
      return true;
   }
   
   public static String idError(String id){
      if(!ID_PATTERN.matcher(id).matches()) return "command.ancestralarchetypes.id_invalid";
      if(RESERVED_IDS.contains(id)) return "command.ancestralarchetypes.id_reserved";
      for(Object value : AncestralArchetypes.CONFIG.values){
         if(((ConfigValue<?>) value).getName().equalsIgnoreCase(id)) return "command.ancestralarchetypes.id_reserved";
      }
      return null;
   }
   
   public static void resetToDefaults(){
      ARCHETYPES.values().removeIf(archetype -> !archetype.isBuiltIn());
      SUBARCHETYPES.values().removeIf(subArchetype -> !subArchetype.isBuiltIn());
      ARCHETYPES.values().forEach(Archetype::resetToDefaults);
      SUBARCHETYPES.values().forEach(SubArchetype::resetToDefaults);
      invalidate();
   }

   // Signals that an entry was added, removed or edited.
   public static void invalidate(){
      generation++;
   }

   public static int generation(){
      return generation;
   }
   
   public static Archetype getArchetype(String id){
      return id == null ? null : ARCHETYPES.get(id);
   }

   public static SubArchetype getSubArchetype(String id){
      return id == null ? null : SUBARCHETYPES.get(id);
   }

   public static Collection<Archetype> archetypes(){
      return Collections.unmodifiableCollection(ARCHETYPES.values());
   }

   public static Collection<SubArchetype> subArchetypes(){
      return Collections.unmodifiableCollection(SUBARCHETYPES.values());
   }

   public static Set<String> archetypeIds(){
      return Collections.unmodifiableSet(ARCHETYPES.keySet());
   }

   public static Set<String> subArchetypeIds(){
      return Collections.unmodifiableSet(SUBARCHETYPES.keySet());
   }

   public static List<SubArchetype> subArchetypesOf(Archetype archetype){
      return SUBARCHETYPES.values().stream().filter(sub -> Objects.equals(sub.getArchetype(), archetype)).toList();
   }
   
   public static List<SubArchetype> enabledSubArchetypesOf(Archetype archetype){
      return SUBARCHETYPES.values().stream().filter(sub -> sub.isEnabled() && Objects.equals(sub.getArchetype(), archetype)).toList();
   }
   
   public static List<Archetype> selectableArchetypes(){
      return ARCHETYPES.values().stream().filter(archetype -> !enabledSubArchetypesOf(archetype).isEmpty()).toList();
   }
}
