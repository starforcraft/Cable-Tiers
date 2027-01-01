package com.ultramega.cabletiers.common.iface;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.CableType;
import com.ultramega.cabletiers.common.iface.externalstorage.TieredInterfaceExternalStorageProvider;
import com.ultramega.cabletiers.common.support.TieredNetworkNodeType;

import com.refinedmods.refinedstorage.api.autocrafting.task.TaskId;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent;
import com.refinedmods.refinedstorage.api.network.impl.autocrafting.OwnedAutocraftingTasks;
import com.refinedmods.refinedstorage.api.network.impl.node.ConfigurableEnergyNetworkNode;
import com.refinedmods.refinedstorage.api.network.impl.node.externalstorage.ExposedExternalStorage;
import com.refinedmods.refinedstorage.api.network.impl.node.iface.InterfaceAutocraftingTask;
import com.refinedmods.refinedstorage.api.network.impl.node.iface.InterfaceExportState;
import com.refinedmods.refinedstorage.api.network.impl.node.iface.InterfaceTransferResult;
import com.refinedmods.refinedstorage.api.network.node.NetworkNodeActor;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.Storage;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;

import java.util.Collection;
import java.util.Map;
import java.util.function.ToLongFunction;

import org.jspecify.annotations.Nullable;

public class TieredInterfaceNetworkNode extends ConfigurableEnergyNetworkNode {
    private final Actor actor = new NetworkNodeActor(this);
    private final OwnedAutocraftingTasks<InterfaceAutocraftingTask> autocraftingTasks = new OwnedAutocraftingTasks<>(this::insertAutocraftingOutput);
    @Nullable
    private InterfaceExportState exportState;
    @Nullable
    private InterfaceTransferResult @Nullable[] lastResults;
    private ToLongFunction<ResourceKey> transferQuotaProvider = _ -> Long.MAX_VALUE;

    public TieredInterfaceNetworkNode(final CableTiers tier) {
        super(new TieredNetworkNodeType(tier, CableType.INTERFACE), tier.getEnergyUsage(CableType.INTERFACE));
    }

    @Override
    public void setNetwork(@Nullable final Network network) {
        super.setNetwork(network);
        this.autocraftingTasks.setNetwork(network);
    }

    public void setTransferQuotaProvider(final ToLongFunction<ResourceKey> transferQuotaProvider) {
        this.transferQuotaProvider = transferQuotaProvider;
    }

    public void setAutocrafting(final boolean autocrafting) {
        this.autocraftingTasks.setEnabled(autocrafting);
    }

    public Map<TaskId, InterfaceAutocraftingTask> getAutocraftingTasks() {
        return this.autocraftingTasks.getAll();
    }

    public void setAutocraftingTasks(final Map<TaskId, InterfaceAutocraftingTask> autocraftingTasks) {
        this.autocraftingTasks.setAll(autocraftingTasks);
    }

    public void setAutocraftingTasksListener(final Runnable listener) {
        this.autocraftingTasks.setChangeListener(listener);
    }

    public boolean isActingAsExternalStorage() {
        if (this.network == null) {
            return false;
        }
        return this.network.getComponent(StorageNetworkComponent.class).hasSource(
            this::isStorageAnExternalStorageProviderThatReferencesMe
        );
    }

    private boolean isStorageAnExternalStorageProviderThatReferencesMe(final Storage storage) {
        return storage instanceof ExposedExternalStorage proxy
            && proxy.getExternalStorageProvider() instanceof TieredInterfaceExternalStorageProvider interfaceProvider
            && interfaceProvider.getInterface() == this;
    }

    @Nullable
    public InterfaceExportState getExportState() {
        return this.exportState;
    }

    public void setExportState(@Nullable final InterfaceExportState exportState) {
        this.exportState = exportState;
        this.lastResults = exportState != null
            ? new InterfaceTransferResult[exportState.getSlots()]
            : null;
    }

    @Override
    public void doWork() {
        super.doWork();
        if (this.exportState == null || this.network == null || !this.isActive()) {
            return;
        }
        final RootStorage storage = this.network.getComponent(StorageNetworkComponent.class);
        for (int i = 0; i < this.exportState.getSlots(); ++i) {
            this.updateSlot(this.exportState, i, storage);
        }
    }

    private void updateSlot(final InterfaceExportState state, final int index, final RootStorage storage) {
        final ResourceKey want = state.getRequestedResource(index);
        final ResourceKey got = state.getExportedResource(index);
        if (want == null && got == null) {
            this.updateResult(index, null);
        } else if (want == null) {
            this.clearSlot(state, index, got, storage);
        } else if (got == null) {
            this.updateEmptySlot(state, index, want, storage);
        } else {
            final boolean valid = state.isExportedResourceValid(want, got);
            if (!valid) {
                this.clearSlot(state, index, got, storage);
            } else {
                this.updateSlot(state, index, got, storage);
            }
        }
    }

    private void updateSlot(final InterfaceExportState state,
                            final int slot,
                            final ResourceKey got,
                            final RootStorage storage) {
        final long wantedAmount = state.getRequestedAmount(slot);
        final long currentAmount = state.getExportedAmount(slot);
        final long difference = wantedAmount - currentAmount;
        if (difference > 0) {
            this.extractMoreFromStorage(state, slot, got, difference, storage);
        } else if (difference < 0) {
            this.insertOverflowToStorage(state, slot, got, difference, storage);
        }
    }

