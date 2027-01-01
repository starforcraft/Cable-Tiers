package com.ultramega.cabletiers.common.mixin;

import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.AbstractPatternGridContainerMenu;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGrid;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternType;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractPatternGridContainerMenu.class)
public interface PatternGridContainerMenuInvoker {
    @Accessor(value = "patternGrid", remap = false)
    @Nullable
    PatternGrid cabletiers$getPatternGrid();

    @Invoker(value = "getPatternType", remap = false)
    PatternType cabletiers$getPatternType();
}
