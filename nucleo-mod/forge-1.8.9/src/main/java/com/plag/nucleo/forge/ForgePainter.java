// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.forge;

import com.plag.nucleo.NucleoPainter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

/** What the shared code needs from the game to draw (Minecraft 1.8.9). */
final class ForgePainter implements NucleoPainter {
    private final int width;
    private final int height;
    private final FontRenderer font = Minecraft.getMinecraft().fontRendererObj;

    ForgePainter(int width, int height) {
        this.width = width;
        this.height = height;
    }

    @Override
    public void rect(int x1, int y1, int x2, int y2, int argb) {
        Gui.drawRect(x1, y1, x2, y2, argb);
    }

    @Override
    public void text(String text, int x, int y, int argb) {
        font.drawStringWithShadow(text, x, y, argb);
    }

    @Override
    public int textWidth(String text) {
        return font.getStringWidth(text);
    }

    @Override
    public boolean image(String path, int x, int y, int w, int h, int u, int v, int srcW, int srcH, int texW,
                         int texH) {
        ResourceLocation location = ForgeIcons.location(path);
        if (!ForgeIcons.exists(location)) {
            return false;
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(location);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Gui.drawScaledCustomSizeModalRect(x, y, u, v, srcW, srcH, w, h, texW, texH);
        return true;
    }

    @Override
    public int width() {
        return width;
    }

    @Override
    public int height() {
        return height;
    }
}
