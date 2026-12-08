package com.ultramega.cabletiers.common.autocrafting.autocrafter;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.packet.c2s.TieredAutocrafterNameChangePacket;
import com.ultramega.cabletiers.common.packet.s2c.TieredAutocrafterLockedUpdatePacket;
import com.ultramega.cabletiers.common.packet.s2c.TieredAutocrafterNameUpdatePacket;
import com.ultramega.cabletiers.common.registry.Menus;

import com.refinedmods.refinedstorage.common.Platform;
import com.refinedmods.refinedstorage.common.autocrafting.PatternInventory;
import com.refinedmods.refinedstorage.common.autocrafting.PatternSlot;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterContainerMenu;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.LockMode;
import com.refinedmods.refinedstorage.common.support.AbstractBaseContainerMenu;
import com.refinedmods.refinedstorage.common.support.FilteredContainer;
import com.refinedmods.refinedstorage.common.support.containermenu.ClientProperty;
import com.refinedmods.refinedstorage.common.support.containermenu.ServerProperty;
import com.refinedmods.refinedstorage.common.upgrade.UpgradeContainer;
import com.refinedmods.refinedstorage.common.upgrade.UpgradeDestinations;
import com.refinedmods.refinedstorage.common.upgrade.UpgradeSlot;

import javax.annotation.Nullable;

