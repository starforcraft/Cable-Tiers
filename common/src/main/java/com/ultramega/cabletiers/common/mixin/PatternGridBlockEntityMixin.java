package com.ultramega.cabletiers.common.mixin;

import com.ultramega.cabletiers.common.autocrafting.sidedinput.SidedInput;
import com.ultramega.cabletiers.common.autocrafting.sidedinput.SidedResourceAmount;

import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridBlockEntity;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridState;

import java.util.List;
import java.util.Optional;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PatternGridBlockEntity.class)
public abstract class PatternGridBlockEntityMixin implements SidedInput {
    @Shadow(remap = false)
    @Final
    private PatternGridState patternGridState;

    @Unique
    @Override
    public void cabletiers$setSidedResources(final List<Optional<SidedResourceAmount>> sidedResources) {
        ((SidedInput) this.patternGridState).cabletiers$setSidedResources(sidedResources);
    }

    @Unique
    @Override
    public List<Optional<SidedResourceAmount>> cabletiers$getSidedResources() {
        return ((SidedInput) this.patternGridState).cabletiers$getSidedResources();
    }
}
