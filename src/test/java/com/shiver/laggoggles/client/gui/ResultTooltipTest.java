package com.shiver.laggoggles.client.gui;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResultTooltipTest {
    private static final int CHAR_WIDTH = 6;
    private static final int LINE_HEIGHT = 10;
    private static final List<String> ROW = Arrays.asList(
            "Zombie",
            "net.minecraft.entity.monster.EntityZombie",
            "45 us/t (12%)");

    @Test
    void keepsNameClassAndTimingOnSeparateLines() {
        ResultTooltip box = layout(ROW, 0, 0, 400, 240);

        assertEquals(ROW, box.lines);
        assertTrue(box.x > 0);
        assertEquals(0, box.y);
        assertInside(box, 400, 240);
    }

    @Test
    void flipsLeftAndClampsUpAtBottomRight() {
        ResultTooltip box = layout(ROW, 399, 239, 400, 240);

        assertTrue(box.x + box.width < 399);
        assertEquals(240, box.y + box.height);
        assertInside(box, 400, 240);
    }

    @Test
    void wrapsFullClassNameInNarrowWindowWithoutLosingTiming() {
        ResultTooltip box = layout(ROW, 80, 119, 160, 120);

        assertTrue(box.lines.size() > ROW.size());
        assertEquals(ROW.get(0), box.lines.get(0));
        assertEquals(ROW.get(1), String.join("", box.lines.subList(1, box.lines.size() - 1)));
        assertEquals(ROW.get(2), box.lines.get(box.lines.size() - 1));
        assertInside(box, 160, 120);
    }

    @Test
    void wrapsLongClassNameEvenOnWideScreens() {
        String type = "com.example.very.long.package.name.and.more.nested.classes.VeryLongEntityName";
        ResultTooltip box = layout(Arrays.asList(type), 20, 20, 800, 600);

        assertTrue(box.lines.size() > 1);
        assertEquals(type, String.join("", box.lines));
        assertTrue(box.lines.stream().allMatch(line -> line.length() * CHAR_WIDTH <= 280));
    }

    private static ResultTooltip layout(List<String> text, int x, int y, int width, int height) {
        // 固定字宽的测试替身，不启动游戏或 OpenGL。
        return ResultTooltip.layout(
                text, x, y, width, height, LINE_HEIGHT,
                line -> line.length() * CHAR_WIDTH,
                (line, pixels) -> {
                    List<String> wrapped = new ArrayList<>();
                    int charsPerLine = pixels / CHAR_WIDTH;
                    for (int i = 0; i < line.length(); i += charsPerLine) {
                        wrapped.add(line.substring(i, Math.min(i + charsPerLine, line.length())));
                    }
                    return wrapped;
                });
    }

    private static void assertInside(ResultTooltip box, int width, int height) {
        assertTrue(box.x >= 0 && box.x + box.width <= width);
        assertTrue(box.y >= 0 && box.y + box.height <= height);
    }
}
