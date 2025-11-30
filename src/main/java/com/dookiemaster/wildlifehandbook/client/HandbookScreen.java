package com.dookiemaster.wildlifehandbook.client;

import com.dookiemaster.wildlifehandbook.WildlifeHandbookMod;
import com.dookiemaster.wildlifehandbook.capability.HandbookCapabilityImpl;
import com.dookiemaster.wildlifehandbook.registries.HandbookAttachments;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import net.minecraft.world.level.storage.loot.LootTable;

import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Wildlife Handbook (NeoForge 1.21.1)
 *  - Correct upright/scale entity rendering, blur-safe z ordering
 *  - Filters: All/Unlocked/Locked, A–Z, Hostility (All/Passive/Neutral/Hostile)
 *  - Sort: Dex, Name, Damage, Speed, Hostility, Recent (unlocked-first)
 *  - Locked entries blacked out (no model/stats/drops)
 *  - Shows source (mod) and ALL possible drops when unlocked (no random rolls)
 */
public class HandbookScreen extends Screen {

    private static final int GUI_Z = 400;
    private static final int ENTITY_Z = 600;

    // ---- Layout ----
    private int PADDING = 10;
    private int GRID_COLS = 4;
    private int CELL_W;           // computed
    private int CELL_H;           // computed
    private int GRID_W;           // computed
    private int GRID_H;           // computed
    private int GRID_X, GRID_Y;   // computed
    private int DETAILS_X, DETAILS_Y, DETAILS_W, DETAILS_H;
    private final int ENTRY_H = 16;
    private int MODEL_BOX;

    private int headerH = 42;
    private int lettersH = 2 * 19 + 6;

    // ---- Data ----
    private List<EntityType<?>> allMobs;
    private List<EntityType<?>> filtered;
    private int gridScroll = 0;
    private int visibleRows;
    private final Map<EntityType<?>, Integer> dexIndex = new HashMap<>();
    // Cache: LootTable key -> full set of possible drops (as ItemStacks of size 1)
    private final Map<ResourceKey<LootTable>, List<ItemStack>> lootAllCache = new HashMap<>();

    private enum FilterMode { ALL, UNLOCKED, LOCKED }
    private FilterMode filterMode = FilterMode.ALL;
    private char letterFilter = 0;

    private enum SortMode { DEX, NAME, DAMAGE, SPEED, HOSTILITY, RECENT }
    private SortMode sortMode = SortMode.DEX;

    private enum HostilityFilter { ANY, PASSIVE, NEUTRAL, HOSTILE }
    private HostilityFilter hostilityFilter = HostilityFilter.ANY;

    private EntityType<?> selected;

    // ---- UI ----
    private Button btnAll, btnUnlocked, btnLocked;
    private final List<Button> letterButtons = new ArrayList<>();
    private Button btnPrev, btnNext;
    private Button btnSort, btnHostility;

    public HandbookScreen() { super(Component.literal("Wildlife Handbook")); }

    /** Call this from your client sync handler after updating the attachment. */
    public void onDataChanged() { applyFilters(); }

