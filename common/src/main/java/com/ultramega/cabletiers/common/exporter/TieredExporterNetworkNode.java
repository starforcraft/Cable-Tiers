package com.ultramega.cabletiers.common.exporter;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.CableType;
import com.ultramega.cabletiers.common.scheduling.TieredSchedulingMode;
import com.ultramega.cabletiers.common.utils.TieredSimpleNetworkNode;

import com.refinedmods.refinedstorage.api.autocrafting.task.TaskId;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent;
import com.refinedmods.refinedstorage.api.network.impl.autocrafting.OwnedAutocraftingTasks;
import com.refinedmods.refinedstorage.api.network.impl.node.exporter.ExporterNetworkNode;
import com.refinedmods.refinedstorage.api.network.node.NetworkNodeActor;
import com.refinedmods.refinedstorage.api.network.node.SchedulingMode.ScheduledTask;
import com.refinedmods.refinedstorage.api.network.node.exporter.ExporterTransferStrategy;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.TransferHelper;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceTag;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import org.jspecify.annotations.Nullable;

import static com.ultramega.cabletiers.common.advancedfilter.TagFilterWithFuzzyMode.getResourcesFromFilter;

public class TieredExporterNetworkNode extends TieredSimpleNetworkNode {
    private final Actor actor = new NetworkNodeActor(this);
    private final List<TieredExporterTask> tasks = new ArrayList<>();
    // A filter has multiple tasks if it filters on a tag
    private final List<List<TieredExporterTask>> tasksPerFilter = new ArrayList<>();
    private final OwnedAutocraftingTasks<ResourceKey> autocraftingTasks = new OwnedAutocraftingTasks<>(this::insertAutocraftingOutput);

    private BiFunction<RootStorage, ResourceKey, Collection<ResourceKey>> expander = (_, resource) -> Collections.singletonList(resource);
    @Nullable
    private ExporterTransferStrategy transferStrategy;
    @Nullable
    private TieredSchedulingMode schedulingMode;

