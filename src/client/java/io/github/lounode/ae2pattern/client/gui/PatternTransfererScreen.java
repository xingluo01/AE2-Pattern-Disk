package io.github.lounode.ae2pattern.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import guideme.PageAnchor;

import appeng.api.config.ActionItems;
import appeng.api.orientation.BlockOrientation;
import appeng.api.orientation.RelativeSide;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.client.gui.Icon;
import appeng.client.gui.implementations.UpgradeableScreen;
import appeng.client.gui.style.BackgroundGenerator;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.style.StyleManager;
import appeng.client.gui.widgets.ActionButton;
import appeng.menu.SlotSemantics;

import io.github.lounode.ae2pattern.common.menu.PatternTransfererMenu;
import io.github.lounode.ae2pattern.common.pattern.TransferDirection;
import io.github.lounode.ae2pattern.common.pattern.TransferMode;

/**
 * Client screen for the pattern transferer. Layout is driven by the ScreenStyle JSON
 * ({@code assets/ae2/screens/ae2_pattern_disk/pattern_transferer.json}), loaded through AE2's {@link StyleManager}.
 */
public class PatternTransfererScreen extends UpgradeableScreen<PatternTransfererMenu> {

    private static final ResourceLocation LOCAL_STATES = ResourceLocation
            .parse("ae2_pattern_disk:textures/guis/states.png");

    // 子模式三态图标 states.png (0,128,48,16)：转存 / 复制 / 导入（前两项按实测交换引用）
    private static final Blitter MODE_COPY = blitter(LOCAL_STATES, 16, 128);
    private static final Blitter MODE_TRANSFER = blitter(LOCAL_STATES, 0, 128);
    private static final Blitter MODE_IMPORT = blitter(LOCAL_STATES, 32, 128);

    // 模式下拉按钮底板（与样板磁盘编码终端同款，取自本模组 states.png）
    private static final Blitter BG_MODE_NORMAL = Blitter.texture(LOCAL_STATES).src(208, 224, 18, 20);
    private static final Blitter BG_MODE_HOVER = Blitter.texture(LOCAL_STATES).src(226, 224, 18, 20);

    // 方向按钮两侧的参照图：左=空白样板，右=样板磁盘底图（均为 16×16 贴图，UV 必须按 16 而不是 256 计算）
    private static final Blitter REF_BLANK_PATTERN = Blitter
            .texture(ResourceLocation.parse("ae2:textures/item/blank_pattern.png"), 16, 16)
            .src(0, 0, 16, 16);
    private static final Blitter REF_PATTERN_DISK = Blitter
            .texture(ResourceLocation.parse("ae2_pattern_disk:textures/item/pattern_disk_base.png"), 16, 16)
            .src(0, 0, 16, 16);

    // 输出配置面按钮的三态底板，与样板编码模式下拉列表用的是同一组（常态 / 选中 / 光标悬停按下）
    private static final Blitter FACE_BG_NORMAL = aeStates(176, 128, 18, 20);
    private static final Blitter FACE_BG_SELECTED = aeStates(194, 128, 18, 20);
    private static final Blitter FACE_BG_HOVER = aeStates(212, 128, 18, 19);

    // 九宫格布局（数字键盘）：2=顶面，4=左面，5=正面，6=右面，7=背面，8=下面。
    // 左右按“站在正面看机器”的视角映射，所以按钮左面对应机器自身的 RIGHT 侧。
    private enum FaceSlot {
        TOP(RelativeSide.TOP, "top"),
        LEFT(RelativeSide.RIGHT, "left"),
        FRONT(RelativeSide.FRONT, "front"),
        RIGHT(RelativeSide.LEFT, "right"),
        BACK(RelativeSide.BACK, "back"),
        BOTTOM(RelativeSide.BOTTOM, "bottom");

        final RelativeSide relativeSide;
        final String tooltipKey;

        FaceSlot(RelativeSide relativeSide, String tooltipKey) {
            this.relativeSide = relativeSide;
            this.tooltipKey = tooltipKey;
        }
    }

