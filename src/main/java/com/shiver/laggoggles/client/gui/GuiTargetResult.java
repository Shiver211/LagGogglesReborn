package com.shiver.laggoggles.client.gui;

import com.shiver.laggoggles.client.ClientText;
import com.shiver.laggoggles.client.TargetClient;
import com.shiver.laggoggles.target.TargetReport;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class GuiTargetResult extends GuiScreen {
    private static final int TOP = 34, ROW = 12;
    private final GuiScreen parent;
    private final TargetClient.Session session;
    private final Set<String> expanded = new HashSet<>();
    private final List<Line> lines = new ArrayList<>();
    private int scroll;
    private TargetReport client, server;
    private String error;

    private static class Line {
        final String text, toggle;
        Line(String text, String toggle) { this.text = text; this.toggle = toggle; }
    }

    GuiTargetResult(GuiScreen parent, TargetClient.Session session) {
        this.parent = parent; this.session = session;
    }

    public static boolean showCompleted(GuiScreen screen, TargetClient.Session session, Consumer<GuiScreen> display) {
        if (screen instanceof GuiTargetResult && ((GuiTargetResult) screen).session == session) return true;
        // Do not close a container or discard chat input. Present on returning to the game or profiler.
        if (screen != null && !(screen instanceof GuiProfile)) return false;
        display.accept(new GuiTargetResult(screen, session));
        return true;
    }

    @Override public void initGui() {
        addButton(new GuiButton(0, width / 2 - 48, height - 25, 96, 20, I18n.format("gui.back")));
        rebuild();
    }
    @Override public void updateScreen() {
        if (client != session.client || server != session.server || error != session.serverError) rebuild();
    }
    private void rebuild() {
        client = session.client; server = session.server; error = session.serverError;
        lines.clear();
        side("client", client);
        side("server", server);
        clamp();
    }
    private void side(String side, TargetReport r) {
        line(tr(side), null);
        if (r == null) {
            line("  " + (side.equals("server") && error != null ? ClientText.serverMessage(error) : tr("running")), null);
        } else {
            line("  " + tr("window", decimal(r.elapsed / 1e9), tr("reason." + r.reason)), null);
            stats(side + ".tick", r.tick, false);
            if (side.equals("client")) {
                if (session.measurableRender || r.render.calls != 0) stats("client.render", r.render, true);
                else line("  " + tr("no_renderer"), null);
            }
        }
        line("", null);
    }
    private void stats(String group, TargetReport.Stats s, boolean frame) {
        line("  " + tr(frame ? "render" : "tick") + ": " + tr("totals", s.calls, decimal(s.total / 1e6),
                decimal(s.peak / 1e3)), null);
        String avg = s.periods == 0 ? "-" : decimal(s.total / (1e3 * s.periods));
        line("  " + tr(frame ? "per_frame" : "per_tick", avg, s.periods), null);
        if (s.stacks.isEmpty()) {
            line("  " + tr(s.calls == 0 ? "no_calls" : "no_stack"), null);
            return;
        }
        int index = 0;
        for (Map.Entry<String, Long> e : s.stacks.entrySet()) {
            String id = group + ++index;
            String[] frames = e.getKey().split("\n");
            line((expanded.contains(id) ? "  [-] " : "  [+] ") + tr("hits", e.getValue(), s.samples) + "  " + frames[0], id);
            if (expanded.contains(id)) for (String f : frames) line("      " + f, null);
        }
    }
    private static String decimal(double n) { return String.format(Locale.ROOT, "%.2f", n); }
    private static String tr(String key, Object... args) { return I18n.format("laggoggles.target." + key, args); }
    private void line(String text, String toggle) {
        if (text.isEmpty()) lines.add(new Line("", toggle));
        else for (String row : fontRenderer.listFormattedStringToWidth(text, width - 32)) lines.add(new Line(row, toggle));
    }
    private int visible() { return Math.max(1, (height - 32 - TOP) / ROW); }
    private void clamp() { scroll = Math.max(0, Math.min(scroll, lines.size() - visible())); }

    @Override public void drawScreen(int x, int y, float partial) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, tr("result"), width / 2, 5, 0xffffff);
        drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(session.name, width - 20), width / 2, 18, 0xffdd88);
        for (int i = 0; i < visible() && scroll + i < lines.size(); i++) {
            Line row = lines.get(scroll + i);
            drawString(fontRenderer, row.text, 12, TOP + i * ROW, row.toggle == null ? 0xdddddd : 0x80d8ff);
        }
        if (lines.size() > visible()) {
            int track = visible() * ROW;
            int thumb = Math.max(4, track * visible() / lines.size());
            int y0 = TOP + (track - thumb) * scroll / (lines.size() - visible());
            drawRect(width - 7, TOP, width - 4, TOP + track, 0xff484848);
            drawRect(width - 7, y0, width - 4, y0 + thumb, 0xffbbbbbb);
        }
        super.drawScreen(x, y, partial);
    }
    @Override protected void mouseClicked(int x, int y, int button) throws IOException {
        super.mouseClicked(x, y, button);
        if (button != 0 || x < 12 || x >= width - 12 || y < TOP || y >= TOP + visible() * ROW) return;
        int i = scroll + (y - TOP) / ROW;
        if (i >= lines.size()) return;
        String id = lines.get(i).toggle;
        if (id != null) { if (!expanded.add(id)) expanded.remove(id); rebuild(); }
    }
    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        scroll -= Integer.signum(Mouse.getEventDWheel()) * 3;
        clamp();
    }
    @Override protected void keyTyped(char c, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else if (key == Keyboard.KEY_PRIOR || key == Keyboard.KEY_NEXT) {
            scroll += (key == Keyboard.KEY_PRIOR ? -1 : 1) * visible(); clamp();
        } else super.keyTyped(c, key);
    }
    @Override protected void actionPerformed(GuiButton button) { mc.displayGuiScreen(parent); }
    @Override public boolean doesGuiPauseGame() { return false; }
}
