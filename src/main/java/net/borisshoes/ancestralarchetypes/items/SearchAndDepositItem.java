package net.borisshoes.ancestralarchetypes.items;

import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ManualAttachment;
import eu.pb4.polymer.virtualentity.api.elements.BlockDisplayElement;
import net.borisshoes.ancestralarchetypes.AncestralArchetypes;
import net.borisshoes.ancestralarchetypes.ArchetypeConfig;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.PlayerArchetypeData;
import net.borisshoes.ancestralarchetypes.callbacks.ChestHighlightCallback;
import net.borisshoes.ancestralarchetypes.misc.ArcanaCompat;
import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.utils.SoundUtils;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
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
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.profile;

public class SearchAndDepositItem extends AbilityItem {
   private static final int HIGHLIGHT_TICKS = 200;
   private static final int MAX_HIGHLIGHTS = 64;
   private static final int HIGHLIGHT_COLOR = 0xE27D4F;
   private static final int FAIL_COOLDOWN = 20;
   private final Map<UUID, Integer> failMessageEnds = new HashMap<>();

   public SearchAndDepositItem(Properties settings){
      super(ArchetypeRegistry.SEARCH_AND_DEPOSIT, "📦", settings);
   }

   @Override
   public Item getPolymerItem(ItemStack itemStack, PacketContext packetContext){
      if(PolymerResourcePackUtils.hasMainPack(packetContext)){
         return Items.COPPER_INGOT;
      }else{
         return Items.COPPER_CHEST.weathering().unaffected();
      }
   }

   
   @Override
   protected boolean showsCooldownBar(ServerPlayer player){
      int ticksLeft = failMessageEnds.getOrDefault(player.getUUID(), 0) - player.level().getServer().getTickCount();
      return ticksLeft <= 0 || ticksLeft > FAIL_COOLDOWN;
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
      boolean succeeded;
      int cooldown;
      if(player.isShiftKeyDown() && !searchStack.isEmpty() && !(searchStack.getItem() instanceof AbilityItem)){
         double range = Mth.lerp(oxidation, ArchetypeConfig.getDouble(player, ArchetypeRegistry.SEARCH_RANGE), ArchetypeConfig.getDouble(player, ArchetypeRegistry.SEARCH_RANGE_OXIDIZED));
         succeeded = search(serverWorld, player, searchStack, range);
         cooldown = ArchetypeConfig.getInt(player, ArchetypeRegistry.SEARCH_COOLDOWN);
      }else{
         double range = Mth.lerp(oxidation, ArchetypeConfig.getDouble(player, ArchetypeRegistry.DEPOSIT_RANGE), ArchetypeConfig.getDouble(player, ArchetypeRegistry.DEPOSIT_RANGE_OXIDIZED));
         succeeded = deposit(serverWorld, player, range, ArchetypeConfig.getInt(player, ArchetypeRegistry.DEPOSIT_MAX_ITEMS));
         cooldown = ArchetypeConfig.getInt(player, ArchetypeRegistry.DEPOSIT_COOLDOWN);
      }
      if(!succeeded){
         cooldown = FAIL_COOLDOWN;
         failMessageEnds.put(player.getUUID(), serverWorld.getServer().getTickCount() + FAIL_COOLDOWN);
      }

      profile.setAbilityCooldown(this.ability, cooldown);
      player.connection.send(new ClientboundContainerSetSlotPacket(player.inventoryMenu.containerId, player.inventoryMenu.incrementStateId(), hand == InteractionHand.MAIN_HAND ? 36 + player.getInventory().getSelectedSlot() : 45, player.getItemInHand(hand)));
      return InteractionResult.SUCCESS;
   }

