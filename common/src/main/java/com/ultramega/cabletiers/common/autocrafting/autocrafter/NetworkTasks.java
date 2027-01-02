package com.ultramega.cabletiers.common.autocrafting.autocrafter;

import com.refinedmods.refinedstorage.api.autocrafting.task.Task;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskId;

import java.util.Map;

/**
 * Gives access to all tasks in a network, regardless of which autocrafter (from any mod) is running them.
 */
public interface NetworkTasks {
    Map<TaskId, Task> cabletiers$getTasks();
}
