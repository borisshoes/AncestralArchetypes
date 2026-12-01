package net.borisshoes.ancestralarchetypes;

import net.borisshoes.ancestralarchetypes.misc.ArchetypeUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStackTemplate;

import java.util.List;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.MOD_ID;

public record Archetype(String id, ItemStackTemplate displayItem, int color) {
   
   public MutableComponent getName(){
      return Component.translatable(MOD_ID + ".archetype.name." + id);
   }
   
   public MutableComponent getDescription(){
      return Component.translatable(MOD_ID + ".archetype.description." + id);
   }

   public List<MutableComponent> getDescriptionLines(ServerPlayer player){
      return ArchetypeUtils.translatedLines(player, MOD_ID + ".archetype.description." + id);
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
