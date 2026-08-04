package com.github.zworion.client.gui;

import com.github.zworion.chip.menu.ChipEditorMenu;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.network.payload.SaveDraftPayload;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.EnumMap;

/**
 * 芯片编辑器最小客户端界面。
 *
 * <p>该界面当前承担草稿保存链路所需的最小编辑能力：名称、阈值、六面模式和保存按钮。
 * 真正的芯片画布、元件库、连线操作和固化材料展示会在后续 8.x GUI 阶段逐步补齐。</p>
 */
public final class ChipEditorScreen extends AbstractContainerScreen<ChipEditorMenu> {
    /**
     * 当前占位 GUI 宽度。
     */
    private static final int PANEL_WIDTH = 260;

    /**
     * 当前占位 GUI 高度。
     */
    private static final int PANEL_HEIGHT = 210;

    /**
     * 芯片名称输入框最大长度。
     *
     * <p>必须与菜单打开同步和保存 payload 的名称长度保持一致，避免客户端允许输入无法传输的内容。</p>
     */
    private static final int MAX_NAME_LENGTH = 64;

    /**
     * 面板背景色，使用半透明深色保证文字在游戏场景上可读。
     */
    private static final int PANEL_COLOR = 0xCC202124;

    /**
     * 面板边框颜色。
     */
    private static final int BORDER_COLOR = 0xFF5F6368;

    /**
     * 主要文字颜色。
     */
    private static final int TEXT_COLOR = 0xFFE8EAED;

    /**
     * 次级文字颜色。
     */
    private static final int MUTED_TEXT_COLOR = 0xFFBDC1C6;

    /**
     * 草稿状态下的名称输入框。
     *
     * <p>已固化查看界面不会创建该控件；保存草稿时读取其当前文本。</p>
     */
    private EditBox nameEditBox;

    /**
     * 草稿状态下当前编辑的阈值。
     *
     * <p>客户端只做交互限制，服务端仍会在保存 payload 中重新校验 0-15 范围。</p>
     */
    private int draftThreshold;

    /**
     * 草稿状态下当前编辑的六面配置。
     *
     * <p>初始化自服务端同步的快照，玩家点击对应面按钮后循环切换模式。</p>
     */
    private FaceConfig draftFaceConfig;

    /**
     * 六面配置按钮缓存。
     *
     * <p>切换任意面模式后会刷新对应按钮文案，避免重建整个界面。</p>
     */
    private final EnumMap<Direction, Button> faceButtons = new EnumMap<>(Direction.class);

    /**
     * 构造芯片编辑器 Screen。
     *
     * @param menu 菜单实例。
     * @param playerInventory 玩家背包。
     * @param title 服务端提供的标题。
     */
    public ChipEditorScreen(ChipEditorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        imageWidth = PANEL_WIDTH;
        imageHeight = PANEL_HEIGHT;
    }

