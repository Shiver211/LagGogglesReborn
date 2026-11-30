package com.shiver.laggoggles.client.gui;

import com.shiver.laggoggles.LagGoggles;
import com.shiver.laggoggles.client.ClientProxy;
import com.shiver.laggoggles.client.ClientText;
import com.shiver.laggoggles.client.TargetClient;
import com.shiver.laggoggles.target.TargetBinding;
import com.shiver.laggoggles.client.ServerDataPacketHandler;
import com.shiver.laggoggles.client.gui.buttons.DownloadButton;
import com.shiver.laggoggles.client.gui.buttons.OptionsButton;
import com.shiver.laggoggles.client.gui.buttons.ProfileButton;
import com.shiver.laggoggles.packet.CPacketRequestResult;
import com.shiver.laggoggles.packet.CPacketRequestScan;
import com.shiver.laggoggles.packet.SPacketMessage;
import com.shiver.laggoggles.profiler.ProfileManager;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.profiler.ScanType;
import com.shiver.laggoggles.util.Perms;
import com.shiver.laggoggles.util.RunInClientThread;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextComponentTranslation;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;

public class GuiProfile extends GuiScreen {
    public static String PROFILING_PLAYER;
    public static long PROFILE_END_TIME;
    public static SPacketMessage MESSAGE;
    public static long MESSAGE_END_TIME;

    private static long worldRequestDeadline;
    private static CompletableFuture<ProfileResult> fpsScan;
    private static long fpsSecondsLeft = -1;
    private static final QuickText FPS_HINT = new QuickText(() -> I18n.format("laggoggles.overlay.fps_running", fpsSecondsLeft));
    private static final QuickText WORLD_HINT = new QuickText(() -> I18n.format("laggoggles.overlay.world_running",
            Math.max(0L, worldSecondsLeft(System.currentTimeMillis())), PROFILING_PLAYER));

    private ProfileButton profile;
    private GuiButton toggle;
    private GuiButton analyze;
    private DownloadButton download;
    private boolean expandProfileButton;
    private final TargetBinding locked = TargetClient.crosshair(Minecraft.getMinecraft());
    private GuiButton monitor, targetResult;
    public int seconds = 30;

