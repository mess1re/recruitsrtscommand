package me.mss1r.recruitsrtscommand.client.gui.worldmap.command;

import com.mojang.blaze3d.systems.RenderSystem;
import me.mss1r.recruitsrtscommand.api.WorldMapView;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import static me.mss1r.recruitsrtscommand.client.gui.worldmap.command.MapCommandStyle.*;

final class MapCommandWidgets {
    private MapCommandWidgets() {
    }

    static void drawIconButton(GuiGraphics graphics, int x, int y, ResourceLocation icon,
                                boolean selected, boolean enabled, boolean hovered) {
        int bg = !enabled ? BUTTON_DISABLED : selected ? BUTTON_SELECTED : hovered ? BUTTON_HOVERED : BUTTON_BG;
        int outline = selected ? OUTLINE_SELECTED : hovered ? OUTLINE_HOVERED : OUTLINE;
        graphics.fill(x, y, x + BUTTON_SIZE, y + BUTTON_SIZE, bg);
        graphics.renderOutline(x, y, BUTTON_SIZE, BUTTON_SIZE, outline);

        graphics.flush();
        RenderSystem.enableBlend();
        if (!enabled) graphics.setColor(0.65F, 0.65F, 0.65F, 0.7F);
        // The original Recruits formation sprites are 21px wide. Stretching them shifts the ranks.
        int size = "recruits".equals(icon.getNamespace()) ? 21 : BUTTON_SIZE;
        graphics.blit(icon, x, y, 0.0F, 0.0F, size, size, size, size);
        if (!enabled) graphics.setColor(1, 1, 1, 1);
    }

    static void drawTextButton(GuiGraphics graphics, Font font, int x, int y, int width, int height,
                                String label, boolean selected, boolean enabled, boolean hovered) {
        int bg = !enabled ? BUTTON_DISABLED : selected ? BUTTON_SELECTED : hovered ? BUTTON_HOVERED : BUTTON_BG;
        int outline = selected ? OUTLINE_SELECTED : hovered ? OUTLINE_HOVERED : OUTLINE;
        graphics.fill(x, y, x + width, y + height, bg);
        graphics.renderOutline(x, y, width, height, outline);
        graphics.drawCenteredString(font, label, x + width / 2, y + (height - 8) / 2, enabled ? 0xFFFFFF : 0xFF999999);
    }

    static void drawTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY, String text, WorldMapView view) {
        if (text == null || text.isBlank()) return;
        var lines = font.split(Component.literal(text), Math.max(1, Math.min(230, view.screenWidth() - 16)));
        int width = 8;
        for (var line : lines) width = Math.max(width, font.width(line) + 8);
        int height = lines.size() * (font.lineHeight + 1) + 5;
        int x = Math.max(4, Math.min(mouseX + 12, view.screenWidth() - width - 4));
        int y = mouseY + 12 + height <= view.screenHeight() - 4 ? mouseY + 12 : Math.max(4, mouseY - height - 6);
        graphics.fill(x, y, x + width, y + height, 0xD010141B);
        graphics.renderOutline(x, y, width, height, OUTLINE_HOVERED);
        for (var line : lines) {
            graphics.drawString(font, line, x + 4, y + 4, 0xFFFFFF, false);
            y += font.lineHeight + 1;
        }
    }

    static boolean isOver(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
