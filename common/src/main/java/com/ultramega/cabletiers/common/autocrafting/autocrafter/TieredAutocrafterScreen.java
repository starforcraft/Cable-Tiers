package com.ultramega.cabletiers.common.autocrafting.autocrafter;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.support.AbstractAdvancedFilterScreen;

import com.refinedmods.refinedstorage.common.Platform;
import com.refinedmods.refinedstorage.common.api.autocrafting.PatternOutputRenderingScreen;
import com.refinedmods.refinedstorage.common.autocrafting.PatternSlot;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterContainerMenu;
import com.refinedmods.refinedstorage.common.support.AbstractBaseScreen;
import com.refinedmods.refinedstorage.common.support.tooltip.HelpClientTooltipComponent;
import com.refinedmods.refinedstorage.common.support.widget.History;
import com.refinedmods.refinedstorage.common.support.widget.ScrollbarWidget;
import com.refinedmods.refinedstorage.common.support.widget.SearchFieldWidget;
import com.refinedmods.refinedstorage.common.support.widget.TextMarquee;
import com.refinedmods.refinedstorage.common.util.ClientPlatformUtil;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import static com.refinedmods.refinedstorage.common.util.IdentifierUtil.createIdentifier;
import static com.refinedmods.refinedstorage.common.util.IdentifierUtil.createTranslation;
import static com.refinedmods.refinedstorage.common.util.IdentifierUtil.createTranslationAsHeading;
import static com.ultramega.cabletiers.common.autocrafting.autocrafter.TieredAutocrafterContainerMenu.PATTERN_COLUMNS;
import static com.ultramega.cabletiers.common.autocrafting.autocrafter.TieredAutocrafterContainerMenu.PATTERN_SLOT_X;
import static com.ultramega.cabletiers.common.autocrafting.autocrafter.TieredAutocrafterContainerMenu.PATTERN_SLOT_Y;
import static com.ultramega.cabletiers.common.autocrafting.autocrafter.TieredAutocrafterContainerMenu.PATTERN_VIEWPORT_HEIGHT;
import static com.ultramega.cabletiers.common.autocrafting.autocrafter.TieredAutocrafterContainerMenu.PATTERN_VISIBLE_ROWS;
import static com.ultramega.cabletiers.common.autocrafting.autocrafter.TieredAutocrafterContainerMenu.SLOT_SIZE;
import static com.ultramega.cabletiers.common.autocrafting.autocrafter.TieredAutocrafterContainerMenu.SLOT_SPACING;
import static com.ultramega.cabletiers.common.utils.CableTiersIdentifierUtil.createCableTiersIdentifier;
import static java.util.Objects.requireNonNull;