    public static void open() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player != null && mc.world != null) {
            mc.displayGuiScreen(new GuiProfile());
        }
    }

    public static void update() {
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        if (screen instanceof GuiProfile) {
            ((GuiProfile) screen).refreshButtons();
        }
    }

    public static void onServerReply() {
        worldRequestDeadline = 0;
        updateCountdowns();
        update();
    }

    public static void reset() {
        fpsScan = null;
        fpsSecondsLeft = -1;
        FPS_HINT.hide();
        WORLD_HINT.hide();
        PROFILING_PLAYER = null;
        PROFILE_END_TIME = 0;
        MESSAGE = null;
        MESSAGE_END_TIME = 0;
        worldRequestDeadline = 0;
    }

    public static boolean canStartWorld() {
        return ServerDataPacketHandler.RECEIVED_RESULT
                && ServerDataPacketHandler.PERMISSION.allows(Perms.Permission.START)
                && ServerDataPacketHandler.MAX_SECONDS > 0
                && worldSecondsLeft(System.currentTimeMillis()) < 0;
    }

    static long worldSecondsLeft(long now) {
        if (PROFILING_PLAYER == null || now >= PROFILE_END_TIME) return -1;
        return (PROFILE_END_TIME - now + 999L) / 1000L;
    }

    public static void updateCountdowns() {
        fpsSecondsLeft = ProfileManager.fpsSecondsLeft(System.nanoTime());
        if (fpsSecondsLeft >= 0) FPS_HINT.show();
        else FPS_HINT.hide();
        if (worldSecondsLeft(System.currentTimeMillis()) >= 0) WORLD_HINT.show();
        else WORLD_HINT.hide();
    }

    @Override
    public void initGui() {
        int centerX = width / 2;
        int centerY = height / 2;

        profile = addButton(new ProfileButton(0, centerX - 112, centerY - 43, 200));
        download = addButton(new DownloadButton(this, 3, centerX + 92, centerY - 43));
        toggle = addButton(new GuiButton(4, centerX - 112, centerY - 17, 224, 20, ""));
        analyze = addButton(new GuiButton(
                5, centerX - 112, centerY + 9, 224, 20, I18n.format("laggoggles.profile.analyze")));
        addButton(new OptionsButton(6, centerX - 112, centerY + 35, 224));
        monitor = addButton(new GuiButton(7, centerX - 112, centerY + 61, 158, 20, ""));
        targetResult = addButton(new GuiButton(8, centerX + 49, centerY + 61, 63, 20,
                I18n.format("laggoggles.target.result")));
        refreshButtons();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        int center = height / 2;
        drawCenteredString(
                fontRenderer, I18n.format("laggoggles.profile.title"), width / 2, center - 74, 0xFFFFFF);
        drawCenteredString(
                fontRenderer, I18n.format("laggoggles.profile.duration_hint"), width / 2, center - 59, 0xCCCCCC);
        if (ClientProxy.isWaitingForServer()) {
            drawCenteredString(
                    fontRenderer, I18n.format("laggoggles.profile.checking_server"), width / 2, center + 88, 0xCCCCCC);
        } else if (!ServerDataPacketHandler.RECEIVED_RESULT) {
            drawCenteredString(
                    fontRenderer, I18n.format("laggoggles.profile.client_only"), width / 2, center + 88, 0xCCCCCC);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
        download.drawTooltip(mc, mouseX, mouseY);
    }

    @Override
    public void updateScreen() {
        refreshButtons();
    }

    private void refreshButtons() {
        if (profile == null) {
            return;
        }

        String status = null;
        long worldSeconds = worldSecondsLeft(System.currentTimeMillis());
        if (MESSAGE != null && getSecondsLeftForMessage() >= 0) {
            status = ClientText.serverMessage(MESSAGE.message);
        } else if (fpsSecondsLeft >= 0) {
            status = I18n.format("laggoggles.profile.fps_running", fpsSecondsLeft);
        } else if (worldRequestDeadline > System.currentTimeMillis()) {
            status = I18n.format("laggoggles.profile.sending");
        } else if (worldSeconds >= 0) {
            status = I18n.format("laggoggles.profile.world_running", PROFILING_PLAYER, worldSeconds);
        }

        profile.enabled = status == null;
        if (!profile.enabled) {
            profile.collapse(buttonList);
        }
        profile.displayString = status == null
                ? I18n.format("laggoggles.profile.duration", seconds)
                : fontRenderer.trimStringToWidth(status, 192);
        profile.updateButtons(seconds);

        boolean monitoring = TargetClient.last != null && TargetClient.last.running();
        monitor.enabled = locked != null && !monitoring && !ClientProxy.isWaitingForServer();
        targetResult.enabled = TargetClient.last != null;
        monitor.displayString = fontRenderer.trimStringToWidth(monitoring ? I18n.format("laggoggles.target.running")
                : locked == null ? I18n.format("laggoggles.target.aim")
                : I18n.format("laggoggles.target.start", TargetClient.label(locked)), 150);

        download.enabled = ServerDataPacketHandler.RECEIVED_RESULT
                && ServerDataPacketHandler.PERMISSION.allows(Perms.Permission.GET);

        ProfileResult result = ProfileManager.LAST_PROFILE_RESULT.get();
        analyze.enabled = result != null && result.getType() != ScanType.EMPTY;
        toggle.enabled = analyze.enabled;
        toggle.displayString = I18n.format(
                LagOverlayGui.isShowing() ? "laggoggles.overlay.hide" : "laggoggles.overlay.show");
    }

    private static long timeLeft(long deadline) {
        return (long) Math.ceil((deadline - System.currentTimeMillis()) / 1000.0);
    }

    public static int getSecondsLeftForMessage() {
        return (int) timeLeft(MESSAGE_END_TIME);
    }

    @Override
    public void handleMouseInput() throws IOException {
        int wheel = Mouse.getEventDWheel();
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (profile != null && profile.enabled && wheel != 0 && profile.covers(x, y)) {
            long change = 5L * (Math.abs(wheel) >= 120 ? wheel / 120 : Integer.signum(wheel));
            seconds = (int) Math.min(Integer.MAX_VALUE, Math.max(5L, seconds + change));
            refreshButtons();
        }
        super.handleMouseInput();
    }

    public void startProfile() {
        if (!canStartWorld()) {
            return;
        }
        CPacketRequestScan scan = new CPacketRequestScan();
        scan.length = Math.min(seconds, ServerDataPacketHandler.MAX_SECONDS);
        if (ClientProxy.send(scan)) {
            worldRequestDeadline = System.currentTimeMillis() + 4000;
            LagOverlayGui.hide();
            refreshButtons();
        }
    }

    public void startFpsProfile() {
        if (mc.player == null || mc.world == null || fpsScan != null) {
            return;
        }

        CompletableFuture<ProfileResult> future;
        try {
            future = ProfileManager.startAsync(seconds, ScanType.FPS, mc.player);
        } catch (IllegalArgumentException ex) {
            notice("laggoggles.profile.invalid");
            return;
        } catch (IllegalStateException ex) {
            notice("laggoggles.profile.busy");
            return;
        }

        NetHandlerPlayClient connection = mc.getConnection();
        fpsScan = future;
        LagOverlayGui.hide();
        updateCountdowns();
        mc.displayGuiScreen(null);

        future.whenComplete((result, error) -> new RunInClientThread(() -> {
            if (fpsScan != future) {
                // A disconnected session cannot overwrite the next one.
                return;
            }
            fpsScan = null;
            updateCountdowns();
            if (mc.getConnection() != connection || mc.world == null) {
                return;
            }
            if (error == null) {
                ProfileManager.LAST_PROFILE_RESULT.set(result);
                LagOverlayGui.show(result);
            } else {
                LagGoggles.LOGGER.warn("FPS profiling failed", error);
                notice("laggoggles.profile.failed");
            }
            update();
        }));
    }

    private static void menuNotice(String translationKey) {
        MESSAGE = new SPacketMessage(translationKey);
        MESSAGE_END_TIME = System.currentTimeMillis() + 3000;
        update();
    }

    private static void notice(String translationKey) {
        menuNotice(translationKey);
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player != null) {
            mc.player.sendMessage(new TextComponentTranslation(translationKey));
        }
    }

    @Override
    protected void mouseClicked(int x, int y, int mouseButton) throws IOException {
        super.mouseClicked(x, y, mouseButton);
        // GuiScreen iterates the live button list: changing it here avoids a second action from the same click.
        if (expandProfileButton) {
            expandProfileButton = false;
            profile.expand(buttonList);
            profile.updateButtons(seconds);
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button == profile) {
            expandProfileButton = true;
        } else if (profile.handles(button)) {
            profile.click(button, this, buttonList);
        } else if (button == toggle) {
            if (LagOverlayGui.isShowing()) {
                LagOverlayGui.hide();
            } else {
                LagOverlayGui.show(ProfileManager.LAST_PROFILE_RESULT.get());
            }
            mc.displayGuiScreen(null);
        } else if (button == analyze) {
            ProfileResult result = ProfileManager.LAST_PROFILE_RESULT.get();
            if (result != null) {
                if (result.getType() == ScanType.FPS) {
                    mc.displayGuiScreen(new GuiFPSResults(result));
                } else {
                    mc.displayGuiScreen(new GuiScanResultsWorld(result));
                }
            }
        } else if (button == monitor) {
            if (TargetClient.start(locked, seconds)) mc.displayGuiScreen(null);
            else menuNotice("laggoggles.target.invalid");
        } else if (button == targetResult) {
            mc.displayGuiScreen(new GuiTargetResult(this, TargetClient.last));
        } else if (button == download) {
            ClientProxy.send(new CPacketRequestResult());
        } else if (button.id == 6) {
            mc.displayGuiScreen(new GuiInGameConfig(this));
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