    // ---------------- Lifecycle ----------------
    @Override
    protected void init() {
        PADDING = Math.max(8, (int)(Math.min(this.width, this.height) * 0.02f));

        GRID_COLS = Math.max(3, Math.min(6, this.width / 200));
        CELL_W = Math.max(140, (this.width / (GRID_COLS + 3)));
        CELL_H = Math.max(68, (this.height / 8));
        GRID_W = GRID_COLS * CELL_W + (GRID_COLS - 1) * 6;

        headerH = 42;
        lettersH = 2 * 19 + 6;

        GRID_X = PADDING;
        GRID_Y = PADDING + headerH + lettersH;

        GRID_H = this.height - GRID_Y - PADDING;
        visibleRows = Math.max(2, GRID_H / (CELL_H + 6));

        DETAILS_X = GRID_X + GRID_W + 24;
        DETAILS_Y = PADDING;
        DETAILS_W = Math.max(260, this.width - DETAILS_X - PADDING);
        DETAILS_H = this.height - PADDING * 2;
        MODEL_BOX = Math.min(DETAILS_W - 20, (int)(DETAILS_H * 0.55f));

        this.allMobs = BuiltInRegistries.ENTITY_TYPE.stream()
                .filter(this::isLivingType)
                .sorted(Comparator.comparing(t -> Objects.requireNonNull(BuiltInRegistries.ENTITY_TYPE.getKey(t)).toString()))
                .collect(Collectors.toList());
        dexIndex.clear();
        for (int i = 0; i < allMobs.size(); i++) dexIndex.put(allMobs.get(i), i + 1);
        this.filtered = new ArrayList<>(allMobs);

        // Filters row
        int x = PADDING;
        int y = PADDING + 2;

        btnAll = Button.builder(Component.literal("All"), b -> { filterMode = FilterMode.ALL; applyFilters(); })
                .pos(x, y).size(40, 20).build();
        btnUnlocked = Button.builder(Component.literal("Unlocked"), b -> { filterMode = FilterMode.UNLOCKED; applyFilters(); })
                .pos(x + 45, y).size(70, 20).build();
        btnLocked = Button.builder(Component.literal("Locked"), b -> { filterMode = FilterMode.LOCKED; applyFilters(); })
                .pos(x + 120, y).size(60, 20).build();
        addRenderableWidget(btnAll);
        addRenderableWidget(btnUnlocked);
        addRenderableWidget(btnLocked);

        // Sort + Hostility filter
        btnSort = Button.builder(Component.literal("Sort: Dex"), b -> {
            sortMode = switch (sortMode) {
                case DEX -> SortMode.NAME;
                case NAME -> SortMode.DAMAGE;
                case DAMAGE -> SortMode.SPEED;
                case SPEED -> SortMode.HOSTILITY;
                case HOSTILITY -> SortMode.RECENT;
                case RECENT -> SortMode.DEX;
            };
            btnSort.setMessage(Component.literal("Sort: " + sortModeName(sortMode)));
            applyFilters();
        }).pos(x + 190, y).size(90, 20).build();
        addRenderableWidget(btnSort);

        btnHostility = Button.builder(Component.literal("Hostility: Any"), b -> {
            hostilityFilter = switch (hostilityFilter) {
                case ANY -> HostilityFilter.PASSIVE;
                case PASSIVE -> HostilityFilter.NEUTRAL;
                case NEUTRAL -> HostilityFilter.HOSTILE;
                case HOSTILE -> HostilityFilter.ANY;
            };
            btnHostility.setMessage(Component.literal("Hostility: " + hostilityFilterName(hostilityFilter)));
            applyFilters();
        }).pos(x + 285, y).size(120, 20).build();
        addRenderableWidget(btnHostility);

        // A–Z
        int lettersPerRow = 13;
        int bx = PADDING;
        int by = y + 24;
        letterButtons.clear();
        for (int i = 0; i < 26; i++) {
            final char letter = (char) ('A' + i);
            Button btn = Button.builder(Component.literal(String.valueOf(letter)), b -> {
                letterFilter = (letterFilter == letter) ? 0 : letter;
                applyFilters();
            }).pos(bx, by).size(18, 18).build();
            addRenderableWidget(btn);
            letterButtons.add(btn);

            bx += 19;
            if ((i + 1) % lettersPerRow == 0) {
                bx = PADDING;
                by += 19;
            }
        }

        // Prev/Next
        btnPrev = Button.builder(Component.literal("<"), b -> selectPrev()).pos(DETAILS_X, DETAILS_Y).size(20, 20).build();
        btnNext = Button.builder(Component.literal(">"), b -> selectNext()).pos(DETAILS_X + 24, DETAILS_Y).size(20, 20).build();
        addRenderableWidget(btnPrev);
        addRenderableWidget(btnNext);

        gridScroll = 0;
        if (!filtered.isEmpty()) selected = filtered.get(0);

        // fresh open -> recompute possible drops lazily
        lootAllCache.clear();

        // ensure the list respects the current client attachment right away
        applyFilters();

        // optional log (remove if you don't have WildlifeHandbookMod.LOGGER)
        try { WildlifeHandbookMod.LOGGER.info("[WildlifeHandbook] Pokédex catalog size: {}", allMobs.size()); } catch (Throwable ignored) {}
    }

    private static String sortModeName(SortMode m) {
        return switch (m) {
            case DEX -> "Dex";
            case NAME -> "Name";
            case DAMAGE -> "Damage";
            case SPEED -> "Speed";
            case HOSTILITY -> "Hostility";
            case RECENT -> "Recent";
        };
    }

    private static String hostilityFilterName(HostilityFilter f) {
        return switch (f) {
            case ANY -> "Any";
            case PASSIVE -> "Passive";
            case NEUTRAL -> "Neutral";
            case HOSTILE -> "Hostile";
        };
    }