    private static final FaceSlot[][] FACE_GRID = {
            { null, FaceSlot.TOP, null },
            { FaceSlot.LEFT, FaceSlot.FRONT, FaceSlot.RIGHT },
            { FaceSlot.BACK, FaceSlot.BOTTOM, null }
    };
    private static final int FACE_BUTTON_W = 18;
    private static final int FACE_BUTTON_H = 20;
    private static final int FACE_GAP = 2;
    private static final int FACE_PADDING = 3;
    private static final int FACE_PANEL_GAP = 5;
    private static final int FACE_GRID_W = 3 * FACE_BUTTON_W + 2 * FACE_GAP;
    private static final int FACE_GRID_H = 3 * FACE_BUTTON_H + 2 * FACE_GAP;
    private static final int FACE_PANEL_W = FACE_GRID_W + 2 * FACE_PADDING;
    private static final int FACE_PANEL_H = FACE_GRID_H + 2 * FACE_PADDING + 2;

    private final StatesToggleButton directionButton;
    private final ModeDropdownButton modeButton;
    private final ActionButton faceConfigButton;

    /** 面配置按钮面板是否展开；只由左侧工具栏那枚设置钮切换，点面按钮不会关。 */
    private boolean facePanelOpen;

    public PatternTransfererScreen(PatternTransfererMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, StyleManager.loadStyleDoc("/screens/ae2_pattern_disk/pattern_transferer.json"));

        // 升级槽改用本模组的滚动升级面板：4 个升级槽、同时显示 3 槽；AE2 原生 upgrades 面板在 JSON 里移出屏外。
        var upgradesPanel = new PatternDiskUpgradesPanel(
                new ArrayList<>(menu.getSlots(SlotSemantics.UPGRADE)),
                menu::getUpgrades,
                widgets);
        widgets.add("scrollingUpgrades", upgradesPanel);

        // 方向按钮与 ME IO 端口同款：直接引用 AE2 的 states.png 图标与工具栏底板
        this.directionButton = new StatesToggleButton(Icon.ARROW_RIGHT.getBlitter(), Icon.ARROW_LEFT.getBlitter(),
                on -> menu.setTransferDirection(on ? TransferDirection.IMPORT : TransferDirection.EXPORT));
        this.directionButton.setBackground(Icon.TOOLBAR_BUTTON_BACKGROUND.getBlitter(),
                Icon.TOOLBAR_BUTTON_BACKGROUND_HOVER.getBlitter());
        this.directionButton.setTooltipOn(List.of(
                Component.translatable("gui.ae2_pattern_disk.transferer.direction_import"),
                Component.translatable("gui.ae2_pattern_disk.transferer.direction_import_desc")));
        this.directionButton.setTooltipOff(List.of(
                Component.translatable("gui.ae2_pattern_disk.transferer.direction_export"),
                Component.translatable("gui.ae2_pattern_disk.transferer.direction_export_desc")));
        // 与 ME IO 端口同款：大按钮摆在主界面中间（JSON 里的 directionMode 控件），两侧画参照纹理
        widgets.add("directionMode", this.directionButton);

        // 三个子模式改用样板磁盘编码终端的模式切换按钮（下拉列表）
        this.modeButton = new ModeDropdownButton(this::currentModeIcon, this::modeChoices);
        this.modeButton.setBackground(BG_MODE_NORMAL, BG_MODE_HOVER);
        addToLeftToolbar(this.modeButton);

        // 输出配置开关直接使用 AE 的终端设置按钮；打开它时收起模式下拉，两者不互相遮盖
        this.faceConfigButton = new ActionButton(ActionItems.TERMINAL_SETTINGS, btn -> {
            if (!this.facePanelOpen) {
                this.modeButton.closeMenu();
            }
            this.facePanelOpen = !this.facePanelOpen;
        });
        this.faceConfigButton.setMessage(Component.translatable("gui.ae2_pattern_disk.transferer.face_config"));
        addToLeftToolbar(this.faceConfigButton);