import com.google.common.util.concurrent.RateLimiter;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class TieredAutocrafterContainerMenu extends AbstractBaseContainerMenu {
    static final int PATTERN_SLOT_X = 8;
    static final int PATTERN_SLOT_Y = 20;
    static final int PATTERN_COLUMNS = 9;
    static final int PATTERN_VISIBLE_ROWS = 6;
    static final int SLOT_SIZE = 16;
    static final int SLOT_SPACING = 18;
    static final int PATTERN_VIEWPORT_HEIGHT = PATTERN_VISIBLE_ROWS * SLOT_SPACING - 2;

    private final CableTiers tier;
    private final Player player;
    private final boolean partOfChain;
    private final boolean headOfChain;
    private int patternSlotCount;
    private int patternScrollOffset = -1;
    private boolean locked;
    private final RateLimiter nameRateLimiter = RateLimiter.create(0.5);

    @Nullable
    private TieredAutocrafterBlockEntity autocrafter;
    @Nullable
    private AutocrafterContainerMenu.Listener listener;
    private Component name;

    public TieredAutocrafterContainerMenu(final int syncId,
                                          final Inventory playerInventory,
                                          final TieredAutocrafterData data,
                                          final CableTiers tier) {
        super(Menus.INSTANCE.getTieredAutocrafters(tier), syncId);
        this.tier = tier;
        this.player = playerInventory.player;
        registerProperty(new ClientProperty<>(AutocrafterPropertyTypes.LOCK_MODE, LockMode.NEVER));
        registerProperty(new ClientProperty<>(AutocrafterPropertyTypes.PRIORITY, 0));
        registerProperty(new ClientProperty<>(AutocrafterPropertyTypes.VISIBLE_TO_THE_AUTOCRAFTER_MANAGER, true));
        registerProperty(new ClientProperty<>(AutocrafterPropertyTypes.IMPORT_MODE, ImportMode.DONT_IMPORT));
        addSlots(
            new PatternInventory(data.patternSlotCount(), playerInventory.player::level),
            new UpgradeContainer(UpgradeDestinations.AUTOCRAFTER)
        );
        this.name = Component.empty();
        this.partOfChain = data.partOfChain();
        this.headOfChain = data.headOfChain();
        this.locked = data.locked();
    }

    public TieredAutocrafterContainerMenu(final int syncId,
                                          final Inventory playerInventory,
                                          final TieredAutocrafterBlockEntity autocrafter,
                                          final CableTiers tier) {
        super(Menus.INSTANCE.getTieredAutocrafters(tier), syncId);
        this.tier = tier;
        this.autocrafter = autocrafter;
        this.player = playerInventory.player;
        this.name = autocrafter.getDisplayName();
        this.partOfChain = false;
        this.headOfChain = false;
        this.locked = autocrafter.isLocked();
        registerProperty(new ServerProperty<>(
            AutocrafterPropertyTypes.LOCK_MODE,
            autocrafter::getLockMode,
            autocrafter::setLockMode
        ));
        registerProperty(new ServerProperty<>(
            AutocrafterPropertyTypes.PRIORITY,
            autocrafter::getPriority,
            autocrafter::setPriority
        ));
        registerProperty(new ServerProperty<>(
            AutocrafterPropertyTypes.VISIBLE_TO_THE_AUTOCRAFTER_MANAGER,
            autocrafter::isVisibleToTheAutocrafterManager,
            autocrafter::setVisibleToTheAutocrafterManager
        ));
        registerProperty(new ServerProperty<>(
            AutocrafterPropertyTypes.IMPORT_MODE,
            autocrafter::getImportMode,
            autocrafter::setImportMode
        ));
        addSlots(autocrafter.getPatternContainer(), autocrafter.getUpgradeContainer());
    }

    boolean canChangeName() {
        return !partOfChain;
    }

    boolean isPartOfChain() {
        return partOfChain;
    }

    boolean isHeadOfChain() {
        return headOfChain;
    }

    boolean isLocked() {
        return locked;
    }

    void setListener(@Nullable final AutocrafterContainerMenu.Listener listener) {
        this.listener = listener;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (autocrafter == null) {
            return;
        }
        if (nameRateLimiter.tryAcquire()) {
            detectNameChange();
        }
        final boolean newLocked = autocrafter.isLocked();
        if (locked != newLocked) {
            locked = newLocked;
            Platform.INSTANCE.sendPacketToClient((ServerPlayer) player, new TieredAutocrafterLockedUpdatePacket(locked));
        }
    }

    @Override
    public boolean stillValid(final Player p) {
        if (autocrafter == null) {
            return true;
        }
        return Container.stillValidBlockEntity(autocrafter, p);
    }

    private void detectNameChange() {
        if (autocrafter == null) {
            return;
        }
        final Component newName = autocrafter.getDisplayName();
        if (!newName.equals(name)) {
            this.name = newName;
            Platform.INSTANCE.sendPacketToClient((ServerPlayer) player, new TieredAutocrafterNameUpdatePacket(newName));
        }
    }

    private void addSlots(final FilteredContainer patternContainer, final UpgradeContainer upgradeContainer) {
        patternSlotCount = patternContainer.getContainerSize();
        for (int i = 0; i < patternSlotCount; ++i) {
            final int x = PATTERN_SLOT_X + SLOT_SPACING * (i % PATTERN_COLUMNS);
            final int y = PATTERN_SLOT_Y + SLOT_SPACING * (i / PATTERN_COLUMNS);
            addSlot(tier == CableTiers.ELITE
                ? new PatternSlot(patternContainer, i, x, y, player.level())
                : new ScrollablePatternSlot(patternContainer, i, x, y, player.level()));
        }
        if (tier != CableTiers.CREATIVE) {
            final int upgradeX = tier == CableTiers.ELITE ? 187 : 204;
            for (int i = 0; i < upgradeContainer.getContainerSize(); ++i) {
                addSlot(new UpgradeSlot(upgradeContainer, i, upgradeX, 6 + i * SLOT_SPACING));
            }
        }
        addPlayerInventory(player.getInventory(), 8, tier == CableTiers.ELITE ? tier.getPlayerInventoryY() : 145);
        transferManager.addBiTransfer(player.getInventory(), upgradeContainer);
        transferManager.addBiTransfer(player.getInventory(), patternContainer);
    }

    int getPatternSlotCount() {
        return patternSlotCount;
    }

    int getPatternRows() {
        return (patternSlotCount + PATTERN_COLUMNS - 1) / PATTERN_COLUMNS;
    }

    void setPatternScrollOffset(final int offset) {
        if (patternScrollOffset == offset) {
            return;
        }
        patternScrollOffset = offset;
        final int top = PATTERN_SLOT_Y;
        final int bottom = top + PATTERN_VIEWPORT_HEIGHT;
        for (int i = 0; i < patternSlotCount; ++i) {
            final int y = top + SLOT_SPACING * (i / PATTERN_COLUMNS) - offset;
            final boolean visible = y + SLOT_SIZE > top && y < bottom;
            Platform.INSTANCE.setSlotY(getSlot(i), visible ? y : -10_000);
        }
    }

    public boolean containsPattern(final ItemStack stack) {
        for (int i = 0; i < patternSlotCount; ++i) {
            if (getSlot(i).getItem() == stack) {
                return true;
            }
        }
        return false;
    }

    public void changeName(final String newName) {
        if (partOfChain) {
            return;
        }
        if (autocrafter != null) {
            autocrafter.setCustomName(newName);
            detectNameChange();
        } else {
            Platform.INSTANCE.sendPacketToServer(new TieredAutocrafterNameChangePacket(newName));
        }
    }

    public void nameChanged(final Component newName) {
        if (listener != null) {
            listener.nameChanged(newName);
        }
    }

    public void lockedChanged(final boolean newLocked) {
        this.locked = newLocked;
        if (listener != null) {
            listener.lockedChanged(newLocked);
        }
    }

    private static final class ScrollablePatternSlot extends PatternSlot {
        private ScrollablePatternSlot(final Container container, final int index, final int x, final int y, final Level level) {
            super(container, index, x, y, level);
        }

        @Override
        public boolean isHighlightable() {
            return false;
        }
    }
}
