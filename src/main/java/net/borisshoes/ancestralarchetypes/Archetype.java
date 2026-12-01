package net.borisshoes.ancestralarchetypes;

import net.borisshoes.ancestralarchetypes.misc.ArchetypeUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStackTemplate;

import java.util.List;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.MOD_ID;

public class Archetype {

   private final String id;
   private final boolean builtIn;

   private final Component defaultName;
   private final Component defaultDescription;
   private final ItemStackTemplate defaultDisplayItem;
   private final int defaultColor;

   private Component name;
   private Component description;
   private ItemStackTemplate displayItem;
   private Integer color;
   
   public Archetype(String id, ItemStackTemplate displayItem, int color){
      this(id, true,
            Component.translatable(MOD_ID + ".archetype.name." + id),
            Component.translatable(MOD_ID + ".archetype.description." + id),
            displayItem, color);
   }
   
   public Archetype(String id, boolean builtIn, Component name, Component description, ItemStackTemplate displayItem, int color){
      this.id = id;
      this.builtIn = builtIn;
      this.defaultName = name;
      this.defaultDescription = description;
      this.defaultDisplayItem = displayItem;
      this.defaultColor = color;
   }

   public String id(){
      return id;
   }

   public boolean isBuiltIn(){
      return builtIn;
   }

   public MutableComponent getName(){
      return (name != null ? name : defaultName).copy();
   }

   public MutableComponent getDescription(){
      return getRawDescription().copy();
   }

   public List<MutableComponent> getDescriptionLines(ServerPlayer player){
      return ArchetypeUtils.componentLines(player, getRawDescription());
   }
   
   public Component getRawDescription(){
      return description != null ? description : defaultDescription;
   }

   public ItemStackTemplate displayItem(){
      return displayItem != null ? displayItem : defaultDisplayItem;
   }

   public int color(){
      return color != null ? color : defaultColor;
   }

   public Component getNameOverride(){ return name; }
   public Component getDescriptionOverride(){ return description; }
   public ItemStackTemplate getDisplayItemOverride(){ return displayItem; }
   public Integer getColorOverride(){ return color; }

   public void setName(Component name){ this.name = name; }
   public void setDescription(Component description){ this.description = description; }
   public void setDisplayItem(ItemStackTemplate displayItem){ this.displayItem = displayItem; }
   public void setColor(Integer color){ this.color = color; }

   public boolean isModified(){
      return name != null || description != null || displayItem != null || color != null;
   }

   public void resetToDefaults(){
      this.name = null;
      this.description = null;
      this.displayItem = null;
      this.color = null;
   }

   @Override
   public boolean equals(Object o){
      if(this == o) return true;
      if(o == null || getClass() != o.getClass()) return false;
      Archetype that = (Archetype) o;
      return id.equals(that.id);
   }

   @Override
   public int hashCode(){
      return id.hashCode();
   }
}
