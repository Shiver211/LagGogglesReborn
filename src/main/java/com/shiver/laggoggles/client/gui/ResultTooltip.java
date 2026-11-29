package com.shiver.laggoggles.client.gui;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.ToIntFunction;

final class ResultTooltip {
    private static final int PADDING = 4;
    private static final int CURSOR_GAP = 12;
    private static final int MAX_TEXT_WIDTH = 280;

    final List<String> lines;
    final int x;
    final int y;
    final int width;
    final int height;

    private ResultTooltip(List<String> lines, int x, int y, int width, int height) {
        this.lines = lines;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    static void draw(List<String> text, int mouseX, int mouseY, int screenWidth, int screenHeight, FontRenderer font) {
        int lineHeight = font.FONT_HEIGHT + 1;
        ResultTooltip box = layout(
                text, mouseX, mouseY, screenWidth, screenHeight, lineHeight,
                font::getStringWidth, font::listFormattedStringToWidth);
        if (box == null) {
            return;
        }

        // 绘制顺序由分析页保证，不切换深度或物品光照状态。
        try (HudDrawState ignored = new HudDrawState()) {
            Gui.drawRect(box.x, box.y, box.x + box.width, box.y + box.height, 0xFF555566);
            Gui.drawRect(box.x + 1, box.y + 1, box.x + box.width - 1, box.y + box.height - 1, 0xFF171720);
            int y = box.y + PADDING;
            for (String line : box.lines) {
                font.drawStringWithShadow(line, box.x + PADDING, y, 0xFFFFFFFF);
                y += lineHeight;
            }
        }
    }

    static ResultTooltip layout(List<String> text, int mouseX, int mouseY, int screenWidth, int screenHeight,
            int lineHeight, ToIntFunction<String> measure, BiFunction<String, Integer, List<String>> wrap) {
        int maxWidth = Math.min(MAX_TEXT_WIDTH, screenWidth - 2 * PADDING - 1);
        if (text.isEmpty() || maxWidth < 16 || screenHeight < lineHeight + 2 * PADDING) {
            return null;
        }

        List<String> lines = new ArrayList<>();
        for (String line : text) {
            if (measure.applyAsInt(line) > maxWidth || line.indexOf('\n') >= 0) {
                lines.addAll(wrap.apply(line, maxWidth));
            } else {
                lines.add(line);
            }
        }
        int textWidth = 0;
        for (String line : lines) {
            textWidth = Math.max(textWidth, measure.applyAsInt(line));
        }
        int width = textWidth + 2 * PADDING + 1; // 为文字阴影留一像素。
        int height = lines.size() * lineHeight + 2 * PADDING;

        int x = mouseX + CURSOR_GAP;
        if (x + width > screenWidth) {
            x = mouseX - CURSOR_GAP - width;
        }
        x = Math.max(0, Math.min(x, screenWidth - width));
        int y = Math.max(0, Math.min(mouseY - CURSOR_GAP, screenHeight - height));
        return new ResultTooltip(lines, x, y, width, height);
    }
}
