package net.borisshoes.ancestralarchetypes;

import net.borisshoes.ancestralarchetypes.misc.ArchetypeUtils;
import net.borisshoes.borislib.config.IConfigSetting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStackTemplate;

import java.util.*;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.MOD_ID;

public class SubArchetype {
   private final String id;
   private final boolean builtIn;

   private final Component defaultName;
   private final Component defaultDescription;
   private final ItemStackTemplate defaultDisplayItem;
   private final int defaultColor;
   private final Archetype defaultParent;
   private final EntityType<?> defaultEntityType;
   private final Set<ArchetypeAbility> defaultAbilities = new HashSet<>();
   private final Map<String, Object> defaultConfigs = new TreeMap<>();

   private Component name;
   private Component description;
   private ItemStackTemplate displayItem;
   private Integer color;
   private Archetype parent;
   private boolean entityTypeOverridden;
   private EntityType<?> entityType;
   private final Set<ArchetypeAbility> abilities = new HashSet<>();
   private boolean enabled = true;
   private final Map<String, Object> configs = new TreeMap<>();
   
   public SubArchetype(String id, EntityType<?> entityType, ItemStackTemplate displayItem, int color, Archetype parent, ArchetypeAbility... abilities){
      this(id, true,
            Component.translatable(MOD_ID + ".subarchetype.name." + id),
            Component.translatable(MOD_ID + ".subarchetype.description." + id),
            entityType, displayItem, color, parent, List.of(abilities));
   }
   
   public SubArchetype(String id, boolean builtIn, Component name, Component description, EntityType<?> entityType,
                       ItemStackTemplate displayItem, int color, Archetype parent, Collection<ArchetypeAbility> abilities){
      this.id = id;
      this.builtIn = builtIn;
      this.defaultName = name;
      this.defaultDescription = description;
      this.defaultEntityType = entityType;
      this.defaultDisplayItem = displayItem;
      this.defaultColor = color;
      this.defaultParent = parent;
      this.defaultAbilities.addAll(abilities);
      this.abilities.addAll(abilities);
   }

   public String getId(){
      return id;
   }

   public boolean isEnabled(){
      return enabled;
   }
   
   public void setEnabled(boolean enabled){
      this.enabled = enabled;
   }
   
   // Players can only pick an archetype that is enabled and has a class, a custom class that failed to load leaves none
   public boolean isSelectable(){
      return enabled && getArchetype() != null;
   }
   
   public boolean isBuiltIn(){
      return builtIn;
   }

   public MutableComponent getName(){
      return (name != null ? name : defaultName).copy();
   }

   public MutableComponent getDescription(){
      Component desc = getRawDescription();
      if(desc.getContents() instanceof TranslatableContents contents){
         return Component.translatable(contents.getKey(), getParentName()).withStyle(desc.getStyle());
      }
      return desc.copy();
   }

   public List<MutableComponent> getDescriptionLines(ServerPlayer player){
      return ArchetypeUtils.componentLines(player, getRawDescription(), getParentName());
   }
   
   public Component getRawDescription(){
      return description != null ? description : defaultDescription;
   }

   private Component getParentName(){
      Archetype archetype = getArchetype();
      return archetype == null ? Component.translatable("text.ancestralarchetypes.archetype") : archetype.getName();
   }

   public ItemStackTemplate getDisplayItem(){
      return displayItem != null ? displayItem : defaultDisplayItem;
   }

   public int getColor(){
      return color != null ? color : defaultColor;
   }

   public Archetype getArchetype(){
      return parent != null ? parent : defaultParent;
   }

   public EntityType<?> getEntityType(){
      return entityTypeOverridden ? entityType : defaultEntityType;
   }
   
   public Component getNameOverride(){ return name; }
   public Component getDescriptionOverride(){ return description; }
   public ItemStackTemplate getDisplayItemOverride(){ return displayItem; }
   public Integer getColorOverride(){ return color; }
   public Archetype getArchetypeOverride(){ return parent; }
   public boolean isEntityTypeOverridden(){ return entityTypeOverridden; }

   public void setName(Component name){ this.name = name; }
   public void setDescription(Component description){ this.description = description; }
   public void setDisplayItem(ItemStackTemplate displayItem){ this.displayItem = displayItem; }
   public void setColor(Integer color){ this.color = color; }
   public void setArchetype(Archetype parent){ this.parent = parent; }
   
   public void setEntityType(EntityType<?> entityType){
      this.entityTypeOverridden = true;
      this.entityType = entityType;
   }

   public void resetEntityType(){
      this.entityTypeOverridden = false;
      this.entityType = null;
   }
   
   public Set<ArchetypeAbility> getRawAbilities(){
      return abilities;
   }

   public Set<ArchetypeAbility> getDefaultAbilities(){
      return defaultAbilities;
   }

   public void setAbilities(Set<ArchetypeAbility> archetypeAbilities){
      this.abilities.clear();
      this.abilities.addAll(archetypeAbilities);
   }

   public void resetAbilities(){
      this.abilities.clear();
      this.abilities.addAll(this.defaultAbilities);
   }

   public boolean addAbility(ArchetypeAbility ability){
      return this.abilities.add(ability);
   }

   public boolean removeAbility(ArchetypeAbility ability){
      return this.abilities.remove(ability);
   }
   
   public SubArchetype withConfigDefault(IConfigSetting<?> setting, Object value){
      ArchetypeConfig.checkValue(setting, value);
      this.defaultConfigs.put(setting.getName(), value);
      return this;
   }
   
   public Object getConfigOverride(String configName){
      Object value = configs.get(configName);
      return value != null ? value : defaultConfigs.get(configName);
   }
   
   public Map<String, Object> getAdminConfigs(){
      return Collections.unmodifiableMap(configs);
   }
   
   public Map<String, Object> getDefaultConfigs(){
      return Collections.unmodifiableMap(defaultConfigs);
   }
   
   public void setConfig(String configName, Object value){
      if(value == null){
         configs.remove(configName);
      }else{
         configs.put(configName, value);
      }
   }
   
   public boolean resetConfigs(){
      boolean had = !configs.isEmpty();
      configs.clear();
      return had;
   }
   
   public Set<ArchetypeAbility> getActualAbilities(){
      HashSet<ArchetypeAbility> actualAbilities = new HashSet<>();
      for(ArchetypeAbility ability : abilities){
         if(actualAbilities.stream().anyMatch(current -> current.overrides(ability))){
            continue;
         }
         actualAbilities.removeIf(ability::overrides);
         actualAbilities.add(ability);
      }
      return actualAbilities;
   }

   public boolean isModified(){
      return hasEdits() || !enabled;
   }
   
   public boolean hasEdits(){
      return name != null || description != null || displayItem != null || color != null || parent != null || entityTypeOverridden || !abilities.equals(defaultAbilities) || !configs.isEmpty();
   }

   public void resetToDefaults(){
      this.name = null;
      this.description = null;
      this.displayItem = null;
      this.color = null;
      this.parent = null;
      resetEntityType();
      resetAbilities();
      this.enabled = true;
      this.configs.clear();
   }

   @Override
   public boolean equals(Object o){
      if(this == o) return true;
      if(o == null || getClass() != o.getClass()) return false;
      SubArchetype that = (SubArchetype) o;
      return id.equals(that.id);
   }

   @Override
   public int hashCode(){
      return id.hashCode();
   }
}
