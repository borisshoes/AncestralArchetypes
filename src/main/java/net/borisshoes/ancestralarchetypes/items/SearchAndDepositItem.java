package net.borisshoes.ancestralarchetypes.items;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ManualAttachment;
import eu.pb4.polymer.virtualentity.api.elements.BlockDisplayElement;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.PlayerArchetypeData;
import net.borisshoes.ancestralarchetypes.callbacks.ChestHighlightCallback;
import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.utils.SoundUtils;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.CONFIG;
import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.profile;

public class SearchAndDepositItem extends AbilityItem {
   private static final int HIGHLIGHT_TICKS = 200;
   private static final int MAX_HIGHLIGHTS = 64;
   private static final int HIGHLIGHT_COLOR = 0xE27D4F;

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
      PlayerArchetypeData profile = profile(player);
      if(profile.getAbilityCooldown(this.ability) > 0){
         player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.ability_on_cooldown").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
         SoundUtils.playSongToPlayer(player, SoundEvents.FIRE_EXTINGUISH, 0.25f, 0.8f);
         return InteractionResult.PASS;
      }

      ServerLevel serverWorld = player.level();
      double oxidation = profile.getOxidation();
      ItemStack searchStack = player.getOffhandItem();
      int cooldown;
      if(player.isShiftKeyDown() && !searchStack.isEmpty() && !(searchStack.getItem() instanceof AbilityItem)){
         double range = Mth.lerp(oxidation, CONFIG.getDouble(ArchetypeRegistry.SEARCH_RANGE), CONFIG.getDouble(ArchetypeRegistry.SEARCH_RANGE_OXIDIZED));
         if(!search(serverWorld, player, searchStack, range)) return InteractionResult.SUCCESS;
         cooldown = CONFIG.getInt(ArchetypeRegistry.SEARCH_COOLDOWN);
      }else{
         double range = Mth.lerp(oxidation, CONFIG.getDouble(ArchetypeRegistry.DEPOSIT_RANGE), CONFIG.getDouble(ArchetypeRegistry.DEPOSIT_RANGE_OXIDIZED));
         if(!deposit(serverWorld, player, range, CONFIG.getInt(ArchetypeRegistry.DEPOSIT_MAX_ITEMS))) return InteractionResult.SUCCESS;
         cooldown = CONFIG.getInt(ArchetypeRegistry.DEPOSIT_COOLDOWN);
      }