public class TieredAutocrafterScreen extends AbstractBaseScreen<TieredAutocrafterContainerMenu>
    implements AutocrafterContainerMenu.Listener, PatternOutputRenderingScreen {
    private static final ResourceLocation SCROLLABLE_TEXTURE =
        createCableTiersIdentifier("textures/gui/ultra_mega_creative_autocrafter.png");
    private static final ResourceLocation PATTERN_ROW = createIdentifier("grid/row");
    private static final int PATTERN_VIEWPORT_X = PATTERN_SLOT_X - 1;
    private static final int PATTERN_VIEWPORT_WIDTH = PATTERN_COLUMNS * SLOT_SPACING;
    private static final int SCROLLBAR_X = 174;
    private static final int SCROLLBAR_WIDTH = 12;

    private static final Component EMPTY_PATTERN_SLOT = createTranslationAsHeading(
        "gui", "autocrafter.empty_pattern_slot"
    );

    private static final Component CHAINED = createTranslation("gui", "autocrafter.chained");
    private static final Component CHAINED_HELP = createTranslation("gui", "autocrafter.chained.help");
    private static final Component CHAINED_HEAD_HELP = createTranslation("gui", "autocrafter.chained.head_help");
    private static final Component NOT_CHAINED = createTranslation("gui", "autocrafter.not_chained");
    private static final Component NOT_CHAINED_HELP = createTranslation("gui", "autocrafter.not_chained.help");
    private static final Component EDIT = createTranslation("gui", "autocrafter.edit_name");
    private static final Component CURRENTLY_LOCKED = createTranslation("gui", "autocrafter.currently_locked");

    private static final ResourceLocation NAME_BACKGROUND = createIdentifier("widget/autocrafter_name");
    private static final List<String> CRAFTER_NAME_HISTORY = new ArrayList<>();

    private final Inventory playerInventory;
    private final CableTiers tier;

    @Nullable
    private LockModeSideButtonWidget lockModeSideButtonWidget;

    @Nullable
    private ScrollbarWidget scrollbar;
    @Nullable
    private EditBox nameField;
    @Nullable
    private Button editButton;
    private boolean editName;

    public TieredAutocrafterScreen(final TieredAutocrafterContainerMenu menu,
                                   final Inventory playerInventory,
                                   final Component title,
                                   final CableTiers tier) {
        super(menu, playerInventory, new TextMarquee(title, getTitleMaxWidth(menu)));
        this.playerInventory = playerInventory;
        this.tier = tier;

        this.inventoryLabelY = tier == CableTiers.ELITE ? 60 : 132;
        this.imageHeight = tier == CableTiers.ELITE ? 155 : 227;
        this.imageWidth = switch (tier) {
            case ELITE -> 210;
            case ULTRA, MEGA -> 227;
            case CREATIVE -> 193;
        };
    }

    @Override
    protected void renderBg(final GuiGraphics graphics, final float delta, final int mouseX, final int mouseY) {
        super.renderBg(graphics, delta, mouseX, mouseY);
        if (scrollbar != null) {
            scrollbar.render(graphics, mouseX, mouseY, delta);
            renderPatternViewport(graphics, mouseX, mouseY);
        }
        if (editName) {
            graphics.blitSprite(NAME_BACKGROUND, leftPos + 7, topPos + 5, 162, 12);
        }
    }

    private void renderPatternViewport(final GuiGraphics graphics, final int mouseX, final int mouseY) {
        final int viewportX = leftPos + PATTERN_VIEWPORT_X;
        final int viewportY = topPos + PATTERN_SLOT_Y;
        graphics.enableScissor(viewportX, viewportY, viewportX + PATTERN_VIEWPORT_WIDTH, viewportY + PATTERN_VIEWPORT_HEIGHT);

        final int offset = getPatternScrollOffset();
        final int firstRow = offset / SLOT_SPACING;
        final int endRow = Math.min(getMenu().getPatternRows(), firstRow + PATTERN_VISIBLE_ROWS + 1);
        for (int row = firstRow; row < endRow; ++row) {
            final int y = viewportY - 1 + row * SLOT_SPACING - offset;
            graphics.blitSprite(PATTERN_ROW, viewportX, y, PATTERN_VIEWPORT_WIDTH, SLOT_SPACING);
        }

        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        final int endSlot = Math.min(getMenu().getPatternSlotCount(), endRow * PATTERN_COLUMNS);
        for (int i = firstRow * PATTERN_COLUMNS; i < endSlot; ++i) {
            final Slot slot = getMenu().getSlot(i);
            super.renderSlot(graphics, slot);
            if (isHovering(slot.x, slot.y, SLOT_SIZE, SLOT_SIZE, mouseX, mouseY)) {
                renderSlotHighlight(graphics, slot.x, slot.y, 0);
            }
        }
        graphics.pose().popPose();
        graphics.disableScissor();
    }

    @Override
    protected void renderSlot(final GuiGraphics graphics, final Slot slot) {
        if (tier == CableTiers.ELITE || !(slot instanceof PatternSlot)) {
            super.renderSlot(graphics, slot);
        }
    }

    @Override
    protected boolean isHovering(final int x,
                                 final int y,
                                 final int width,
                                 final int height,
                                 final double mouseX,
                                 final double mouseY) {
        // Vanilla uses this rectangle for both hover rendering and slot interaction
        final boolean patternSlot = tier != CableTiers.ELITE && width == SLOT_SIZE && height == SLOT_SIZE
            && x >= PATTERN_SLOT_X && x < PATTERN_VIEWPORT_X + PATTERN_VIEWPORT_WIDTH
            && y < PATTERN_SLOT_Y + PATTERN_VIEWPORT_HEIGHT;
        final int viewportX = leftPos + PATTERN_VIEWPORT_X;
        final boolean insideViewport = isWithinPatternRows(mouseY)
            && mouseX >= viewportX && mouseX < viewportX + PATTERN_VIEWPORT_WIDTH;
        return (!patternSlot || insideViewport) && super.isHovering(x, y, width, height, mouseX, mouseY);
    }

    @Override
    protected void init() {
        super.init();
        getMenu().setListener(this);

        tryAddLockModeSideButton();
        addSideButton(new AutocrafterPrioritySideButtonWidget(
            getMenu().getProperty(AutocrafterPropertyTypes.PRIORITY),
            playerInventory,
            this
        ));
        addSideButton(new VisibleToTheAutocrafterManagerSideButtonWidget(
            getMenu().getProperty(AutocrafterPropertyTypes.VISIBLE_TO_THE_AUTOCRAFTER_MANAGER)
        ));
        addSideButton(new AutocrafterImportModeSideButtonWidget(
            getMenu().getProperty(AutocrafterPropertyTypes.IMPORT_MODE)
        ));

        if (tier != CableTiers.ELITE) {
            initScrollbar();
        }

        nameField = new SearchFieldWidget(
            font,
            leftPos + 8 + 1,
            topPos + 6 + 1,
            159 - 6,
            new History(CRAFTER_NAME_HISTORY)
        );
        nameField.setValue(title.getString());
        nameField.setBordered(false);
        nameField.setCanLoseFocus(false);
        addWidget(nameField);

        editButton = addRenderableWidget(Button.builder(EDIT, button -> setEditName(true))
            .pos(getEditButtonX(), topPos + titleLabelY - 3)
            .size(getEditButtonWidth(), 14)
            .build());
        editButton.active = getMenu().canChangeName();

        setEditName(false);
    }

    @Override
    public void render(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);
        if (nameField != null && editName) {
            nameField.render(graphics, mouseX, mouseY, partialTicks);
        }
    }

    @Override
    protected void renderLabels(final GuiGraphics graphics, final int mouseX, final int mouseY) {
        if (editName) {
            renderPlayerInventoryTitle(graphics);
            return;
        }
        super.renderLabels(graphics, mouseX, mouseY);
        final Component title = getChainingTitle(menu);
        graphics.drawString(font, title, getChainingTitleX(title), titleLabelY, 4210752, false);
    }

    private void initScrollbar() {
        final int previousOffset = getPatternScrollOffset();
        scrollbar = new ScrollbarWidget(leftPos + SCROLLBAR_X, topPos + PATTERN_SLOT_Y,
            ScrollbarWidget.Type.NORMAL, PATTERN_VIEWPORT_HEIGHT);
        final int scrollRows = Math.max(0, getMenu().getPatternRows() - PATTERN_VISIBLE_ROWS);
        final int offsetPerRow = scrollbar.isSmoothScrolling() ? SLOT_SPACING : 1;
        scrollbar.setMaxOffset(scrollRows * offsetPerRow);
        scrollbar.setEnabled(scrollRows > 0);
        scrollbar.active = scrollRows > 0;
        scrollbar.setListener(offset -> getMenu().setPatternScrollOffset(getPatternScrollOffset()));
        scrollbar.setOffset(previousOffset * offsetPerRow / SLOT_SPACING);
        addWidget(scrollbar);
    }

    private int getPatternScrollOffset() {
        if (scrollbar == null) {
            return 0;
        }
        final int offset = (int) scrollbar.getOffset();
        return scrollbar.isSmoothScrolling() ? offset : offset * SLOT_SPACING;
    }

    private boolean isWithinPatternRows(final double mouseY) {
        return mouseY >= topPos + PATTERN_SLOT_Y && mouseY < topPos + PATTERN_SLOT_Y + PATTERN_VIEWPORT_HEIGHT;
    }

    private static int getTitleMaxWidth(final TieredAutocrafterContainerMenu menu) {
        final int chainingTitleWidth = Minecraft.getInstance().font.width(getChainingTitle(menu));
        final int editButtonWidth = getEditButtonWidth();
        return TITLE_MAX_WIDTH - chainingTitleWidth - editButtonWidth - 10;
    }

    private int getEditButtonX() {
        return leftPos + titleLabelX + titleMarquee.getEffectiveWidth(font) + 2;
    }

    private static int getEditButtonWidth() {
        return Minecraft.getInstance().font.width(EDIT) + 8;
    }

    private static Component getChainingTitle(final TieredAutocrafterContainerMenu menu) {
        return (menu.isPartOfChain() || menu.isHeadOfChain()) ? CHAINED : NOT_CHAINED;
    }

    private Component getChainingTooltip() {
        if (!getMenu().isPartOfChain() && !getMenu().isHeadOfChain()) {
            return NOT_CHAINED_HELP;
        }
        return getMenu().isHeadOfChain() ? CHAINED_HEAD_HELP : CHAINED_HELP;
    }

    private void tryAddLockModeSideButton() {
        if (getMenu().isPartOfChain()) {
            return;
        }
        lockModeSideButtonWidget = new LockModeSideButtonWidget(
            getMenu().getProperty(AutocrafterPropertyTypes.LOCK_MODE)
        );
        lockedChanged(getMenu().isLocked());
        addSideButton(lockModeSideButtonWidget);
    }

    private void setEditName(final boolean editName) {
        this.editName = editName;
        if (nameField != null) {
            nameField.visible = editName;
            nameField.setFocused(editName);
            nameField.setCanLoseFocus(!editName);
            if (editName) {
                setFocused(nameField);
            } else {
                setFocused(null);
            }
        }
        if (editButton != null) {
            editButton.visible = !editName;
        }
    }

    private int getChainingTitleX(final Component title) {
        final int right = tier == CableTiers.ELITE ? 169 : 187;
        return right - font.width(title);
    }

    @Override
    public boolean charTyped(final char unknown1, final int unknown2) {
        return (nameField != null && editName && nameField.charTyped(unknown1, unknown2))
            || super.charTyped(unknown1, unknown2);
    }

    @Override
    public boolean keyPressed(final int key, final int scanCode, final int modifiers) {
        if (nameField != null && editName) {
            if (nameField.isFocused() && saveOrCancel(key)) {
                return true;
            }
            return nameField.keyPressed(key, scanCode, modifiers);
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(final double mouseX, final double mouseY, final int button) {
        return (scrollbar != null && scrollbar.mouseClicked(mouseX, mouseY, button))
            || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void mouseMoved(final double mouseX, final double mouseY) {
        if (scrollbar != null) {
            scrollbar.mouseMoved(mouseX, mouseY);
        }
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseReleased(final double mouseX, final double mouseY, final int button) {
        return (scrollbar != null && scrollbar.mouseReleased(mouseX, mouseY, button))
            || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(final double mouseX, final double mouseY, final double scrollX, final double scrollY) {
        if (scrollbar != null && scrollY != 0 && !hasShiftDown() && !ClientPlatformUtil.isCommandOrControlDown()
            && isWithinPatternRows(mouseY) && mouseX >= leftPos + PATTERN_VIEWPORT_X
            && mouseX < leftPos + SCROLLBAR_X + SCROLLBAR_WIDTH
            && scrollbar.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private boolean saveOrCancel(final int key) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            getMenu().changeName(requireNonNull(nameField).getValue());
            setEditName(false);
            return true;
        } else if (key == GLFW.GLFW_KEY_ESCAPE) {
            setEditName(false);
            requireNonNull(nameField).setValue(titleMarquee.getText().getString());
            return true;
        }
        return false;
    }

    @Override
    protected void renderTooltip(final GuiGraphics graphics, final int x, final int y) {
        if (hoveredSlot instanceof PatternSlot patternSlot
            && !patternSlot.hasItem()
            && getMenu().getCarried().isEmpty()) {
            graphics.renderTooltip(font, EMPTY_PATTERN_SLOT, x, y);
            return;
        }
        final Component chainingTitle = getChainingTitle(getMenu());
        final int chainingTitleX = getChainingTitleX(chainingTitle);
        if (isHovering(chainingTitleX, titleLabelY, font.width(chainingTitle), font.lineHeight, x, y)) {
            final Component chainingTooltip = getChainingTooltip();
            Platform.INSTANCE.renderTooltip(
                graphics,
                List.of(HelpClientTooltipComponent.createAlwaysDisplayed(chainingTooltip)),
                x,
                y
            );
            return;
        }
        super.renderTooltip(graphics, x, y);
    }

    @Override
    protected ResourceLocation getTexture() {
        return tier == CableTiers.ELITE ? AbstractAdvancedFilterScreen.getTexture(tier) : SCROLLABLE_TEXTURE;
    }

    @Override
    public void nameChanged(final Component name) {
        titleMarquee.setText(name);
        if (nameField != null) {
            nameField.setValue(name.getString());
        }
        if (editButton != null) {
            editButton.setX(getEditButtonX());
        }
    }

    @Override
    public void lockedChanged(final boolean locked) {
        if (lockModeSideButtonWidget == null) {
            return;
        }
        if (locked) {
            lockModeSideButtonWidget.setWarning(CURRENTLY_LOCKED);
            return;
        }
        lockModeSideButtonWidget.setWarning(null);
    }

    @Override
    public boolean canDisplayOutput(final ItemStack stack) {
        return getMenu().containsPattern(stack);
    }
}
