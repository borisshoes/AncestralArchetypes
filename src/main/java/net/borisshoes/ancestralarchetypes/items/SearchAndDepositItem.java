package net.borisshoes.ancestralarchetypes.items;

import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class SearchAndDepositItem extends AbilityItem {

   public SearchAndDepositItem(Properties settings){
      super(ArchetypeRegistry.SEARCH_AND_DEPOSIT, "📦", settings);
   }

   @Override
   public Item getPolymerItem(ItemStack itemStack, PacketContext packetContext){
      return Items.COPPER_CHEST.weathering().unaffected();
   }

   @Override
   public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context, HolderLookup.Provider lookup){
      return BuiltInRegistries.ITEM.getResourceKey(getPolymerItem(stack, context)).get().identifier();
   }

   @Override
   public InteractionResult use(Level world, Player user, InteractionHand hand){
      if(!(user instanceof ServerPlayer player)) return InteractionResult.PASS;

      // TODO: Deposit on use, search when sneaking with an item in the off-hand. Cooldowns use SEARCH_COOLDOWN / DEPOSIT_COOLDOWN.
      return InteractionResult.PASS;
   }
}
