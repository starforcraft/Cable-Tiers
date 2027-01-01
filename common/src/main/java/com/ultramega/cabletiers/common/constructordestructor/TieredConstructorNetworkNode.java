package com.ultramega.cabletiers.common.constructordestructor;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.CableType;
import com.ultramega.cabletiers.common.scheduling.TieredSchedulingMode;
import com.ultramega.cabletiers.common.utils.TieredSimpleNetworkNode;

import com.refinedmods.refinedstorage.api.autocrafting.task.TaskId;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent;
import com.refinedmods.refinedstorage.api.network.impl.autocrafting.OwnedAutocraftingTasks;
import com.refinedmods.refinedstorage.api.network.node.NetworkNodeActor;
import com.refinedmods.refinedstorage.api.network.node.SchedulingMode;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.api.constructordestructor.ConstructorStrategy;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceTag;
import com.refinedmods.refinedstorage.common.constructordestructor.ConstructorNetworkNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import static com.ultramega.cabletiers.common.advancedfilter.TagFilterWithFuzzyMode.getResourcesFromFilter;

public class TieredConstructorNetworkNode extends TieredSimpleNetworkNode {
    private final Actor actor = new NetworkNodeActor(this);
    private final List<TieredConstructorTask> tasks = new ArrayList<>();
    // A filter has multiple tasks if it filters on a tag
    private final List<List<TieredConstructorTask>> tasksPerFilter = new ArrayList<>();
    private final OwnedAutocraftingTasks<ResourceKey> autocraftingTasks = new OwnedAutocraftingTasks<>(this::applyAutocraftingOutput);

    @Nullable
    private Supplier<Player> playerProvider;
    @Nullable
    private ConstructorStrategy strategy;
    @Nullable
    private TieredSchedulingMode schedulingMode;

    public TieredConstructorNetworkNode(final CableTiers tier) {
        super(tier, CableType.CONSTRUCTOR);
    }

    @Override
    public void doWork() {
        super.doWork();
        if (this.network == null || !this.isActive() || this.schedulingMode == null) {
            return;
        }
        final int speed = this.getSpeed();
        for (int i = 0; i < speed; i++) {
            if (!this.schedulingMode.execute(this.tasks)) {
                break;
            }
        }
    }

    @Override
    public void setNetwork(@Nullable final Network network) {
        super.setNetwork(network);
        this.autocraftingTasks.setNetwork(network);
    }

    void setStrategy(@Nullable final ConstructorStrategy strategy) {
        this.strategy = strategy;
    }

    void setPlayerProvider(@Nullable final Supplier<Player> playerSupplier) {
        this.playerProvider = playerSupplier;
    }

    void setSchedulingMode(@Nullable final TieredSchedulingMode schedulingMode) {
        this.schedulingMode = schedulingMode;
    }

    void setAutocrafting(final boolean autocrafting) {
        this.autocraftingTasks.setEnabled(autocrafting);
    }

    Map<TaskId, ResourceKey> getAutocraftingTasks() {
        return this.autocraftingTasks.getAll();
    }

    void setAutocraftingTasks(final Map<TaskId, ResourceKey> autocraftingTasks) {
        this.autocraftingTasks.setAll(autocraftingTasks);
    }

    void setAutocraftingTasksListener(final Runnable listener) {
        this.autocraftingTasks.setChangeListener(listener);
    }

    private long applyAutocraftingOutput(final ResourceKey filter, final ResourceKey resource, final long amount) {
        if (this.strategy == null || this.playerProvider == null || !this.isActive()) {
            return 0;
        }
        if (!resource.equals(filter) || !this.isFiltered(filter)) {
            return 0;
        }
        final long quota = this.strategy.getTransferQuota(resource);
        if (quota <= 0) {
            return 0;
        }
        return this.strategy.apply(resource, Math.min(amount, quota), this.actor, this.playerProvider.get());
    }

    private boolean isFiltered(final ResourceKey resource) {
        return this.tasks.stream().anyMatch(task -> task.filter.equals(resource));
    }