      profile.setAbilityCooldown(this.ability, cooldown);
      player.connection.send(new ClientboundContainerSetSlotPacket(player.inventoryMenu.containerId, player.inventoryMenu.incrementStateId(), player.getUsedItemHand() == InteractionHand.MAIN_HAND ? 36 + player.getInventory().getSelectedSlot() : 45, player.getItemInHand(hand)));
      return InteractionResult.SUCCESS;
   }

   // Moves matching items into nearby chests, a chest takes an item if it is empty or already holds that item, as with the Copper Golem
   private boolean deposit(ServerLevel world, ServerPlayer player, double range, int maxItems){
      List<ChestTarget> targets = findChests(world, player, range, false);
      Inventory inventory = player.getInventory();
      ContainerStorage playerStorage = ContainerStorage.of(inventory, null);
      Vec3 origin = player.position();

      long remaining = maxItems;
      long totalMoved = 0;
      Set<ChestTarget> usedTargets = new HashSet<>();

      for(int slot = 0; slot < Inventory.INVENTORY_SIZE && remaining > 0; slot++){
         ItemStack stack = inventory.getItem(slot);
         if(stack.isEmpty() || stack.getItem() instanceof AbilityItem || slot == inventory.getSelectedSlot()) continue;

         List<ChestTarget> candidates = new ArrayList<>(targets.stream().filter(target -> accepts(target.container(), stack)).toList());
         // Chests that already hold the item come first, empty ones are the fallback
         candidates.sort(Comparator.comparingInt((ChestTarget target) -> containsItem(target.container(), stack) ? 0 : 1)
               .thenComparingDouble(target -> target.pos().distToCenterSqr(origin)));

         for(ChestTarget target : candidates){
            ItemStack current = inventory.getItem(slot);
            if(current.isEmpty() || remaining <= 0) break;

            try(Transaction transaction = Transaction.openOuter()){
               long moved = StorageUtil.move(playerStorage.getSlot(slot), ContainerStorage.of(target.container(), null), variant -> true, Math.min(remaining, current.getCount()), transaction);
               if(moved > 0){
                  transaction.commit();
                  totalMoved += moved;
                  remaining -= moved;
                  usedTargets.add(target);
               }
            }
         }
      }

      if(totalMoved == 0){
         player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.deposit_none").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
         SoundUtils.playSongToPlayer(player, SoundEvents.FIRE_EXTINGUISH, 0.25f, 0.8f);
         return false;
      }

      for(ChestTarget target : usedTargets){
         world.sendParticles(ParticleTypes.WAX_ON, target.pos().getX() + 0.5, target.pos().getY() + 1.0, target.pos().getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.1);
         SoundUtils.playSound(world, target.pos(), SoundEvents.COPPER_CHEST_CLOSE, SoundSource.PLAYERS, 0.5f, 1.2f);
      }
      player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.deposit_success", totalMoved, usedTargets.size()).withStyle(ChatFormatting.GOLD), true);
      return true;
   }

   // Outlines nearby chests that hold the item for the player only
   private boolean search(ServerLevel world, ServerPlayer player, ItemStack searchStack, double range){
      List<ChestTarget> found = findChests(world, player, range, true).stream().filter(target -> containsItem(target.container(), searchStack)).toList();
      if(found.isEmpty()){
         player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.search_none").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
         SoundUtils.playSongToPlayer(player, SoundEvents.FIRE_EXTINGUISH, 0.25f, 0.8f);
         return false;
      }

      List<ElementHolder> holders = new ArrayList<>();
      for(ChestTarget target : found){
         for(BlockPos pos : target.positions()){
            if(holders.size() >= MAX_HIGHLIGHTS) break;
            holders.add(highlight(world, player, pos));
         }
      }
      BorisLib.addTickTimerCallback(new ChestHighlightCallback(HIGHLIGHT_TICKS, player, holders));
      SoundUtils.playSongToPlayer(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.4f);
      player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.search_success", found.size()).withStyle(ChatFormatting.GOLD), true);
      return true;
   }

   private ElementHolder highlight(ServerLevel world, ServerPlayer player, BlockPos pos){
      ElementHolder holder = new ElementHolder();
      BlockDisplayElement display = new BlockDisplayElement(Blocks.GLASS.defaultBlockState());
      display.setGlowing(true);
      display.setGlowColorOverride(HIGHLIGHT_COLOR);
      display.setBrightness(Brightness.FULL_BRIGHT);
      display.setViewRange(2.0f);
      display.setScale(new Vector3f(1.02f, 1.02f, 1.02f));
      display.setTranslation(new Vector3f(-0.01f, -0.01f, -0.01f));
      holder.addElement(display);
      new ManualAttachment(holder, world, () -> Vec3.atLowerCornerOf(pos));
      holder.startWatching(player);
      return holder;
   }

   private record ChestTarget(BlockPos pos, @Nullable BlockPos otherHalf, Container container){
      List<BlockPos> positions(){
         return otherHalf == null ? List.of(pos) : List.of(pos, otherHalf);
      }
   }

   // Finds loaded, unlocked chests in range that the player may use. Deposits only go to plain and trapped chests, as with the Copper Golem
   private static List<ChestTarget> findChests(ServerLevel world, ServerPlayer player, double range, boolean includeCopper){
      List<ChestTarget> targets = new ArrayList<>();
      Set<BlockPos> otherHalves = new HashSet<>();
      Vec3 origin = player.position();
      double rangeSq = range * range;

      for(ChunkPos chunkPos : ChunkPos.rangeClosed(ChunkPos.containing(player.blockPosition()), Mth.ceil(range / 16.0)).toList()){
         LevelChunk chunk = world.getChunkSource().getChunkNow(chunkPos.x(), chunkPos.z());
         if(chunk == null) continue;

         for(BlockEntity blockEntity : new ArrayList<>(chunk.getBlockEntities().values())){
            if(!(blockEntity instanceof ChestBlockEntity chest)) continue;
            BlockPos pos = chest.getBlockPos();
            BlockState state = chest.getBlockState();
            if(!(state.getBlock() instanceof ChestBlock chestBlock)) continue;
            if(otherHalves.contains(pos)) continue;

            boolean validType = state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST) || (includeCopper && state.is(BlockTags.COPPER_CHESTS));
            if(!validType || pos.distToCenterSqr(origin) > rangeSq) continue;
            if(((BaseContainerBlockEntity) chest).isLocked() || !chest.getEntitiesWithContainerOpen().isEmpty()) continue;
            if(!mayUse(world, player, pos)) continue;

            BlockPos otherHalf = null;
            if(state.getValue(ChestBlock.TYPE) != ChestType.SINGLE){
               otherHalf = pos.relative(ChestBlock.getConnectedDirection(state));
               otherHalves.add(otherHalf);
            }
            Container container = ChestBlock.getContainer(chestBlock, state, world, pos, false);
            if(container == null) continue;
            targets.add(new ChestTarget(pos, otherHalf, container));
         }
      }
      return targets;
   }

   // Asks protection mods whether the player could open the chest
   private static boolean mayUse(ServerLevel world, ServerPlayer player, BlockPos pos){
      BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
      return UseBlockCallback.EVENT.invoker().interact(player, world, InteractionHand.MAIN_HAND, hit) != InteractionResult.FAIL;
   }

   private static boolean accepts(Container container, ItemStack stack){
      return container.isEmpty() || containsItem(container, stack);
   }

   private static boolean containsItem(Container container, ItemStack stack){
      for(ItemStack contained : container){
         if(ItemStack.isSameItem(contained, stack)) return true;
      }
      return false;
   }
}