    private boolean isLivingType(EntityType<?> type) {
        MobCategory cat = type.getCategory();
        if (cat != MobCategory.MISC) return true;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        try {
            Entity e = type.create(mc.level);
            return e instanceof LivingEntity;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void applyFilters() {
        Minecraft mc = Minecraft.getInstance();
        HandbookCapabilityImpl data = mc.player != null ? mc.player.getData(HandbookAttachments.HANDBOOK.get()) : null;

        // Base filter: All / Unlocked / Locked
        Predicate<EntityType<?>> base;
        if (data == null) {
            base = t -> true;
        } else {
            base = switch (filterMode) {
                case UNLOCKED -> t -> data.isUnlocked(BuiltInRegistries.ENTITY_TYPE.getKey(t));
                case LOCKED   -> t -> !data.isUnlocked(BuiltInRegistries.ENTITY_TYPE.getKey(t));
                default       -> t -> true;
            };
        }

        // A-Z filter
        Predicate<EntityType<?>> letterPred = t -> true;
        if (letterFilter != 0) {
            letterPred = t -> {
                ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(t);
                return id != null && !id.getPath().isEmpty()
                        && Character.toUpperCase(id.getPath().charAt(0)) == letterFilter;
            };
        }

        // Hostility filter
        Predicate<EntityType<?>> hostilityPred = t -> {
            if (hostilityFilter == HostilityFilter.ANY) return true;
            String h = classifyHostility(t);
            return switch (hostilityFilter) {
                case PASSIVE -> h.equals("Passive");
                case NEUTRAL -> h.equals("Neutral");
                case HOSTILE -> h.equals("Hostile");
                default -> true;
            };
        };

        filtered = allMobs.stream().filter(base.and(letterPred).and(hostilityPred)).collect(Collectors.toList());

        // Sorting
        Comparator<EntityType<?>> cmp = comparatorFor(sortMode, data);
        filtered.sort(cmp);

        gridScroll = 0;
        if (!filtered.isEmpty() && !filtered.contains(selected)) selected = filtered.get(0);
    }

    private Comparator<EntityType<?>> comparatorFor(SortMode mode, HandbookCapabilityImpl data) {
        Comparator<EntityType<?>> byDex = Comparator.comparingInt(t -> dexIndex.getOrDefault(t, Integer.MAX_VALUE));
        Comparator<EntityType<?>> byName = Comparator.comparing(t -> t.getDescription().getString(), String.CASE_INSENSITIVE_ORDER);
        Comparator<EntityType<?>> byDamage = Comparator.<EntityType<?>>comparingDouble(this::getDamage).reversed().thenComparing(byDex);
        Comparator<EntityType<?>> bySpeed  = Comparator.<EntityType<?>>comparingDouble(this::getSpeed).reversed().thenComparing(byDex);
        Comparator<EntityType<?>> byHost   = Comparator.<EntityType<?>>comparingInt(t -> hostilityRank(classifyHostility(t))).thenComparing(byName);

        Comparator<EntityType<?>> byRecent = (a, b) -> {
            boolean ua = data != null && data.isUnlocked(BuiltInRegistries.ENTITY_TYPE.getKey(a));
            boolean ub = data != null && data.isUnlocked(BuiltInRegistries.ENTITY_TYPE.getKey(b));
            if (ua != ub) return ua ? -1 : 1;
            long ta = (data == null) ? 0 : getUnlockTimestamp(data, a);
            long tb = (data == null) ? 0 : getUnlockTimestamp(data, b);
            if (ta != tb) return Long.compare(tb, ta);
            return Integer.compare(dexIndex.getOrDefault(a, 0), dexIndex.getOrDefault(b, 0));
        };

        return switch (mode) {
            case DEX -> byDex;
            case NAME -> byName;
            case DAMAGE -> byDamage;
            case SPEED -> bySpeed;
            case HOSTILITY -> byHost;
            case RECENT -> byRecent;
        };
    }

    private int hostilityRank(String h) {
        return switch (h) {
            case "Passive" -> 0;
            case "Neutral" -> 1;
            case "Hostile" -> 2;
            default -> 3;
        };
    }

    private double getDamage(EntityType<?> t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0;
        try {
            Entity e = t.create(mc.level);
            if (e instanceof LivingEntity le) {
                double atk = getAttr(le, Attributes.ATTACK_DAMAGE);
                return Math.max(0, atk);
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    private double getSpeed(EntityType<?> t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0;
        try {
            Entity e = t.create(mc.level);
            if (e instanceof LivingEntity le) {
                double spd = getAttr(le, Attributes.MOVEMENT_SPEED);
                return Math.max(0, spd);
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    private long getUnlockTimestamp(HandbookCapabilityImpl data, EntityType<?> t) {
        try {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(t);
            if (id == null) return 0L;

            for (String mName : new String[]{"getUnlockTime", "getUnlockTimestamp"}) {
                try {
                    Method m = data.getClass().getMethod(mName, ResourceLocation.class);
                    Object out = m.invoke(data, id);
                    if (out instanceof Number n) return n.longValue();
                } catch (NoSuchMethodException ignored) {}
            }
            for (String mName : new String[]{"getUnlockTimes", "getUnlockedTimes", "getUnlockTimestamps"}) {
                try {
                    Method m = data.getClass().getMethod(mName);
                    Object map = m.invoke(data);
                    if (map instanceof Map<?, ?> mapp) {
                        Object v = mapp.get(id);
                        if (v instanceof Number n) return n.longValue();
                    }
                } catch (NoSuchMethodException ignored) {}
            }
        } catch (Throwable ignored) {}
        return 0L;
    }

    private void selectPrev() {
        if (filtered.isEmpty() || selected == null) return;
        int idx = filtered.indexOf(selected);
        if (idx <= 0) idx = filtered.size() - 1; else idx--;
        selected = filtered.get(idx);
        ensureSelectedVisible(idx);
    }

    private void selectNext() {
        if (filtered.isEmpty() || selected == null) return;
        int idx = filtered.indexOf(selected);
        if (idx < 0 || idx >= filtered.size() - 1) idx = 0; else idx++;
        selected = filtered.get(idx);
        ensureSelectedVisible(idx);
    }

    private void ensureSelectedVisible(int filteredIndex) {
        int row = filteredIndex / GRID_COLS;
        if (row < gridScroll) gridScroll = row;
        int maxRows = Math.max(0, (int)Math.ceil(filtered.size() / (double)GRID_COLS) - visibleRows);
        if (row >= gridScroll + visibleRows) gridScroll = Math.min(maxRows, row - visibleRows + 1);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int cellsAcross = GRID_COLS;
        int firstIndex = gridScroll * GRID_COLS;
        int maxCells = visibleRows * GRID_COLS;

        for (int i = 0; i < Math.min(maxCells, filtered.size() - firstIndex); i++) {
            int row = i / cellsAcross;
            int col = i % cellsAcross;
            int cx = GRID_X + col * (CELL_W + 6);
            int cy = GRID_Y + row * (CELL_H + 6);
            if (mouseX >= cx && mouseX <= cx + CELL_W && mouseY >= cy && mouseY <= cy + CELL_H) {
                selected = filtered.get(firstIndex + i);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        double delta = (Math.abs(deltaY) > 0.0) ? deltaY : deltaX;
        int totalRows = (int)Math.ceil(filtered.size() / (double)GRID_COLS);
        int maxRows = Math.max(0, totalRows - visibleRows);
        if (delta < 0) gridScroll = Math.min(maxRows, gridScroll + 1);
        else if (delta > 0) gridScroll = Math.max(0, gridScroll - 1);
        return true;
    }

    // ---------------- Rendering ----------------
    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gfx, mouseX, mouseY, partialTick);

        RenderSystem.disableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        gfx.pose().pushPose();
        gfx.pose().translate(0, 0, GUI_Z);

        var mc = Minecraft.getInstance();
        int unlockedCount = 0;
        if (mc.player != null) {
            var data = mc.player.getData(HandbookAttachments.HANDBOOK.get());
            unlockedCount = data.getUnlockedMobs().size();
        }
        String hdr = "Wildlife Dex — " + unlockedCount + " / " + allMobs.size();
        gfx.drawString(this.font, Component.literal(hdr), PADDING, PADDING - 8, 0xFFFFFF, false);

        drawPanel(gfx, GRID_X - 2, GRID_Y - 2, GRID_W + 4, GRID_H + 4);
        renderGrid(gfx);

        drawPanel(gfx, DETAILS_X - 2, DETAILS_Y + 24, DETAILS_W + 4, DETAILS_H - 24 + 4);
        gfx.drawString(this.font, Component.literal("Entry"), DETAILS_X + 52, DETAILS_Y + 6, 0xFFFFFF, false);

        if (selected != null) {
            drawDetails(gfx, DETAILS_X + 8, DETAILS_Y + 36, selected);
        }

        gfx.pose().popPose();

        super.render(gfx, mouseX, mouseY, partialTick);

        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    private void renderGrid(GuiGraphics gfx) {
        if (filtered.isEmpty()) return;

        int firstIndex = gridScroll * GRID_COLS;
        int total = Math.min(visibleRows * GRID_COLS, filtered.size() - firstIndex);

        for (int i = 0; i < total; i++) {
            int row = i / GRID_COLS;
            int col = i % GRID_COLS;

            int cx = GRID_X + col * (CELL_W + 6);
            int cy = GRID_Y + row * (CELL_H + 6);

            fillRect(gfx, cx, cy, cx + CELL_W, cy + CELL_H, 0x33101010);
            int border = (filtered.get(firstIndex + i) == selected) ? 0xFFCCAA00 : 0x55FFFFFF;
            fillRect(gfx, cx, cy, cx + CELL_W, cy + 1, border);
            fillRect(gfx, cx, cy + CELL_H - 1, cx + CELL_W, cy + CELL_H, 0x55000000);
            fillRect(gfx, cx, cy, cx + 1, cy + CELL_H, border);
            fillRect(gfx, cx + CELL_W - 1, cy, cx + CELL_W, cy + CELL_H, 0x55000000);

            EntityType<?> t = filtered.get(firstIndex + i);
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(t);
            boolean unlocked = isUnlockedClient(id);

            String displayName = unlocked ? t.getDescription().getString() : "???";
            String source = getModSourceName(id);
            gfx.drawString(this.font, Component.literal(displayName), cx + 6, cy + 4 + ENTRY_H, unlocked ? 0xFFFFFF : 0xAAAAAA, false);
            if (unlocked) {
                gfx.drawString(this.font, Component.literal("from " + source).withStyle(ChatFormatting.GRAY),
                        cx + 6, cy + 4 + ENTRY_H + 12, 0xAAAAAA, false);
            }

            int thumbSize = Math.min(48, CELL_H - 18);
            int tbx = cx + CELL_W - thumbSize - 6;
            int tby = cy + CELL_H - thumbSize - 6;
            drawPanel(gfx, tbx - 1, tby - 1, thumbSize + 2, thumbSize + 2);

            if (!unlocked) {
                fillRect(gfx, cx, cy, cx + CELL_W, cy + CELL_H, 0xEE000000);
                gfx.pose().pushPose();
                gfx.pose().translate(0, 0, ENTITY_Z + 10);
                RenderSystem.disableDepthTest();
                fillRect(gfx, tbx - 1, tby - 1, tbx + thumbSize + 1, tby + thumbSize + 1, 0xFF000000);
                gfx.drawCenteredString(this.font, "???", cx + CELL_W / 2, cy + CELL_H / 2 - 4, 0xFFFFFFFF);
                gfx.pose().popPose();
            } else {
                drawThumb(gfx, t, tbx, tby, thumbSize, true);
            }
        }
    }

    private void drawThumb(GuiGraphics gfx, EntityType<?> type, int x, int y, int size, boolean unlocked) {
        if (!unlocked) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Entity e = type.create(mc.level);
        if (!(e instanceof LivingEntity le)) return;

        final int cx = x + size / 2;
        final int by = y + size - 2;

        float scale = computeGuiScale(size, le.getBbWidth(), le.getBbHeight(), true);
        renderEntityUpright(gfx, cx, by, scale, le);
    }

    private void drawDetails(GuiGraphics gfx, int x, int y, EntityType<?> type) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        boolean unlocked = isUnlockedClient(id);

        Component title = unlocked ? type.getDescription()
                                   : Component.literal("???").withStyle(ChatFormatting.GRAY, ChatFormatting.OBFUSCATED);
        gfx.drawString(this.font, title, x, y, 0xFFFFFF, false);
        String source = getModSourceName(id);
        gfx.drawString(this.font, Component.literal("Source: " + source).withStyle(ChatFormatting.GRAY), x, y + 12, 0xAAAAAA, false);

        int boxX = x;
        int boxY = y + 26;

        int boxSize = Math.min(MODEL_BOX, Math.min(this.width - x - PADDING - 12, this.height - (boxY + PADDING) - 12));
        if (boxSize < 120) boxSize = 120;

        drawPanel(gfx, boxX - 2, boxY - 2, boxSize + 4, boxSize + 4);

        Minecraft mc = Minecraft.getInstance();
        LivingEntity entity = null;
        if (mc.level != null) {
            try {
                Entity e = type.create(mc.level);
                if (e instanceof LivingEntity le) entity = le;
            } catch (Exception ignored) {}
        }

        if (!unlocked) {
            gfx.pose().pushPose();
            gfx.pose().translate(0, 0, ENTITY_Z + 10);
            RenderSystem.disableDepthTest();
            fillRect(gfx, boxX, boxY, boxX + boxSize, boxY + boxSize, 0xEE000000);
            gfx.drawCenteredString(this.font, "???",
                    boxX + boxSize / 2, boxY + boxSize / 2 - 4, 0xFFFFFFFF);
            gfx.pose().popPose();
            return;
        }

        if (entity != null) {
            final int centerX = boxX + boxSize / 2;
            final int baseY   = boxY + boxSize - 10;

            float scale = computeGuiScale(boxSize, entity.getBbWidth(), entity.getBbHeight(), false);
            renderEntityUpright(gfx, centerX, baseY, scale, entity);

            int infoX = boxX + boxSize + 12;
            int infoY = boxY + 4;
            if (infoX + 200 > DETAILS_X + DETAILS_W - 8) {
                infoX = boxX; infoY = boxY + boxSize + 8;
            }

            double hp  = getAttr(entity, Attributes.MAX_HEALTH);
            double atk = getAttr(entity, Attributes.ATTACK_DAMAGE);
            double spd = getAttr(entity, Attributes.MOVEMENT_SPEED);
            String hostility = classifyHostility(type);

            gfx.drawString(this.font, Component.literal("HP: " + pretty(hp)), infoX, infoY, 0xFFFFFF, false); infoY += 12;
            if (atk > 0) { gfx.drawString(this.font, Component.literal("ATK: " + pretty(atk)), infoX, infoY, 0xFFFFFF, false); infoY += 12; }
            if (spd > 0) { gfx.drawString(this.font, Component.literal("SPD: " + pretty(spd)), infoX, infoY, 0xFFFFFF, false); infoY += 12; }
            gfx.drawString(this.font, Component.literal("Hostility: " + hostility), infoX, infoY, 0xFFFFFF, false); infoY += 14;

            // Drops (ALL possible, no RNG)
            gfx.drawString(this.font, Component.literal("Drops (all possible):"), infoX, infoY, 0xFFFFFF, false);
            infoY += 12;

            List<ItemStack> drops = getAllPossibleDrops(type);
            if (drops.isEmpty()) {
                gfx.drawString(this.font, Component.literal("(no known drops)"), infoX, infoY, 0xAAAAAA, false);
            } else {
                final int iconSize = 16;
                final int colGap = 4;
                final int rowGap = 4;
                final int maxPerRow = Math.max(1, (DETAILS_X + DETAILS_W - 8 - infoX) / (iconSize + colGap));
                int col = 0;

                for (ItemStack stack : drops) {
                    gfx.renderItem(stack, infoX + col * (iconSize + colGap), infoY);
                    gfx.renderItemDecorations(this.font, stack, infoX + col * (iconSize + colGap), infoY);
                    col++;
                    if (col >= maxPerRow) { col = 0; infoY += iconSize + rowGap; }
                }
            }
        } else {
            fillRect(gfx, boxX, boxY, boxX + boxSize, boxY + boxSize, 0x22101010);
            gfx.drawCenteredString(this.font, "(no preview)",
                    boxX + boxSize / 2, boxY + boxSize / 2 - 4, 0xFFFFFFFF);
        }
    }

    private static String classifyHostility(EntityType<?> type) {
        MobCategory cat = type.getCategory();
        switch (cat) {
            case MONSTER: return "Hostile";
            case CREATURE:
            case AMBIENT:
            case WATER_AMBIENT:
            case WATER_CREATURE:
            case UNDERGROUND_WATER_CREATURE:
                return "Passive";
            default:
                return "Neutral";
        }
    }

    private static String getModSourceName(ResourceLocation id) {
        String ns = (id != null) ? id.getNamespace() : "minecraft";
        try {
            Class<?> modListCls = Class.forName("net.neoforged.fml.ModList");
            Object modList = modListCls.getMethod("get").invoke(null);
            Object opt = modListCls.getMethod("getModContainerById", String.class).invoke(modList, ns);
            if (opt != null) {
                if ((boolean) opt.getClass().getMethod("isPresent").invoke(opt)) {
                    Object container = opt.getClass().getMethod("get").invoke(opt);
                    Object info = container.getClass().getMethod("getModInfo").invoke(container);
                    Object dn = info.getClass().getMethod("getDisplayName").invoke(info);
                    if (dn != null) return dn.toString();
                }
            }
        } catch (Throwable ignored) {}
        return ns;
    }

    // ---------- DROPS: enumerate ALL referenced items in the loot table (no RNG) ----------
    private List<ItemStack> getAllPossibleDrops(EntityType<?> type) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return Collections.emptyList();

        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) return Collections.emptyList(); // MP client can't read server loot data

        ServerLevel sLevel = server.getLevel(mc.level.dimension());
        if (sLevel == null) return Collections.emptyList();

        Entity created = type.create(sLevel);
        if (!(created instanceof LivingEntity le)) return Collections.emptyList();

        try {
            // Loot table key for this entity/type
            ResourceKey<LootTable> lootKey;
            try {
                lootKey = le.getLootTable();
            } catch (Throwable t) {
                lootKey = type.getDefaultLootTable();
            }
            if (lootKey == null) return Collections.emptyList();

            // Cached?
            List<ItemStack> cached = lootAllCache.get(lootKey);
            if (cached != null) return cached;

            LootTable table = sLevel.getServer().reloadableRegistries().getLootTable(lootKey);
            if (table == null) {
                lootAllCache.put(lootKey, Collections.emptyList());
                return Collections.emptyList();
            }

            // Enumerate items
            Set<Item> items = new LinkedHashSet<>();
            Set<ResourceKey<LootTable>> visited = new HashSet<>();
            visited.add(lootKey);

            collectAllItemsFromTable(table, sLevel, items, visited);

            List<ItemStack> stacks = items.stream()
                    .map(ItemStack::new)
                    .limit(96) // reasonable UI cap
                    .toList();

            lootAllCache.put(lootKey, stacks);
            return stacks;
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }

    /** Reflectively traverse LootTable -> LootPool -> entries (including composites and nested tables) and collect all Item references. */
    private static void collectAllItemsFromTable(LootTable table, ServerLevel level, Set<Item> out, Set<ResourceKey<LootTable>> visited) {
        try {
            // LootTable has a private List<LootPool> "pools"
            for (Object pool : reflectListField(table, "pools")) {
                collectAllItemsFromPool(pool, level, out, visited);
            }
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings("unchecked")
    private static void collectAllItemsFromPool(Object pool, ServerLevel level, Set<Item> out, Set<ResourceKey<LootTable>> visited) {
        if (pool == null) return;
        // LootPool has private List<LootPoolEntryContainer> "entries"
        for (Object entry : reflectListField(pool, "entries")) {
            collectAllItemsFromEntry(entry, level, out, visited);
        }
    }

    /** Handles singleton entries (item, tag, dynamic, empty, nested) and composite entries (group/sequence/alternatives). */
    @SuppressWarnings("unchecked")
    private static void collectAllItemsFromEntry(Object entry, ServerLevel level, Set<Item> out, Set<ResourceKey<LootTable>> visited) {
        if (entry == null) return;
        Class<?> cls = entry.getClass();
        String name = cls.getName();

        try {
            // minecraft:item -> LootItem (field: item or item/holder)
            if (name.endsWith("LootItem")) {
                // try Item field
                Item item = (Item) reflectFirstOfTypes(entry, Item.class);
                if (item != null) { out.add(item); return; }
                // try Holder<Item>
                Object holder = reflectFirstHolderOf(entry, Item.class);
                if (holder instanceof Holder<?> h && h.isBound() && h.value() instanceof Item it) {
                    out.add(it); return;
                }
            }

            // minecraft:tag -> TagEntry (field: TagKey<Item> tag)
            if (name.endsWith("TagEntry")) {
                Object tagObj = reflectFirstOfTypes(entry, TagKey.class);
                if (tagObj instanceof TagKey<?> tag) {
                    // only expand item tags
                    if (Objects.equals(getRegistryKey(tag), Registries.ITEM.location())) {
                        expandTagItems(level, (TagKey<Item>) tag, out);
                    } else {
                        // best-effort: still try expand as item tag
                        try { expandTagItems(level, (TagKey<Item>) tagObj, out); } catch (Throwable ignored) {}
                    }
                    return;
                }
            }

            // minecraft:loot_table -> NestedLootTable (field: ResourceLocation or ResourceKey<LootTable>)
            if (name.endsWith("NestedLootTable")) {
                ResourceKey<LootTable> ref = tryGetLootTableKey(entry);
                if (ref != null && visited.add(ref)) {
                    LootTable nested = level.getServer().reloadableRegistries().getLootTable(ref);
                    if (nested != null) collectAllItemsFromTable(nested, level, out, visited);
                }
                return;
            }

            // minecraft:dynamic -> DynamicLoot (no static list to enumerate reliably) -> ignore
            if (name.endsWith("DynamicLoot")) {
                return;
            }

            // minecraft:empty -> EmptyLootItem -> nothing
            if (name.endsWith("EmptyLootItem")) {
                return;
            }

            // Composite entries: EntryGroup / SequentialEntry / AlternativesEntry (field: List<LootPoolEntryContainer> children)
            boolean handledComposite = false;
            for (Field f : cls.getDeclaredFields()) {
                if (List.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    Object list = f.get(entry);
                    if (list instanceof List<?> l) {
                        for (Object child : l) {
                            if (child != null && child.getClass().getName().contains("loot")) {
                                collectAllItemsFromEntry(child, level, out, visited);
                                handledComposite = true;
                            }
                        }
                    }
                }
            }
            if (handledComposite) return;

            // Fallback: some entries may wrap a single child field
            for (Field f : cls.getDeclaredFields()) {
                f.setAccessible(true);
                Object v = f.get(entry);
                if (v != null && v.getClass().getName().contains("loot") && !Objects.equals(v, entry)) {
                    collectAllItemsFromEntry(v, level, out, visited);
                }
            }
        } catch (Throwable ignored) {
            // best-effort: ignore broken entries
        }
    }

    // ---- Small reflect helpers ----
    private static List<?> reflectListField(Object obj, String field) {
        try {
            Field f = obj.getClass().getDeclaredField(field);
            f.setAccessible(true);
            Object v = f.get(obj);
            if (v instanceof List<?> l) return l;
        } catch (Throwable ignored) {}
        return Collections.emptyList();
    }

    private static Object reflectFirstOfTypes(Object obj, Class<?> type) {
        for (Field f : obj.getClass().getDeclaredFields()) {
            try {
                f.setAccessible(true);
                Object v = f.get(obj);
                if (v != null && type.isInstance(v)) return v;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static Object reflectFirstHolderOf(Object obj, Class<?> heldType) {
        for (Field f : obj.getClass().getDeclaredFields()) {
            try {
                f.setAccessible(true);
                Object v = f.get(obj);
                if (v instanceof Holder<?> h && h.isBound() && heldType.isInstance(h.value())) {
                    return h;
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static ResourceKey<LootTable> tryGetLootTableKey(Object nestedEntry) {
        for (Field f : nestedEntry.getClass().getDeclaredFields()) {
            try {
                f.setAccessible(true);
                Object v = f.get(nestedEntry);
                if (v instanceof ResourceKey<?> rk) {
                    @SuppressWarnings("rawtypes") ResourceKey cast = rk;
                    return cast;
                }
                if (v instanceof ResourceLocation rl) {
                    return ResourceKey.create(Registries.LOOT_TABLE, rl);
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static ResourceLocation getRegistryKey(TagKey<?> tag) {
        try {
            Field f = TagKey.class.getDeclaredField("registry");
            f.setAccessible(true);
            Object rk = f.get(tag);
            if (rk instanceof ResourceKey<?> rkey) return rkey.location();
        } catch (Throwable ignored) {}
        return null;
    }

    private static void expandTagItems(ServerLevel level, TagKey<Item> tag, Set<Item> out) {
        try {
            HolderLookup.RegistryLookup<Item> lookup = level.registryAccess().lookupOrThrow(Registries.ITEM);
            for (Holder<Item> h : lookup.getOrThrow(tag)) {
                if (h.isBound()) out.add(h.value());
            }
        } catch (Throwable ignored) {
            try {
                BuiltInRegistries.ITEM.getTag(tag).ifPresent(stream -> stream.forEach(holder -> {
                    if (holder.isBound()) out.add(holder.value());
                }));
            } catch (Throwable ignored2) {}
        }
    }

    // ---------- rendering helpers ----------
    private static float computeGuiScale(float boxSizePixels, float bbWidth, float bbHeight, boolean isThumb) {
        float w = Math.max(0.6f, bbWidth);
        float h = Math.max(0.6f, bbHeight);
        float maxDim = Math.max(w, h);
        float k = isThumb ? 0.45f : 0.55f;
        float scale = (boxSizePixels * k) / maxDim;
        float min = isThumb ? 6f  : 10f;
        float max = isThumb ? 42f : 70f;
        return Mth.clamp(scale, min, max);
    }

    private static void fillRect(GuiGraphics gfx, int x1, int y1, int x2, int y2, int argb) {
        if ((argb >>> 24) != 0xFF) RenderSystem.enableBlend();
        gfx.fill(x1, y1, x2, y2, argb);
        RenderSystem.disableBlend();
    }

    private void drawPanel(GuiGraphics gfx, int x, int y, int w, int h) {
        fillRect(gfx, x, y, x + w, y + h, 0x33101010);
        fillRect(gfx, x, y, x + w, y + 1, 0x55FFFFFF);
        fillRect(gfx, x, y + h - 1, x + w, y + h, 0x55000000);
        fillRect(gfx, x, y, x + 1, y + h, 0x55FFFFFF);
        fillRect(gfx, x + w - 1, y, x + w, y + h, 0x55000000);
    }

    /** Upright (not upside-down) and depth-safe entity rendering. */
    private static void renderEntityUpright(GuiGraphics gfx, int x, int y, float scale, LivingEntity entity) {
        float prevBody = entity.yBodyRot, prevHead = entity.yHeadRot, prevY = entity.getYRot(), prevX = entity.getXRot();
        entity.yBodyRot = 180f; entity.yHeadRot = 180f; entity.setYRot(180f); entity.setXRot(0f);

        // Fix upside-down in 1.21.1 GUI: rotate Z by π
        Quaternionf pose   = new Quaternionf().rotateZ((float)Math.PI);
        Quaternionf camera = new Quaternionf();

        Matrix4fStack mvs = RenderSystem.getModelViewStack();
        mvs.pushMatrix();
        RenderSystem.applyModelViewMatrix();

        gfx.pose().pushPose();
        gfx.pose().translate(0, 0, ENTITY_Z);

        RenderSystem.clearDepth(1.0D);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        try {
            InventoryScreen.renderEntityInInventory(
                    gfx, x, y, scale,
                    new Vector3f(0, 0, 0.01f),
                    pose, camera, entity
            );
        } catch (Throwable ignore) {
            try {
                var m6 = GuiGraphics.class.getMethod("renderEntity",
                        int.class, int.class, int.class,
                        org.joml.Quaternionf.class, org.joml.Quaternionf.class,
                        net.minecraft.world.entity.LivingEntity.class);
                m6.invoke(gfx, x, y, (int)scale, pose, camera, entity);
            } catch (Throwable ignore2) {
                try {
                    var m4 = GuiGraphics.class.getMethod("renderEntity",
                            int.class, int.class, int.class,
                            net.minecraft.world.entity.LivingEntity.class);
                    m4.invoke(gfx, x, y, (int)scale, entity);
                } catch (Throwable ignored) {}
            }
        } finally {
            RenderSystem.disableDepthTest();
            gfx.pose().popPose();
            mvs.popMatrix();
            RenderSystem.applyModelViewMatrix();

            entity.yBodyRot = prevBody; entity.yHeadRot = prevHead; entity.setYRot(prevY); entity.setXRot(prevX);
        }
    }

    private boolean isUnlockedClient(ResourceLocation id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        HandbookCapabilityImpl cap = mc.player.getData(HandbookAttachments.HANDBOOK.get());
        return cap != null && cap.isUnlocked(id);
    }

    private static double getAttr(LivingEntity e, Holder<Attribute> att) {
        var inst = e.getAttribute(att);
        return (inst != null) ? inst.getBaseValue() : 0.0;
    }

    private static String pretty(double v) {
        if (v == (long) v) return Long.toString((long) v);
        return String.format(Locale.ROOT, "%.2f", v);
    }

    @Override public boolean isPauseScreen() { return false; }
}
