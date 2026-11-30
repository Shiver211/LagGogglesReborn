package com.shiver.laggoggles.client.gui;

import com.shiver.laggoggles.client.ClientConfig;
import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.profiler.ScanType;
import com.shiver.laggoggles.util.Calculations;
import com.shiver.laggoggles.util.ColorBlindMode;
import com.shiver.laggoggles.util.Graphical;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One index per result; only nearby chunks and matching live entities reach the renderer. */
public class LagOverlayGui {
    private static final int RADIUS = 192;
    private static final double RANGE_SQ = RADIUS * RADIUS;
    private static final int LABEL_BACKGROUND_ALPHA = 0xB0000000;
    private static final OverlayRenderer RENDERER = new OverlayRenderer();
    private static LagOverlayGui instance;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final ProfileResult result;
    private final boolean worldScan;
    private final Map<Integer, DimensionRows> byDimension = new HashMap<>();
    private final Map<UUID, EntityMark> activeEntities = new HashMap<>();
    private final List<BlockMark> activeBlocks = new ArrayList<>();
    private final List<ChunkMark> activeChunks = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();
    private final Label hoveredLabel = new Label();
    private final float[] projected = new float[2];

    private WorldClient world;
    private DimensionRows rows;
    private BlockPos lastCenter;
    private int lastGradient;
    private ColorBlindMode lastPalette;
    private boolean showing;
    private boolean newLabels;
    private int labelCount;

    public static void create(ProfileResult result) {
        destroy();
        if (result.getType() == ScanType.EMPTY) {
            return;
        }
        instance = new LagOverlayGui(result);
    }

    public static void destroy() {
        hide();
        instance = null;
    }

    public static void show() {
        if (instance != null && !instance.showing) {
            instance.showing = true;
            MinecraftForge.EVENT_BUS.register(instance);
        }
    }

    public static void show(ProfileResult result) {
        if (result == null || result.getType() == ScanType.EMPTY) {
            return;
        }
        if (instance == null || instance.result != result) {
            create(result);
        }
        show();
    }

    public static void hide() {
        if (isShowing()) {
            instance.showing = false;
            MinecraftForge.EVENT_BUS.unregister(instance);
            instance.newLabels = false;
            instance.setWorld(null);
        }
    }

    public static boolean isShowing() {
        return instance != null && instance.showing;
    }

