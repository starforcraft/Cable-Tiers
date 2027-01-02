package com.ultramega.cabletiers.common.mixin;

import com.ultramega.cabletiers.common.autocrafting.autocrafter.NetworkTasks;

import com.refinedmods.refinedstorage.api.autocrafting.task.Task;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskId;
import com.refinedmods.refinedstorage.api.network.autocrafting.PatternProvider;
import com.refinedmods.refinedstorage.api.network.impl.autocrafting.AutocraftingNetworkComponentImpl;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AutocraftingNetworkComponentImpl.class)
public class AutocraftingNetworkComponentImplMixin implements NetworkTasks {
    @Unique
    private final Map<TaskId, Task> cabletiers$tasks = new HashMap<>();

    @Inject(method = "taskAdded", at = @At("HEAD"), remap = false)
    private void taskAdded(final PatternProvider provider, final Task task, final CallbackInfo ci) {
        this.cabletiers$tasks.put(task.getId(), task);
    }

    // Also called by taskCompleted
    @Inject(method = "taskRemoved", at = @At("HEAD"), remap = false)
    private void taskRemoved(final Task task, final CallbackInfo ci) {
        this.cabletiers$tasks.remove(task.getId());
    }

    @Override
    public Map<TaskId, Task> cabletiers$getTasks() {
        return Collections.unmodifiableMap(this.cabletiers$tasks);
    }
}
