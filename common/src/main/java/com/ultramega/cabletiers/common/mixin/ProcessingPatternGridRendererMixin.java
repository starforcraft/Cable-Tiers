package com.ultramega.cabletiers.common.mixin;

import com.ultramega.cabletiers.common.autocrafting.sidedinput.SidedInput;
import com.ultramega.cabletiers.common.autocrafting.sidedinput.SidedResourceAmount;

import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.AbstractPatternGridContainerMenu;
import com.refinedmods.refinedstorage.common.support.containermenu.ResourceSlot;

import java.util.Optional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static com.ultramega.cabletiers.common.autocrafting.sidedinput.SidedInputUtil.isProcessingInputSlot;
import static com.ultramega.cabletiers.common.utils.ClientUtils.renderDirectionText;

@Mixin(targets = "com.refinedmods.refinedstorage.common.autocrafting.patterngrid.ProcessingPatternGridRenderer")
public final class ProcessingPatternGridRendererMixin {
    @Shadow(remap = false)
    @Final
    private AbstractPatternGridContainerMenu menu;
    @Shadow(remap = false)
    @Final
    private int topPos;
    @Shadow(remap = false)
    @Final
    private int leftPos;

    @Inject(method = "renderMatrixSlots", at = @At("TAIL"))
    private void renderMatrixSlots(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final boolean input, final CallbackInfo ci) {
        if (!(this.menu instanceof SidedInput sidedInput)) {
            return;
        }

        final Font font = Minecraft.getInstance().font;

        int index = 0;
        for (final ResourceSlot resourceSlot : this.menu.getResourceSlots()) {
            if (resourceSlot.isActive() && isProcessingInputSlot(resourceSlot) && index < sidedInput.cabletiers$getSidedResources().size()) {
                final Optional<SidedResourceAmount> resource = sidedInput.cabletiers$getSidedResources().get(index);
                if (!resourceSlot.isEmpty() && resource.isPresent()) {
                    renderDirectionText(graphics, font, resource.get().inputDirection().orElse(null), resourceSlot.x + this.leftPos, resourceSlot.y + this.topPos);
                }

                index++;
            }
        }
    }
}