    public ConstructorNetworkNode.@Nullable Result getLastResult(final int filterIndex, final int fakeIndex) {
        final TieredConstructorTask task = this.getTask(filterIndex, fakeIndex);
        return task != null ? task.lastResult : null;
    }

    @Nullable
    private TieredConstructorTask getTask(final int filterIndex, final int fakeIndex) {
        if (filterIndex >= this.tasksPerFilter.size()) {
            return null;
        }
        final List<TieredConstructorTask> filterTasks = this.tasksPerFilter.get(filterIndex);
        return fakeIndex < filterTasks.size() ? filterTasks.get(fakeIndex) : null;
    }

    void setFilters(final List<ResourceKey> filters, final List<ResourceTag> tagFilters) {
        final List<List<TieredConstructorTask>> updatedTasks = new ArrayList<>();
        for (int i = 0; i < filters.size(); ++i) {
            final List<TieredConstructorTask> filterTasks = new ArrayList<>();
            for (final ResourceKey resource : getResourcesFromFilter(filters, tagFilters, i)) {
                final TieredConstructorTask previousTask = this.getTask(i, filterTasks.size());
                final ConstructorNetworkNode.Result lastResult = previousTask != null && previousTask.filter.equals(resource)
                    ? previousTask.lastResult
                    : null;
                filterTasks.add(new TieredConstructorTask(resource, lastResult));
            }
            updatedTasks.add(filterTasks);
        }
        this.tasksPerFilter.clear();
        this.tasksPerFilter.addAll(updatedTasks);
        this.tasks.clear();
        updatedTasks.forEach(this.tasks::addAll);
    }

    class TieredConstructorTask implements SchedulingMode.ScheduledTask {
        private final ResourceKey filter;
        private ConstructorNetworkNode.@Nullable Result lastResult;

        private TieredConstructorTask(final ResourceKey filter, final ConstructorNetworkNode.@Nullable Result lastResult) {
            this.filter = filter;
            this.lastResult = lastResult;
        }

        @Override
        public boolean run() {
            if (strategy == null || network == null || playerProvider == null) {
                return false;
            }
            this.lastResult = this.construct(strategy, network, playerProvider.get());
            return this.lastResult == ConstructorNetworkNode.Result.SUCCESS;
        }

        private ConstructorNetworkNode.Result construct(final ConstructorStrategy constructorStrategy,
                                                        final Network currentNetwork,
                                                        final Player player) {
            final long quota = constructorStrategy.getTransferQuota(this.filter);
            if (quota <= 0) {
                return ConstructorNetworkNode.Result.SKIPPED;
            }
            final RootStorage rootStorage = currentNetwork.getComponent(StorageNetworkComponent.class);
            final long extracted = rootStorage.extract(this.filter, quota, Action.SIMULATE, actor);
            final long used = extracted > 0 ? constructorStrategy.apply(this.filter, extracted, actor, player) : 0;
            if (used > 0) {
                rootStorage.extract(this.filter, used, Action.EXECUTE, actor);
                return ConstructorNetworkNode.Result.SUCCESS;
            }
            if (extracted < quota) {
                return this.autocraft(currentNetwork, quota);
            }
            return ConstructorNetworkNode.Result.SKIPPED;
        }

        private ConstructorNetworkNode.Result autocraft(final Network currentNetwork, final long amount) {
            if (!autocraftingTasks.isEnabled()
                || currentNetwork.getComponent(AutocraftingNetworkComponent.class).getPatternsByOutput(this.filter).isEmpty()) {
                return ConstructorNetworkNode.Result.RESOURCE_MISSING;
            }
            return autocraftingTasks.ensureRunning(currentNetwork, this.filter, amount, actor, this.filter)
                ? ConstructorNetworkNode.Result.AUTOCRAFTING_STARTED
                : ConstructorNetworkNode.Result.AUTOCRAFTING_MISSING_RESOURCES;
        }
    }
}
