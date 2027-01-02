package com.ultramega.cabletiers.common.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.Pattern;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskImpl;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TaskImpl.class)
public interface InvokerTaskImpl {
    /**
     * @return the patterns that aren't completed yet
     */
    @Accessor(value = "patterns", remap = false)
    Map<Pattern, ?> cabletiers$getPatterns();
}
