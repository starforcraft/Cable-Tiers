package com.ultramega.cabletiers.common.autocrafting.autocrafter;

import com.ultramega.cabletiers.common.mixin.TaskImplInvoker;

import com.refinedmods.refinedstorage.api.autocrafting.Pattern;
import com.refinedmods.refinedstorage.api.autocrafting.PatternType;
import com.refinedmods.refinedstorage.api.autocrafting.task.Task;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskId;
import com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent;
import com.refinedmods.refinedstorage.api.network.impl.node.patternprovider.PatternProviderNetworkNode;
import com.refinedmods.refinedstorage.api.network.node.NetworkNodeActor;
import com.refinedmods.refinedstorage.api.network.node.NetworkNodeType;
import com.refinedmods.refinedstorage.api.network.node.importer.ImporterTransferStrategy;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.resource.filter.Filter;
import com.refinedmods.refinedstorage.api.resource.filter.FilterMode;
import com.refinedmods.refinedstorage.api.storage.Actor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

public class ExtendedPatternProviderNetworkNode extends PatternProviderNetworkNode {
    private final Filter emptyFilter = new Filter();

    private final Map<Integer, @Nullable List<ResourceAmount>> patternOutputs = new HashMap<>();
    private final Filter patternOutputFilter = new Filter();

    private final Map<TaskId, RequestedResources> requestedResources = new HashMap<>();
    private final Filter requestedResourceFilter = new Filter();
    private final Filter requestedResourceFilterDeep = new Filter();

    private final Actor actor = new NetworkNodeActor(this);

    @Nullable
    private Supplier<ImportMode> importMode;
    @Nullable
    private ImporterTransferStrategy transferStrategy;

    public ExtendedPatternProviderNetworkNode(final NetworkNodeType type, final long energyUsage, final int patterns) {
        super(type, energyUsage, patterns);

        this.patternOutputFilter.setMode(FilterMode.ALLOW);
        this.requestedResourceFilter.setMode(FilterMode.ALLOW);
        this.requestedResourceFilterDeep.setMode(FilterMode.ALLOW);
    }

    @Override
    public void doWork() {
        super.doWork();
        if (this.network == null || !this.isActive() || this.transferStrategy == null) {
            return;
        }

        final ImportMode mode = this.importMode != null ? this.importMode.get() : null;
        if (mode == null || mode == ImportMode.DONT_IMPORT) {
            return;
        }
        if (mode == ImportMode.IMPORT_REQUESTED_RESOURCES || mode == ImportMode.IMPORT_REQUESTED_RESOURCES_DEEP) {
            this.updateRequestedResources(this.network.getComponent(AutocraftingNetworkComponent.class));
        }

        final Filter filter = switch (mode) {
            case IMPORT_EVERYTHING -> this.emptyFilter;
            case IMPORT_PATTERN_OUTPUTS -> this.patternOutputFilter;
            case IMPORT_REQUESTED_RESOURCES -> this.requestedResourceFilter;
            case IMPORT_REQUESTED_RESOURCES_DEEP -> this.requestedResourceFilterDeep;
            default -> null;
        };
        if (filter != null) {
            this.transferStrategy.transfer(filter, this.actor, this.network);
        }
    }

    private void updateRequestedResources(final AutocraftingNetworkComponent autocrafting) {
        if (!(autocrafting instanceof NetworkTasks networkTasks)) {
            return;
        }
        final Map<TaskId, Task> tasks = networkTasks.cabletiers$getTasks();

        boolean changed = this.requestedResources.keySet().retainAll(tasks.keySet());
        for (final Task task : tasks.values()) {
            if (!(task instanceof TaskImplInvoker taskImpl)) {
                continue;
            }
            // A task only ever loses patterns (once they are completed), so as long as the count is the same, nothing has changed
            final Set<Pattern> activePatterns = taskImpl.cabletiers$getPatterns().keySet();
            final RequestedResources current = this.requestedResources.get(task.getId());
            if (current == null || current.activePatternCount() != activePatterns.size()) {
                this.requestedResources.put(task.getId(), this.collectRequestedResources(task, activePatterns));
                changed = true;
            }
        }

        if (changed) {
            this.updateRequestedResourceFilters();
        }
    }

    /**
     * A task only runs in the autocrafter that has the pattern of the final product. The sub-ingredients can be crafted by any other
     * autocrafter in the network, so for tasks running elsewhere we only look at the resources that our own patterns output.
     */
    private RequestedResources collectRequestedResources(final Task task, final Set<Pattern> activePatterns) {
        final boolean ownTask = this.getTasks().contains(task);
        final Set<ResourceKey> activeOutputs = activePatterns.stream()
            .map(Pattern::layout)
            .filter(layout -> ownTask || layout.type() == PatternType.EXTERNAL)
            .flatMap(layout -> layout.outputs().stream())
            .map(ResourceAmount::resource)
            .filter(resource -> ownTask || this.patternOutputFilter.isAllowed(resource))
            .collect(Collectors.toSet());
        final boolean importsFinalProduct = ownTask || activeOutputs.contains(task.getResource());
        return new RequestedResources(activePatterns.size(), importsFinalProduct ? task.getResource() : null, activeOutputs);
    }

    private void updateRequestedResourceFilters() {
        this.requestedResourceFilter.setFilters(this.requestedResources.values().stream()
            .map(RequestedResources::finalProduct)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet()));
        this.requestedResourceFilterDeep.setFilters(this.requestedResources.values().stream()
            .flatMap(resources -> resources.activeOutputs().stream())
            .collect(Collectors.toSet()));
    }

    public void setTransferStrategy(final ImporterTransferStrategy transferStrategy) {
        this.transferStrategy = transferStrategy;
    }

    public void updatePatternOutputFilter(final int slot, @Nullable final Pattern pattern) {
        this.patternOutputs.put(slot, pattern != null ? pattern.layout().outputs() : null);
        final Set<ResourceKey> filters = this.patternOutputs.values().stream()
            .filter(Objects::nonNull)
            .flatMap(List::stream)
            .map(ResourceAmount::resource)
            .collect(Collectors.toSet());
        this.patternOutputFilter.setFilters(filters);

        // These depend on our pattern outputs, they will be collected again the next time we import
        this.requestedResources.clear();
        this.updateRequestedResourceFilters();
    }

    public void setImportMode(final Supplier<ImportMode> importMode) {
        this.importMode = importMode;
    }

    private record RequestedResources(int activePatternCount, @Nullable ResourceKey finalProduct, Set<ResourceKey> activeOutputs) {
    }
}
