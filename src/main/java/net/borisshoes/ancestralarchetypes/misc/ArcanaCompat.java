package net.borisshoes.ancestralarchetypes.misc;

import net.borisshoes.arcananovum.blocks.EnderCrateBlockEntity;
import net.borisshoes.arcananovum.gui.NoArcanaSlot;
import net.borisshoes.arcananovum.items.ShieldOfFortitude;
import net.borisshoes.arcananovum.utils.ArcanaItemUtils;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public class ArcanaCompat {

   public static boolean isEnderCrate(BlockEntity blockEntity){
      return blockEntity instanceof EnderCrateBlockEntity;
   }

   // Matches EnderCrateGui, only locked channels may hold Arcana items
   public static Slot enderCrateSlot(BlockEntity blockEntity, int index){
      EnderCrateBlockEntity crate = (EnderCrateBlockEntity) blockEntity;
      return crate.getChannel().isLocked() ? new Slot(crate, index, 0, 0, Slot.Section.CONTAINER) : new NoArcanaSlot(crate, index, 0, 0);
   }

   public static boolean prepareEnderCrate(BlockEntity blockEntity){
      if(!(blockEntity instanceof EnderCrateBlockEntity crate)) return false;
      crate.getChannel();
      return true;
   }
   
   public static void triggerShieldOfFortitude(LivingEntity entity, float damage){
      // Activate Shield of Fortitude
      ItemStack activeItem = entity.getUseItem();
      if(ArcanaItemUtils.identifyItem(activeItem) instanceof ShieldOfFortitude shield){
         shield.shieldBlock(entity, activeItem, damage);
      }
   }
}
