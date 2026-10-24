package net.borisshoes.ancestralarchetypes.datagen;

import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.tags.TagAppender;
import net.minecraft.references.BlockIds;
import net.minecraft.references.BlockItemIds;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public class BlockTagGenerator extends FabricTagsProvider.BlockTagsProvider {
   public BlockTagGenerator(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registriesFuture){
      super(output, registriesFuture);
   }

   @Override
   protected void addTags(HolderLookup.Provider lookup){
      TagAppender<Block> thirdRailBuilder = builder(ArchetypeRegistry.THIRD_RAIL_BLOCKS)
            .add(BlockItemIds.RAW_COPPER_BLOCK.block());

      List.of(BlockItemIds.COPPER_BLOCK, BlockItemIds.CUT_COPPER, BlockItemIds.CUT_COPPER_STAIRS, BlockItemIds.CUT_COPPER_SLAB,
                  BlockItemIds.CHISELED_COPPER, BlockItemIds.COPPER_GRATE, BlockItemIds.COPPER_BULB, BlockItemIds.COPPER_CHEST,
                  BlockItemIds.COPPER_DOOR, BlockItemIds.COPPER_TRAPDOOR, BlockItemIds.COPPER_BARS, BlockItemIds.COPPER_CHAIN,
                  BlockItemIds.COPPER_LANTERN, BlockItemIds.COPPER_GOLEM_STATUE, BlockItemIds.LIGHTNING_ROD)
            .forEach(collection -> collection.asList().forEach(id -> thirdRailBuilder.add(id.block())));
   }
}
