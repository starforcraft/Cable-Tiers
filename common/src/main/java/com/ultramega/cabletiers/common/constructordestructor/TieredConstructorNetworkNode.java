package com.ultramega.cabletiers.common.constructordestructor;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.CableType;
import com.ultramega.cabletiers.common.scheduling.TieredSchedulingMode;
import com.ultramega.cabletiers.common.utils.TieredSimpleNetworkNode;

import com.refinedmods.refinedstorage.api.network.node.NetworkNodeActor;
import com.refinedmods.refinedstorage.api.network.node.SchedulingMode;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.constructordestructor.ConstructorStrategy;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceTag;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import static com.ultramega.cabletiers.common.advancedfilter.TagFilterWithFuzzyMode.getResourcesFromFilter;

public class TieredConstructorNetworkNode extends TieredSimpleNetworkNode {
    private final Actor actor = new NetworkNodeActor(this);
    private final List<TieredConstructorTask> tasks = new ArrayList<>();
    // A filter has multiple tasks if it filters on a tag
    private final List<List<TieredConstructorTask>> tasksPerFilter = new ArrayList<>();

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

    void setStrategy(@Nullable final ConstructorStrategy strategy) {
        this.strategy = strategy;
    }

    void setPlayerProvider(@Nullable final Supplier<Player> playerSupplier) {
        this.playerProvider = playerSupplier;
    }

    void setSchedulingMode(@Nullable final TieredSchedulingMode schedulingMode) {
        this.schedulingMode = schedulingMode;
    }

    public ConstructorStrategy.@Nullable Result getLastResult(final int filterIndex, final int fakeIndex) {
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
                final ConstructorStrategy.Result lastResult = previousTask != null && previousTask.filter.equals(resource)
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
        private ConstructorStrategy.@Nullable Result lastResult;

        private TieredConstructorTask(final ResourceKey filter, final ConstructorStrategy.@Nullable Result lastResult) {
            this.filter = filter;
            this.lastResult = lastResult;
        }

        @Override
        public boolean run() {
            if (strategy == null || network == null || playerProvider == null) {
                return false;
            }
            final Player player = playerProvider.get();
            this.lastResult = strategy.apply(this.filter, actor, player, network);
            return this.lastResult == ConstructorStrategy.Result.SUCCESS;
        }
    }
}