    public TieredExporterNetworkNode(final CableTiers tier) {
        super(tier, CableType.EXPORTER);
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

    public void setTransferStrategy(final ExporterTransferStrategy transferStrategy) {
        this.transferStrategy = transferStrategy;
    }

    public void setExpander(final BiFunction<RootStorage, ResourceKey, Collection<ResourceKey>> expander) {
        this.expander = expander;
    }

    public void setSchedulingMode(@Nullable final TieredSchedulingMode schedulingMode) {
        this.schedulingMode = schedulingMode;
    }

    public void setAutocrafting(final boolean autocrafting) {
        this.autocraftingTasks.setEnabled(autocrafting);
    }

    public Map<TaskId, ResourceKey> getAutocraftingTasks() {
        return this.autocraftingTasks.getAll();
    }

    public void setAutocraftingTasks(final Map<TaskId, ResourceKey> autocraftingTasks) {
        this.autocraftingTasks.setAll(autocraftingTasks);
    }

    public void setAutocraftingTasksListener(final Runnable listener) {
        this.autocraftingTasks.setChangeListener(listener);
    }

    private long insertAutocraftingOutput(final ResourceKey filter, final ResourceKey resource, final long amount) {
        if (this.transferStrategy == null || !this.isActive()) {
            return 0;
        }
        if (!resource.equals(filter) || !this.isFiltered(filter)) {
            return 0;
        }
        final long neededAmount = Math.min(amount, this.transferStrategy.getAutocraftingAmount(resource));
        if (neededAmount <= 0) {
            return 0;
        }
        return this.transferStrategy.insert(resource, neededAmount, Action.EXECUTE, this.actor);
    }

    private boolean isFiltered(final ResourceKey resource) {
        return this.tasks.stream().anyMatch(task -> task.filter.equals(resource));
    }

    public ExporterNetworkNode.@Nullable Result getLastResult(final int filterIndex, final int fakeIndex) {
        final TieredExporterTask task = this.getTask(filterIndex, fakeIndex);
        return task != null ? task.lastResult : null;
    }

    @Nullable
    private TieredExporterTask getTask(final int filterIndex, final int fakeIndex) {
        if (filterIndex >= this.tasksPerFilter.size()) {
            return null;
        }
        final List<TieredExporterTask> filterTasks = this.tasksPerFilter.get(filterIndex);
        return fakeIndex < filterTasks.size() ? filterTasks.get(fakeIndex) : null;
    }

    public void setFilters(final List<ResourceKey> filters, final List<ResourceTag> tagFilters) {
        final List<List<TieredExporterTask>> updatedTasks = new ArrayList<>();
        for (int i = 0; i < filters.size(); ++i) {
            final List<TieredExporterTask> filterTasks = new ArrayList<>();
            for (final ResourceKey resource : getResourcesFromFilter(filters, tagFilters, i)) {
                final TieredExporterTask previousTask = this.getTask(i, filterTasks.size());
                final ExporterNetworkNode.Result lastResult = previousTask != null && previousTask.filter.equals(resource)
                    ? previousTask.lastResult
                    : null;
                filterTasks.add(new TieredExporterTask(resource, lastResult));
            }
            updatedTasks.add(filterTasks);
        }
        this.tasksPerFilter.clear();
        this.tasksPerFilter.addAll(updatedTasks);
        this.tasks.clear();
        updatedTasks.forEach(this.tasks::addAll);
    }

    class TieredExporterTask implements ScheduledTask {
        private final ResourceKey filter;
        private ExporterNetworkNode.@Nullable Result lastResult;

        TieredExporterTask(final ResourceKey filter, final ExporterNetworkNode.@Nullable Result lastResult) {
            this.filter = filter;
            this.lastResult = lastResult;
        }

        @Override
        public boolean run() {
            if (transferStrategy == null || network == null) {
                return false;
            }
            this.lastResult = this.transfer(transferStrategy, network);
            return this.lastResult == ExporterNetworkNode.Result.EXPORTED;
        }

        private ExporterNetworkNode.Result transfer(final ExporterTransferStrategy strategy, final Network currentNetwork) {
            final RootStorage rootStorage = currentNetwork.getComponent(StorageNetworkComponent.class);
            final long amount = strategy.getTransferQuota(this.filter);
            if (amount <= 0) {
                return ExporterNetworkNode.Result.SKIPPED;
            }
            for (final ResourceKey expandedResource : expander.apply(rootStorage, this.filter)) {
                final long extractedSimulated = rootStorage.extract(expandedResource, amount, Action.SIMULATE, actor);
                if (extractedSimulated == 0) {
                    continue;
                }
                final long insertedSimulated = strategy.insert(expandedResource, extractedSimulated, Action.SIMULATE, actor);
                if (insertedSimulated <= 0) {
                    return ExporterNetworkNode.Result.DESTINATION_DOES_NOT_ACCEPT;
                }
                final long extracted = rootStorage.extract(expandedResource, insertedSimulated, Action.EXECUTE, actor);
                if (extracted == 0) {
                    continue;
                }
                final long inserted = strategy.insert(expandedResource, extracted, Action.EXECUTE, actor);
                final long leftover = extracted - inserted;
                if (leftover > 0) {
                    TransferHelper.handleLeftover(expandedResource, actor, rootStorage, leftover);
                }
                return ExporterNetworkNode.Result.EXPORTED;
            }
            return this.autocraft(strategy, currentNetwork);
        }

        private ExporterNetworkNode.Result autocraft(final ExporterTransferStrategy strategy, final Network currentNetwork) {
            if (!autocraftingTasks.isEnabled()
                || currentNetwork.getComponent(AutocraftingNetworkComponent.class).getPatternsByOutput(this.filter).isEmpty()) {
                return ExporterNetworkNode.Result.RESOURCE_MISSING;
            }
            final long autocraftingAmount = strategy.getAutocraftingAmount(this.filter);
            final long acceptedAmount = autocraftingAmount > 0
                ? strategy.insert(this.filter, autocraftingAmount, Action.SIMULATE, actor)
                : 0;
            if (acceptedAmount <= 0) {
                return ExporterNetworkNode.Result.DESTINATION_DOES_NOT_ACCEPT;
            }
            return autocraftingTasks.ensureRunning(currentNetwork, this.filter, acceptedAmount, actor, this.filter)
                ? ExporterNetworkNode.Result.AUTOCRAFTING_STARTED
                : ExporterNetworkNode.Result.AUTOCRAFTING_MISSING_RESOURCES;
        }
    }
}