   // Moves items into nearby containers that already hold them, empty containers are only used if the config allows it
   private boolean deposit(ServerLevel world, ServerPlayer player, double range, int maxItems){
      List<ContainerTarget> targets = findContainers(world, player, range, false);
      Inventory inventory = player.getInventory();
      ContainerStorage playerStorage = ContainerStorage.of(inventory, null);
      Vec3 origin = player.position();

      // Decided before anything moves, so a container that starts empty keeps taking any item for this whole deposit
      Set<ContainerTarget> emptyTargets = ArchetypeConfig.getBoolean(player, ArchetypeRegistry.DEPOSIT_INTO_EMPTY_CONTAINERS)
            ? targets.stream().filter(target -> isEmpty(target.container())).collect(Collectors.toSet())
            : Set.of();

      long remaining = maxItems;
      long totalMoved = 0;
      Set<ContainerTarget> usedTargets = new HashSet<>();

      // The hotbar is left alone, it holds the tools and weapons the player is using
      for(int slot = Inventory.SELECTION_SIZE; slot < Inventory.INVENTORY_SIZE && remaining > 0; slot++){
         ItemStack stack = inventory.getItem(slot);
         if(stack.isEmpty() || stack.getItem() instanceof AbilityItem) continue;

         List<ContainerTarget> candidates = new ArrayList<>(targets.stream().filter(target -> emptyTargets.contains(target) || containsItem(target.container(), stack)).toList());
         // Containers that already hold the item come first, empty ones are the fallback
         candidates.sort(Comparator.comparingInt((ContainerTarget target) -> containsItem(target.container(), stack) ? 0 : 1)
               .thenComparingDouble(target -> target.pos().distToCenterSqr(origin)));

         for(ContainerTarget target : candidates){
            ItemStack current = inventory.getItem(slot);
            if(current.isEmpty() || remaining <= 0) break;

            try(Transaction transaction = Transaction.openOuter()){
               long moved = StorageUtil.move(playerStorage.getSlot(slot), allowedStorage(target, current), variant -> true, Math.min(remaining, current.getCount()), transaction);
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

      for(ContainerTarget target : usedTargets){
         world.sendParticles(ParticleTypes.WAX_ON, target.pos().getX() + 0.5, target.pos().getY() + 1.0, target.pos().getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.1);
         SoundUtils.playSound(world, target.pos(), SoundEvents.COPPER_CHEST_CLOSE, SoundSource.PLAYERS, 0.5f, 1.2f);
      }
      player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.deposit_success", totalMoved, usedTargets.size()).withStyle(ChatFormatting.GOLD), true);
      return true;
   }

   // Outlines nearby containers that hold the item for the player only
   private boolean search(ServerLevel world, ServerPlayer player, ItemStack searchStack, double range){
      List<ContainerTarget> found = findContainers(world, player, range, true).stream().filter(target -> containsItem(target.container(), searchStack)).toList();
      if(found.isEmpty()){
         player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.search_none").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
         SoundUtils.playSongToPlayer(player, SoundEvents.FIRE_EXTINGUISH, 0.25f, 0.8f);
         return false;
      }

      List<ElementHolder> holders = new ArrayList<>();
      for(ContainerTarget target : found){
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

   private record ContainerTarget(BlockPos pos, @Nullable BlockPos otherHalf, Container container, List<Slot> slots){
      List<BlockPos> positions(){
         return otherHalf == null ? List.of(pos) : List.of(pos, otherHalf);
      }
   }

   // Finds loaded, unlocked containers in range that the player may use. Of the chests, deposits only go to plain and trapped ones, as with the Copper Golem
   private static List<ContainerTarget> findContainers(ServerLevel world, ServerPlayer player, double range, boolean includeCopper){
      List<ContainerTarget> targets = new ArrayList<>();
      Set<BlockPos> otherHalves = new HashSet<>();
      Vec3 origin = player.position();
      double rangeSq = range * range;

      for(ChunkPos chunkPos : ChunkPos.rangeClosed(ChunkPos.containing(player.blockPosition()), Mth.ceil(range / 16.0)).toList()){
         LevelChunk chunk = world.getChunkSource().getChunkNow(chunkPos.x(), chunkPos.z());
         if(chunk == null) continue;

         for(BlockEntity blockEntity : new ArrayList<>(chunk.getBlockEntities().values())){
            if(!(blockEntity instanceof BaseContainerBlockEntity containerEntity)) continue;
            BlockPos pos = containerEntity.getBlockPos();
            if(pos.distToCenterSqr(origin) > rangeSq || containerEntity.isLocked()) continue;
            // Reading an unopened loot container would generate its loot
            if(containerEntity instanceof RandomizableContainerBlockEntity lootContainer && lootContainer.getLootTable() != null) continue;

            BlockPos otherHalf = null;
            Container container = containerEntity;
            if(containerEntity instanceof ChestBlockEntity chest){
               BlockState state = chest.getBlockState();
               if(!(state.getBlock() instanceof ChestBlock chestBlock) || otherHalves.contains(pos)) continue;
               boolean validType = state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST) || (includeCopper && state.is(BlockTags.COPPER_CHESTS));
               if(!validType) continue;
               if(state.getValue(ChestBlock.TYPE) != ChestType.SINGLE){
                  otherHalf = pos.relative(ChestBlock.getConnectedDirection(state));
               }
               container = ChestBlock.getContainer(chestBlock, state, world, pos, false);
               if(container == null) continue;
            }else if(!(containerEntity instanceof BarrelBlockEntity || containerEntity instanceof ShulkerBoxBlockEntity
                  || (AncestralArchetypes.hasArcana && ArcanaCompat.prepareEnderCrate(containerEntity)))){
               continue;
            }

            if(!mayUse(world, player, pos)) continue;
            if(otherHalf != null) otherHalves.add(otherHalf);
            targets.add(new ContainerTarget(pos, otherHalf, container, menuSlots(containerEntity, container)));
         }
      }
      return targets;
   }

   // Checks spawn protection and the world border like opening the container by hand would, then asks protection mods
   private static boolean mayUse(ServerLevel world, ServerPlayer player, BlockPos pos){
      if(!world.mayInteract(player, pos)) return false;
      BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
      return UseBlockCallback.EVENT.invoker().interact(player, world, InteractionHand.MAIN_HAND, hit) != InteractionResult.FAIL;
   }

   // The part of a container whose slots may take the item, partial stacks are filled before empty slots
   private static Storage<ItemVariant> allowedStorage(ContainerTarget target, ItemStack stack){
      ContainerStorage storage = ContainerStorage.of(target.container(), null);
      List<SingleSlotStorage<ItemVariant>> allowed = new ArrayList<>();
      for(int i = 0; i < target.slots().size(); i++){
         if(target.slots().get(i).mayPlace(stack)) allowed.add(storage.getSlot(i));
      }
      allowed.sort(Comparator.comparing((SingleSlotStorage<ItemVariant> slot) -> slot.isResourceBlank()));
      return new CombinedStorage<>(allowed);
   }

   // The same slots the container's menu uses, so that its placement rules apply
   private static List<Slot> menuSlots(BlockEntity blockEntity, Container container){
      List<Slot> slots = new ArrayList<>();
      for(int i = 0; i < container.getContainerSize(); i++){
         if(blockEntity instanceof ShulkerBoxBlockEntity){
            slots.add(new ShulkerBoxSlot(container, i, 0, 0));
         }else if(AncestralArchetypes.hasArcana && ArcanaCompat.isEnderCrate(blockEntity)){
            slots.add(ArcanaCompat.enderCrateSlot(blockEntity, i));
         }else{
            slots.add(new Slot(container, i, 0, 0, Slot.Section.CONTAINER));
         }
      }
      return slots;
   }

   // Only looks at usable slots, an Ender Crate's isEmpty also checks the slots its bandwidth hasn't unlocked
   private static boolean isEmpty(Container container){
      for(ItemStack contained : container){
         if(!contained.isEmpty()) return false;
      }
      return true;
   }

   private static boolean containsItem(Container container, ItemStack stack){
      for(ItemStack contained : container){
         if(ItemStack.isSameItem(contained, stack)) return true;
      }
      return false;
   }
}