        refreshButtons();
    }

    private static Blitter blitter(ResourceLocation texture, int x, int y) {
        return Blitter.texture(texture).src(x, y, 16, 16);
    }

    private static Blitter aeStates(int x, int y, int width, int height) {
        return Blitter.texture(ResourceLocation.parse("ae2:textures/guis/states.png")).src(x, y, width, height);
    }

    private Blitter currentModeIcon() {
        return switch (menu.getTransferMode()) {
            case COPY -> MODE_COPY;
            case TRANSFER -> MODE_TRANSFER;
            case IMPORT -> MODE_IMPORT;
        };
    }

    private List<ModeDropdownButton.Choice> modeChoices() {
        TransferMode current = menu.getTransferMode();
        return List.of(
                new ModeDropdownButton.Choice(MODE_COPY, modeName(TransferMode.COPY),
                        current == TransferMode.COPY, () -> menu.setTransferMode(TransferMode.COPY),
                        modeTooltip(TransferMode.COPY)),
                new ModeDropdownButton.Choice(MODE_TRANSFER, modeName(TransferMode.TRANSFER),
                        current == TransferMode.TRANSFER, () -> menu.setTransferMode(TransferMode.TRANSFER),
                        modeTooltip(TransferMode.TRANSFER)),
                new ModeDropdownButton.Choice(MODE_IMPORT, modeName(TransferMode.IMPORT),
                        current == TransferMode.IMPORT, () -> menu.setTransferMode(TransferMode.IMPORT),
                        modeTooltip(TransferMode.IMPORT)));
    }

    private static Component modeName(TransferMode mode) {
        return Component.translatable("gui.ae2_pattern_disk.transferer.mode_" + mode.name().toLowerCase(Locale.ROOT));
    }

    private static Component modeDesc(TransferMode mode) {
        return Component.translatable("gui.ae2_pattern_disk.transferer.mode_" + mode.name().toLowerCase(Locale.ROOT) + "_desc");
    }

    private static List<Component> modeTooltip(TransferMode mode) {
        String base = "gui.ae2_pattern_disk.transferer.mode_" + mode.name().toLowerCase(Locale.ROOT);
        return switch (mode) {
            case COPY -> List.of(modeName(mode), modeDesc(mode));
            case TRANSFER -> List.of(modeName(mode), modeDesc(mode),
                    Component.translatable(base + "_desc2"));
            case IMPORT -> List.of(modeName(mode), modeDesc(mode),
                    Component.translatable(base + "_desc2"), Component.translatable(base + "_desc3"));
        };
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        refreshButtons();
    }

    private void refreshButtons() {
        boolean importDirection = menu.getTransferDirection() == TransferDirection.IMPORT;
        this.directionButton.setState(importDirection);
        this.modeButton.visible = importDirection;
        if (!importDirection) {
            this.modeButton.closeMenu();
        }

        TransferMode mode = menu.getTransferMode();
        this.modeButton.setTooltip(modeTooltip(mode));
    }

    @Override
    public void drawBG(GuiGraphics guiGraphics, int offsetX, int offsetY, int mouseX, int mouseY,
            float partialTicks) {
        super.drawBG(guiGraphics, offsetX, offsetY, mouseX, mouseY, partialTicks);
        REF_BLANK_PATTERN.dest(offsetX + 66 - 8, offsetY + 17).zOffset(0).blit(guiGraphics);
        REF_PATTERN_DISK.dest(offsetX + 94 + 8, offsetY + 17).zOffset(0).blit(guiGraphics);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
        if (this.facePanelOpen) {
            drawFacePanel(guiGraphics, mouseX, mouseY);
        }
    }

    private void drawFacePanel(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int panelX = facePanelX();
        int panelY = facePanelY();
        BackgroundGenerator.draw(FACE_PANEL_W, FACE_PANEL_H, guiGraphics, panelX, panelY);
        List<Component> hoveredTooltip = null;
        for (int row = 0; row < FACE_GRID.length; row++) {
            for (int col = 0; col < FACE_GRID[row].length; col++) {
                FaceSlot slot = FACE_GRID[row][col];
                if (slot == null) {
                    continue;
                }
                int x = faceButtonX(col);
                int y = faceButtonY(row);
                boolean hovered = mouseX >= x && mouseX < x + FACE_BUTTON_W
                        && mouseY >= y && mouseY < y + FACE_BUTTON_H;
                int yOffset = hovered ? 1 : 0;
                Direction dir = absoluteFace(slot);
                boolean enabled = menu.isFaceEnabled(dir);
                Blitter bg = hovered ? FACE_BG_HOVER
                        : enabled ? FACE_BG_SELECTED : FACE_BG_NORMAL;
                bg.dest(x, y + yOffset).zOffset(60).blit(guiGraphics);
                ItemStack icon = adjacentBlockIcon(dir);
                if (!icon.isEmpty()) {
                    guiGraphics.renderItem(icon, x + 1, y + 1 + yOffset);
                }

                if (hovered) {
                    hoveredTooltip = List.of(
                            Component.translatable("gui.ae2_pattern_disk.transferer.face_config."
                                    + slot.tooltipKey),
                            Component.translatable(enabled
                                    ? "gui.ae2_pattern_disk.transferer.face_config.enabled"
                                    : "gui.ae2_pattern_disk.transferer.face_config.disabled"));
                }
            }
        }
        if (hoveredTooltip != null) {
            guiGraphics.renderComponentTooltip(font, hoveredTooltip, mouseX, mouseY);
        }
    }

    /** 输出配置面按钮绘制该面对着的相邻方块或 ME 部件；空气或取不到物品时显示为空。 */
    private ItemStack adjacentBlockIcon(Direction direction) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return ItemStack.EMPTY;
        }
        BlockPos pos = menu.getTransferer().getBlockPos().relative(direction);
        if (level.getBlockEntity(pos) instanceof IPartHost partHost) {
            IPart part = partHost.getPart(direction.getOpposite());
            if (part == null) {
                part = partHost.getPart(null);
            }
            if (part != null) {
                IPartItem<?> partItem = part.getPartItem();
                if (partItem != null) {
                    return new ItemStack(partItem.asItem());
                }
            }
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return ItemStack.EMPTY;
        }
        return state.getBlock().asItem().getDefaultInstance();
    }

    private Direction absoluteFace(FaceSlot slot) {
        return BlockOrientation.get(menu.getTransferer().getBlockState()).getSide(slot.relativeSide);
    }

    private int faceButtonX(int col) {
        return facePanelX() + FACE_PADDING + col * (FACE_BUTTON_W + FACE_GAP);
    }

    private int faceButtonY(int row) {
        return facePanelY() + FACE_PADDING + row * (FACE_BUTTON_H + FACE_GAP);
    }

    private int facePanelX() {
        int left = this.faceConfigButton.getX() - FACE_PANEL_GAP - FACE_PANEL_W;
        return left >= 0 ? left : this.faceConfigButton.getX() + this.faceConfigButton.getWidth() + FACE_PANEL_GAP;
    }

    private int facePanelY() {
        return Math.max(0, Math.min(this.faceConfigButton.getY(), height - FACE_PANEL_H));
    }

    private Direction faceAt(double mouseX, double mouseY) {
        for (int row = 0; row < FACE_GRID.length; row++) {
            for (int col = 0; col < FACE_GRID[row].length; col++) {
                FaceSlot slot = FACE_GRID[row][col];
                if (slot == null) {
                    continue;
                }
                int x = faceButtonX(col);
                int y = faceButtonY(row);
                if (mouseX >= x && mouseX < x + FACE_BUTTON_W && mouseY >= y && mouseY < y + FACE_BUTTON_H) {
                    return absoluteFace(slot);
                }
            }
        }
        return null;
    }

    private net.minecraft.client.renderer.Rect2i getFacePanelArea() {
        return new net.minecraft.client.renderer.Rect2i(facePanelX() - 1, facePanelY() - 1,
                FACE_PANEL_W + 2, FACE_PANEL_H + 2);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && this.modeButton.handleMenuClick(mouseX, mouseY)) {
            return true;
        }
        if (this.modeButton.isMenuOpen()) {
            var onButton = this.modeButton.getTooltipArea();
            var onPanel = this.modeButton.getPanelArea();
            if (!onButton.contains((int) mouseX, (int) mouseY) && !onPanel.contains((int) mouseX, (int) mouseY)) {
                this.modeButton.closeMenu();
            }
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && this.facePanelOpen) {
            Direction hit = faceAt(mouseX, mouseY);
            if (hit != null) {
                ButtonSound.playClick();
                menu.toggleFace(hit);
                return true;
            }
            if (getFacePanelArea().contains((int) mouseX, (int) mouseY)) {
                return true;
            }
            // 打开模式下拉前先收起输出配置，两者不同时显示；倒出模式下模式按钮隐藏，
            // 工具栏会把输出配置按钮顶到它的旧位置，此时不能把这次点击当成点了模式按钮。
            if (this.modeButton.visible && this.modeButton.getTooltipArea().contains((int) mouseX, (int) mouseY)) {
                this.facePanelOpen = false;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public List<net.minecraft.client.renderer.Rect2i> getExclusionZones() {
        var zones = super.getExclusionZones();
        this.modeButton.addExclusionZone(zones);
        if (this.facePanelOpen) {
            zones.add(getFacePanelArea());
        }
        return zones;
    }

    @Override
    protected PageAnchor getHelpTopic() {
        return new PageAnchor(
                ResourceLocation.parse("ae2_pattern_disk:items-blocks-machines/pattern_transferer.md"),
                null);
    }
}