    /**
     * 初始化界面控件。
     */
    @Override
    protected void init() {
        super.init();
        faceButtons.clear();
        if (menu.status() == ChipStatus.SEALED) {
            addRenderableWidget(Button.builder(
                            Component.translatable("button.chipforge.chip.adjust"),
                            button -> {
                                if (minecraft != null && minecraft.gameMode != null) {
                                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ChipEditorMenu.ADJUST_BUTTON_ID);
                                }
                            }
                    )
                    .bounds(leftPos + imageWidth - 74, topPos + imageHeight - 30, 58, 20)
                    .build());
        } else if (menu.status() == ChipStatus.DRAFT) {
            initDraftControls();
        }
    }

    /**
     * 初始化草稿编辑控件。
     */
    private void initDraftControls() {
        draftThreshold = menu.threshold();
        draftFaceConfig = menu.faceConfig();

        nameEditBox = new EditBox(font, leftPos + 56, topPos + 30, 180, 18, Component.translatable("screen.chipforge.chip.name_input"));
        nameEditBox.setMaxLength(MAX_NAME_LENGTH);
        nameEditBox.setValue(menu.chipName());
        addRenderableWidget(nameEditBox);

        addRenderableWidget(Button.builder(Component.literal("-"), button -> changeThreshold(-1))
                .bounds(leftPos + 56, topPos + 56, 22, 18)
                .build());
        addRenderableWidget(Button.builder(Component.literal("+"), button -> changeThreshold(1))
                .bounds(leftPos + 134, topPos + 56, 22, 18)
                .build());

        int index = 0;
        for (Direction direction : Direction.values()) {
            int x = leftPos + 16 + (index % 2) * 112;
            int y = topPos + 96 + (index / 2) * 22;
            Button faceButton = Button.builder(faceButtonText(direction), button -> cycleFaceMode(direction))
                    .bounds(x, y, 104, 18)
                    .build();
            faceButtons.put(direction, faceButton);
            addRenderableWidget(faceButton);
            index++;
        }

        addRenderableWidget(Button.builder(Component.translatable("button.chipforge.chip.save_draft"), button -> sendSaveDraft())
                .bounds(leftPos + imageWidth - 80, topPos + imageHeight - 28, 64, 20)
                .build());
    }

    /**
     * 调整草稿阈值。
     *
     * @param delta 阈值变化量，通常为 -1 或 +1。
     */
    private void changeThreshold(int delta) {
        draftThreshold = Mth.clamp(draftThreshold + delta, 0, 15);
    }

    /**
     * 循环切换指定物理面的模式。
     *
     * @param direction 要切换的芯片物理面。
     */
    private void cycleFaceMode(Direction direction) {
        FaceMode nextMode = switch (draftFaceConfig.mode(direction)) {
            case DISABLED -> FaceMode.INPUT;
            case INPUT -> FaceMode.OUTPUT;
            case OUTPUT -> FaceMode.DISABLED;
        };
        draftFaceConfig = draftFaceConfig.withMode(direction, nextMode);
        Button button = faceButtons.get(direction);
        if (button != null) {
            button.setMessage(faceButtonText(direction));
        }
    }

    /**
     * 向服务端发送草稿保存请求。
     */
    private void sendSaveDraft() {
        String chipName = nameEditBox == null ? menu.chipName() : nameEditBox.getValue();
        ClientPacketDistributor.sendToServer(new SaveDraftPayload(
                menu.containerId,
                menu.blockPos(),
                chipName,
                draftThreshold,
                draftFaceConfig
        ));
    }

    /**
     * 渲染占位界面和鼠标提示。
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @param partialTick 局部 Tick。
     */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    /**
     * 绘制占位面板背景。
     *
     * @param graphics GUI 绘制上下文。
     * @param partialTick 局部 Tick。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, PANEL_COLOR);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + 1, BORDER_COLOR);
        graphics.fill(leftPos, topPos + imageHeight - 1, leftPos + imageWidth, topPos + imageHeight, BORDER_COLOR);
        graphics.fill(leftPos, topPos, leftPos + 1, topPos + imageHeight, BORDER_COLOR);
        graphics.fill(leftPos + imageWidth - 1, topPos, leftPos + imageWidth, topPos + imageHeight, BORDER_COLOR);
    }

    /**
     * 绘制芯片基础信息。
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 12, 10, TEXT_COLOR, false);
        if (menu.status() == ChipStatus.DRAFT) {
            renderDraftLabels(graphics);
            return;
        }
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.name", menu.chipName()), 12, 32, TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.tier", menu.tier().displayName()), 12, 48, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.status", statusText()), 12, 64, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.threshold", menu.threshold()), 12, 80, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.cure_count", menu.cureCount()), 12, 96, MUTED_TEXT_COLOR, false);
    }

    /**
     * 绘制草稿编辑状态的标签。
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderDraftLabels(GuiGraphics graphics) {
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.name_label"), 12, 35, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.threshold_label"), 12, 61, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.literal(Integer.toString(draftThreshold)), 96, 61, TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.tier", menu.tier().displayName()), 12, 78, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.faces"), 12, 88, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.cure_count", menu.cureCount()), 12, imageHeight - 22, MUTED_TEXT_COLOR, false);
    }

    /**
     * 获取当前状态的显示文本。
     *
     * @return 已本地化的状态文本。
     */
    private Component statusText() {
        return Component.translatable("chipforge.chip.status." + menu.status().serializedName());
    }

    /**
     * 创建单个面的按钮文案。
     *
     * @param direction 芯片物理面。
     * @return 包含方向和当前模式的按钮文案。
     */
    private Component faceButtonText(Direction direction) {
        return Component.translatable(
                "screen.chipforge.chip.face_button",
                Component.translatable("chipforge.chip.face." + direction.getName()),
                Component.translatable("chipforge.chip.face_mode." + draftFaceConfig.mode(direction).serializedName())
        );
    }
}
