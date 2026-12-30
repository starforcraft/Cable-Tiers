package com.ultramega.cabletiers.common.exporter;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.CableType;
import com.ultramega.cabletiers.common.scheduling.TieredSchedulingMode;
import com.ultramega.cabletiers.common.utils.TieredSimpleNetworkNode;

import com.refinedmods.refinedstorage.api.network.node.NetworkNodeActor;
import com.refinedmods.refinedstorage.api.network.node.SchedulingMode.ScheduledTask;
import com.refinedmods.refinedstorage.api.network.node.exporter.ExporterTransferStrategy;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceTag;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import static com.ultramega.cabletiers.common.advancedfilter.TagFilterWithFuzzyMode.getResourcesFromFilter;

public class TieredExporterNetworkNode extends TieredSimpleNetworkNode {
    private final Actor actor = new NetworkNodeActor(this);
    private final List<TieredExporterTask> tasks = new ArrayList<>();
    // A filter has multiple tasks if it filters on a tag
    private final List<List<TieredExporterTask>> tasksPerFilter = new ArrayList<>();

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

    public void setTransferStrategy(final ExporterTransferStrategy transferStrategy) {
        this.transferStrategy = transferStrategy;
    }

    public void setSchedulingMode(@Nullable final TieredSchedulingMode schedulingMode) {
        this.schedulingMode = schedulingMode;
    }

    public ExporterTransferStrategy.@Nullable Result getLastResult(final int filterIndex, final int fakeIndex) {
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
                final ExporterTransferStrategy.Result lastResult = previousTask != null && previousTask.filter.equals(resource)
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
        private ExporterTransferStrategy.@Nullable Result lastResult;

        TieredExporterTask(final ResourceKey filter, final ExporterTransferStrategy.@Nullable Result lastResult) {
            this.filter = filter;
            this.lastResult = lastResult;
        }

        @Override
        public boolean run() {
            if (transferStrategy == null || network == null) {
                return false;
            }
            this.lastResult = transferStrategy.transfer(this.filter, actor, network);
            return this.lastResult == ExporterTransferStrategy.Result.EXPORTED;
        }
    }
}
