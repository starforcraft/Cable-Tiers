package com.ultramega.cabletiers.neoforge.exporter;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.exporter.AbstractTieredExporterBlockEntity;

import com.refinedmods.refinedstorage.neoforge.support.render.ModelProperties;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.model.data.ModelData;

public class ForgeTieredExporterBlockEntity extends AbstractTieredExporterBlockEntity {
    public ForgeTieredExporterBlockEntity(final CableTiers tier, final BlockPos pos, final BlockState state) {
        super(tier, pos, state);
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder().with(ModelProperties.CABLE_CONNECTIONS, this.connections).build();
    }

    @Override
    public void applyStructureRotation(final Mirror mirror, final Rotation rotation) {
        this.transform(mirror, rotation);
    }
}
