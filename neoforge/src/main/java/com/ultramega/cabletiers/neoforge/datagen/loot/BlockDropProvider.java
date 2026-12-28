package com.ultramega.cabletiers.neoforge.datagen.loot;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.registry.Blocks;

import com.refinedmods.refinedstorage.common.support.CableAttachmentLootPoolEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

public class BlockDropProvider extends BlockLootSubProvider {
    public BlockDropProvider(final HolderLookup.Provider provider) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), provider);
    }

    @Override
    protected void generate() {
        for (final CableTiers tier : CableTiers.values()) {
            Blocks.INSTANCE.getTieredImporters(tier).forEach((_, _, block) -> this.dropCable(block.get()));
            Blocks.INSTANCE.getTieredExporters(tier).forEach((_, _, block) -> this.dropCable(block.get()));
            Blocks.INSTANCE.getTieredDestructors(tier).forEach((_, _, block) -> this.dropCable(block.get()));
            Blocks.INSTANCE.getTieredConstructors(tier).forEach((_, _, block) -> this.dropCable(block.get()));
            Blocks.INSTANCE.getTieredDiskInterfaces(tier).forEach((_, _, block) -> this.drop(block.get()));
            Blocks.INSTANCE.getTieredAutocrafters(tier).forEach((_, _, block) -> this.drop(block.get()));
            this.drop(Blocks.INSTANCE.getTieredInterfaces(tier).get());
        }
    }

    private void drop(final Block block) {
        this.add(block, this.createSingleItemTable(block)
            .apply(copyName()));
    }

    private void dropCable(final Block block) {
        this.add(block, LootTable.lootTable()
            .withPool(this.applyExplosionCondition(block, LootPool.lootPool()
                .add(LootItem.lootTableItem(block).apply(copyName()))))
            .withPool(this.applyExplosionCondition(block, LootPool.lootPool()
                .add(CableAttachmentLootPoolEntry.builder()))));
    }

    private static CopyComponentsFunction.Builder copyName() {
        return CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
            .include(DataComponents.CUSTOM_NAME);
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        final List<Block> blocks = new ArrayList<>();

        for (final CableTiers tier : CableTiers.values()) {
            blocks.addAll(Blocks.INSTANCE.getTieredImporters(tier).values());
            blocks.addAll(Blocks.INSTANCE.getTieredExporters(tier).values());
            blocks.addAll(Blocks.INSTANCE.getTieredDestructors(tier).values());
            blocks.addAll(Blocks.INSTANCE.getTieredConstructors(tier).values());
            blocks.addAll(Blocks.INSTANCE.getTieredDiskInterfaces(tier).values());
            blocks.addAll(Blocks.INSTANCE.getTieredAutocrafters(tier).values());
            blocks.add(Blocks.INSTANCE.getTieredInterfaces(tier).get());
        }

        return blocks;
    }
}