    private void clearSlot(final InterfaceExportState state,
                           final int slot,
                           final ResourceKey got,
                           final RootStorage storage) {
        final long currentAmount = state.getExportedAmount(slot);
        final long inserted = storage.insert(
            got,
            Math.min(currentAmount, this.transferQuotaProvider.applyAsLong(got)),
            Action.EXECUTE,
            this.actor
        );
        if (inserted == 0) {
            this.updateResult(slot, InterfaceTransferResult.STORAGE_DOES_NOT_ACCEPT_RESOURCE);
            return;
        }
        state.shrinkExportedAmount(slot, inserted);
        final boolean empty = state.getExportedAmount(slot) == 0;
        final boolean stillWantSomething = state.getRequestedResource(slot) != null;
        this.updateResult(slot, empty && !stillWantSomething ? null : InterfaceTransferResult.EXPORTED);
    }

    private void updateEmptySlot(final InterfaceExportState state,
                                 final int slot,
                                 final ResourceKey resource,
                                 final RootStorage storage) {
        final long wantedAmount = state.getRequestedAmount(slot);
        final long correctedAmount = Math.min(this.transferQuotaProvider.applyAsLong(resource), wantedAmount);
        final Collection<ResourceKey> candidates = state.expandExportCandidates(storage, resource);
        for (final ResourceKey candidate : candidates) {
            final long extracted = storage.extract(candidate, correctedAmount, Action.EXECUTE, this.actor);
            if (extracted > 0) {
                state.setExportSlot(slot, candidate, extracted);
                this.updateResult(slot, InterfaceTransferResult.EXPORTED);
                return;
            }
        }
        this.updateResult(slot, this.autocraft(slot, resource, correctedAmount));
    }

    private void extractMoreFromStorage(final InterfaceExportState state,
                                        final int slot,
                                        final ResourceKey resource,
                                        final long amount,
                                        final RootStorage storage) {
        final long correctedAmount = Math.min(this.transferQuotaProvider.applyAsLong(resource), amount);
        final long extracted = storage.extract(resource, correctedAmount, Action.EXECUTE, this.actor);
        if (extracted == 0) {
            this.updateResult(slot, this.autocraft(slot, resource, correctedAmount));
            return;
        }
        state.growExportedAmount(slot, extracted);
        this.updateResult(slot, InterfaceTransferResult.EXPORTED);
    }

    private void insertOverflowToStorage(final InterfaceExportState state,
                                         final int slot,
                                         final ResourceKey resource,
                                         final long amount,
                                         final RootStorage storage) {
        final long correctedAmount = Math.min(this.transferQuotaProvider.applyAsLong(resource), Math.abs(amount));
        final long inserted = storage.insert(resource, correctedAmount, Action.EXECUTE, this.actor);
        if (inserted == 0) {
            this.updateResult(slot, InterfaceTransferResult.STORAGE_DOES_NOT_ACCEPT_RESOURCE);
            return;
        }
        state.shrinkExportedAmount(slot, inserted);
        this.updateResult(slot, InterfaceTransferResult.EXPORTED);
    }

    private InterfaceTransferResult autocraft(final int slot, final ResourceKey resource, final long amount) {
        if (!this.autocraftingTasks.isEnabled() || this.network == null) {
            return InterfaceTransferResult.RESOURCE_MISSING;
        }
        if (this.network.getComponent(AutocraftingNetworkComponent.class).getPatternsByOutput(resource).isEmpty()) {
            return InterfaceTransferResult.RESOURCE_MISSING;
        }
        final InterfaceAutocraftingTask task = new InterfaceAutocraftingTask(slot, resource);
        return this.autocraftingTasks.ensureRunning(this.network, resource, amount, this.actor, task)
            ? InterfaceTransferResult.AUTOCRAFTING_STARTED
            : InterfaceTransferResult.AUTOCRAFTING_MISSING_RESOURCES;
    }

    private long insertAutocraftingOutput(final InterfaceAutocraftingTask task, final ResourceKey resource, final long amount) {
        if (this.exportState == null
            || !this.isActive()
            || !task.resource().equals(resource)
            || task.slot() >= this.exportState.getSlots()) {
            return 0;
        }
        final int slot = task.slot();
        final ResourceKey exported = this.exportState.getExportedResource(slot);
        if (!resource.equals(this.exportState.getRequestedResource(slot))
            || (exported != null && !exported.equals(resource))) {
            return 0;
        }
        final long neededAmount = this.exportState.getRequestedAmount(slot) - this.exportState.getExportedAmount(slot);
        final long inserted = Math.min(amount, neededAmount);
        if (inserted <= 0) {
            return 0;
        }
        if (exported == null) {
            this.exportState.setExportSlot(slot, resource, inserted);
        } else {
            this.exportState.growExportedAmount(slot, inserted);
        }
        this.updateResult(slot, InterfaceTransferResult.EXPORTED);
        return inserted;
    }

    private void updateResult(final int slot, @Nullable final InterfaceTransferResult result) {
        if (this.lastResults == null) {
            return;
        }
        this.lastResults[slot] = result;
    }

    @Nullable
    public InterfaceTransferResult getLastResult(final int slot) {
        if (this.lastResults == null) {
            return null;
        }
        return this.lastResults[slot];
    }
}
