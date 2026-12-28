package com.ultramega.cabletiers.neoforge.constructordestructor;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.constructordestructor.AbstractTieredConstructorBlockEntity;

import com.refinedmods.refinedstorage.neoforge.support.render.ModelProperties;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.model.data.ModelData;

public class ForgeTieredConstructorBlockEntity extends AbstractTieredConstructorBlockEntity {
    public ForgeTieredConstructorBlockEntity(final CableTiers tier, final BlockPos pos, final BlockState state) {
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