    private LagOverlayGui(ProfileResult result) {
        this.result = result;
        worldScan = result.getType() == ScanType.WORLD;
        for (ObjectData data : result.getData()) {
            switch (data.type) {
                case BLOCK:
                case TILE_ENTITY:
                case GUI_BLOCK:
                    if (worldScan == (data.type == ObjectData.Type.GUI_BLOCK)) {
                        break;
                    }
                    BlockPos pos = new BlockPos(
                            data.<Integer>getValue(ObjectData.Entry.BLOCK_POS_X),
                            data.<Integer>getValue(ObjectData.Entry.BLOCK_POS_Y),
                            data.<Integer>getValue(ObjectData.Entry.BLOCK_POS_Z));
                    dimension(data).blocks
                            .computeIfAbsent(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4), k -> new HashMap<>())
                            .merge(pos, data.getValue(ObjectData.Entry.NANOS), Long::sum);
                    break;
                case ENTITY:
                case GUI_ENTITY:
                    if (worldScan == (data.type == ObjectData.Type.GUI_ENTITY)) {
                        break;
                    }
                    dimension(data).entities.merge(
                            data.getValue(ObjectData.Entry.ENTITY_UUID),
                            data.getValue(ObjectData.Entry.NANOS),
                            Long::sum);
                    break;
                default:
                    break;
            }
        }
    }

    private DimensionRows dimension(ObjectData data) {
        return byDimension.computeIfAbsent(data.getValue(ObjectData.Entry.WORLD_ID), key -> new DimensionRows());
    }

    private void setWorld(WorldClient next) {
        if (world == next) {
            return;
        }
        world = next;
        rows = world == null ? null : byDimension.get(world.provider.getDimension());
        lastCenter = null;
        activeBlocks.clear();
        activeChunks.clear();
        activeEntities.clear();
        // Rebind on first display, after a hide, or on a world change; then track arrivals by event.
        if (rows != null && !rows.entities.isEmpty()) {
            for (Entity entity : world.loadedEntityList) {
                track(entity);
            }
        }
    }

    private void track(Entity entity) {
        UUID id = entity.getPersistentID();
        Long nanos = rows.entities.get(id);
        if (nanos != null && entity != mc.player) {
            activeEntities.put(id, new EntityMark(entity, nanos));
        }
    }

    @SubscribeEvent
    public void entityJoined(EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote
                && mc.isCallingFromMinecraftThread()
                && world == event.getWorld()
                && rows != null) {
            track(event.getEntity());
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (!showing || event.phase != TickEvent.Phase.END) {
            return;
        }
        setWorld(mc.world);
        if (world != null && !activeEntities.isEmpty()) {
            activeEntities.values().removeIf(mark -> world.getEntityByID(mark.entity.getEntityId()) != mark.entity);
        }
    }

    private void collectNearby(BlockPos center) {
        activeBlocks.clear();
        activeChunks.clear();
        if (rows == null || rows.blocks.isEmpty()) {
            return;
        }
        int radius = RADIUS + 6; // A small margin allows reusing the same set within four blocks.
        for (int x = (center.getX() - radius) >> 4; x <= (center.getX() + radius) >> 4; x++) {
            for (int z = (center.getZ() - radius) >> 4; z <= (center.getZ() + radius) >> 4; z++) {
                Map<BlockPos, Long> blockRows = rows.blocks.get(ChunkPos.asLong(x, z));
                if (blockRows == null) {
                    continue;
                }
                double totalHeat = 0;
                for (Map.Entry<BlockPos, Long> entry : blockRows.entrySet()) {
                    if (center.distanceSq(entry.getKey()) > radius * radius) {
                        continue;
                    }
                    BlockMark mark = new BlockMark(entry.getKey(), entry.getValue());
                    activeBlocks.add(mark);
                    totalHeat += mark.heat;
                }
                if (worldScan && totalHeat > 0) {
                    activeChunks.add(new ChunkMark(x << 4, z << 4, tint(totalHeat / 10)));
                }
            }
        }
    }

    @SubscribeEvent
    public void drawWorld(RenderWorldLastEvent event) {
        newLabels = false;
        labelCount = 0;
        hoveredLabel.background = 0;
        Entity view = mc.getRenderViewEntity();
        if (!showing || view == null) {
            return;
        }
        setWorld(mc.world);
        if (rows == null) {
            return;
        }

        float partialTicks = event.getPartialTicks();
        double x = interpolate(view.lastTickPosX, view.posX, partialTicks);
        double y = interpolate(view.lastTickPosY, view.posY, partialTicks);
        double z = interpolate(view.lastTickPosZ, view.posZ, partialTicks);
        BlockPos center = new BlockPos(x, y, z);

        int gradient = worldScan
                ? ClientConfig.GRADIENT_MAXED_OUT_AT_MICROSECONDS
                : ClientConfig.GRADIENT_MAXED_OUT_AT_NANOSECONDS_FPS;
        boolean colorsChanged = gradient != lastGradient || ClientConfig.COLORS != lastPalette;
        if (colorsChanged) {
            lastGradient = gradient;
            lastPalette = ClientConfig.COLORS;
            for (EntityMark mark : activeEntities.values()) {
                mark.rgb = tint(heat(mark.nanos));
            }
        }
        if (colorsChanged || lastCenter == null || center.distanceSq(lastCenter) >= 16) {
            lastCenter = center;
            collectNearby(center);
        }
        if (activeBlocks.isEmpty() && activeEntities.isEmpty()) {
            return;
        }

        RENDERER.beginFrame();
        boolean drawGeometry = RENDERER.hasGeometryPath();
        float flash = (float) (0.5625 + 0.4375 * Math.sin(System.nanoTime() * 1e-9 * 2.0));
        RayTraceResult hit = mc.objectMouseOver;
        BlockPos hitPos = hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK ? hit.getBlockPos() : null;
        Entity hitEntity = hit != null && hit.typeOfHit == RayTraceResult.Type.ENTITY ? hit.entityHit : null;

        for (BlockMark mark : activeBlocks) {
            double dx = mark.pos.getX() - x;
            double dy = mark.pos.getY() - y;
            double dz = mark.pos.getZ() - z;
            if (!inRange(dx, dy, dz)) {
                continue;
            }
            if (drawGeometry && mark.heat > 1) {
                RENDERER.triangles.box(dx, dy, dz, mark.rgb, Math.min(mark.heat / 100f, flash));
            }
            label(dx + 0.5, dy + 0.5, dz + 0.5, mark.text, mark.rgb, mark.pos.equals(hitPos));
        }

        if (drawGeometry) {
            for (ChunkMark mark : activeChunks) {
                double dx = mark.x - x;
                double dz = mark.z - z;
                RENDERER.triangles.quad(
                        dx, 80, dz,
                        dx + 16, 80, dz,
                        dx + 16, 80, dz + 16,
                        dx, 80, dz + 16,
                        mark.rgb, 0.4f);
            }
        }

        for (EntityMark mark : activeEntities.values()) {
            Entity mob = mark.entity;
            if (mob == mc.player) {
                continue;
            }
            double dx = interpolate(mob.lastTickPosX, mob.posX, partialTicks) - x;
            double dy = interpolate(mob.lastTickPosY, mob.posY, partialTicks) - y;
            double dz = interpolate(mob.lastTickPosZ, mob.posZ, partialTicks) - z;
            if (!inRange(dx, dy, dz)) {
                continue;
            }
            float height = Math.max(2.3f, mob.height + 0.3f);
            if (drawGeometry) {
                RENDERER.lines.point(dx, dy, dz, mark.rgb, 0.6f);
                RENDERER.lines.point(dx, dy + height, dz, mark.rgb, 0.6f);
            }
            String text = mob.isDead ? mark.text + " (" + mob.getName() + ')' : mark.text;
            label(dx, dy + height, dz, text, mark.rgb, mob == hitEntity);
        }

        if (drawGeometry) {
            RENDERER.draw();
        }
        newLabels = true;
    }

    private static boolean inRange(double x, double y, double z) {
        return x * x + y * y + z * z <= RANGE_SQ;
    }

    private static double interpolate(double previous, double current, float part) {
        return previous + (current - previous) * part;
    }

    private void label(double x, double y, double z, String text, int rgb, boolean hovered) {
        if (!RENDERER.project(x, y, z, projected)) {
            return;
        }
        Label label;
        if (hovered) {
            label = hoveredLabel;
        } else {
            if (labelCount == labels.size()) {
                labels.add(new Label());
            }
            label = labels.get(labelCount++);
        }
        label.x = projected[0];
        label.y = projected[1];
        label.text = text;
        label.background = hovered ? LABEL_BACKGROUND_ALPHA | rgb : 0;
    }

    @SubscribeEvent
    public void drawHud(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL || !showing || mc.world == null) {
            return;
        }
        int width = event.getResolution().getScaledWidth();
        int height = event.getResolution().getScaledHeight();
        FontRenderer font = mc.fontRenderer;
        try (HudDrawState ignored = new HudDrawState()) {
            if (newLabels) {
                for (int i = 0; i < labelCount; i++) {
                    labels.get(i).draw(font, width, height);
                }
                if (hoveredLabel.background != 0) {
                    hoveredLabel.draw(font, width, height);
                }
                newLabels = false;
            }
            String title = I18n.format(worldScan ? "laggoggles.overlay.world" : "laggoggles.overlay.fps");
            if (!RENDERER.hasGeometryPath()) {
                title = I18n.format("laggoggles.overlay.labels_only", title);
            }
            font.drawStringWithShadow(title, (width - font.getStringWidth(title)) / 2f, QuickText.nextRowY(font), 0xFFFFFF);
        }
    }

    private float heat(long nanos) {
        return (float) (worldScan ? Calculations.heat(nanos, result) : Calculations.heatNF(nanos, result));
    }

    private String time(long nanos) {
        return worldScan
                ? Calculations.muPerTickString(nanos, result)
                : Calculations.NFString(nanos, result.getTotalFrames());
    }

    private static int tint(double heat) {
        return Graphical.RGBtoInt(Graphical.heatToColor(MathHelper.clamp(heat, 0, 100)));
    }

    private static final class DimensionRows {
        final Map<Long, Map<BlockPos, Long>> blocks = new HashMap<>();
        final Map<UUID, Long> entities = new HashMap<>();
    }

    private final class BlockMark {
        final BlockPos pos;
        final float heat;
        final int rgb;
        final String text;

        BlockMark(BlockPos pos, long nanos) {
            this.pos = pos;
            this.heat = heat(nanos);
            this.rgb = tint(heat);
            this.text = time(nanos);
        }
    }

    private final class EntityMark {
        final Entity entity;
        final long nanos;
        final String text;
        int rgb;

        EntityMark(Entity entity, long nanos) {
            this.entity = entity;
            this.nanos = nanos;
            this.text = time(nanos);
            this.rgb = tint(heat(nanos));
        }
    }

    private static final class ChunkMark {
        final int x;
        final int z;
        final int rgb;

        ChunkMark(int x, int z, int rgb) {
            this.x = x;
            this.z = z;
            this.rgb = rgb;
        }
    }

    private static final class Label {
        float x;
        float y;
        int background;
        String text;

        void draw(FontRenderer font, int width, int height) {
            int textWidth = font.getStringWidth(text);
            int left = Math.round(width * x) - textWidth / 2;
            int top = Math.round(height * y) - font.FONT_HEIGHT / 2;
            if (background == 0) {
                font.drawStringWithShadow(text, left, top, 0xDDDDDD);
            } else {
                Gui.drawRect(left - 1, top - 1, left + textWidth + 1, top + font.FONT_HEIGHT, background);
                font.drawString(text, left, top, 0x101010);
            }
        }
    }
}
