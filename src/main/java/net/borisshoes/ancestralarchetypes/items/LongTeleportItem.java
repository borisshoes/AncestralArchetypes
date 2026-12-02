package net.borisshoes.ancestralarchetypes.items;

import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.borisshoes.ancestralarchetypes.ArchetypeConfig;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class LongTeleportItem extends DirectionalTeleportItem {
   
   public LongTeleportItem(Properties settings){
      super(ArchetypeRegistry.LONG_TELEPORT, "\uD83D\uDC41", settings);
   }
   
   @Override
   public Item getPolymerItem(ItemStack itemStack, PacketContext packetContext){
      if(PolymerResourcePackUtils.hasMainPack(packetContext)){
         return Items.CLAY_BALL;
      }else{
         return Items.ENDER_PEARL;
      }
   }
   
   @Override
   protected double getMaxRange(ServerPlayer player){
      return ArchetypeConfig.getDouble(player, ArchetypeRegistry.LONG_TELEPORT_DISTANCE);
   }
   
   @Override
   protected int getCooldownTicks(ServerPlayer player){
      return ArchetypeConfig.getInt(player, ArchetypeRegistry.LONG_TELEPORT_COOLDOWN);
   }
   
   @Override
   protected int getGlowColor(){
      return 0xAA00AA;
   }
}
