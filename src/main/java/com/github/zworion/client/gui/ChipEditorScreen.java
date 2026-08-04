package com.github.zworion.client.gui;

import com.github.zworion.chip.menu.ChipEditorMenu;
import com.github.zworion.chip.service.CureMaterialCost;
import com.github.zworion.chip.service.CuringCosts;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.logic.DefaultLogicGraphEngine;
import com.github.zworion.logic.LogicGraphEngine;
import com.github.zworion.logic.model.ElementType;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.network.payload.CureChipPayload;
import com.github.zworion.network.payload.SaveDraftPayload;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * 芯片编辑器最小客户端界面。
 *
 * <p>该界面当前承担草稿保存和固化链路所需的最小编辑能力：名称、阈值、六面模式、保存按钮和固化按钮。
 * 真正的芯片画布、元件库、连线操作和固化材料展示会在后续 8.x GUI 阶段逐步补齐。</p>
 */
public final class ChipEditorScreen extends AbstractContainerScreen<ChipEditorMenu> {
    /**
     * 客户端复杂度计算使用的纯逻辑引擎。
     *
     * <p>该对象只调用不访问世界状态的 complexityOf 方法，用于让 GUI 在草稿图发生变化后立即刷新复杂度显示和材料预估。
     * 服务端保存和固化时仍会重新计算复杂度，不信任客户端同步值。</p>
     */
    private static final LogicGraphEngine LOGIC_ENGINE = new DefaultLogicGraphEngine();

    /**
     * 当前占位 GUI 宽度。
     */
    private static final int PANEL_WIDTH = 520;

    /**
     * 当前占位 GUI 高度。
     */
    private static final int PANEL_HEIGHT = 300;

    /**
     * 顶部基础信息区左侧内边距。
     */
    private static final int CONTENT_LEFT = 12;

    /**
     * 六面状态按钮宽度。
     *
     * <p>按钮需要在 260 像素宽的临时面板内一排展示六个面，因此固定为紧凑尺寸，避免不同语言文本撑破布局。</p>
     */
    private static final int FACE_BUTTON_WIDTH = 34;

    /**
     * 六面状态按钮间距。
     */
    private static final int FACE_BUTTON_GAP = 6;

    /**
     * 左侧元件库起始 X 坐标，使用面板相对坐标。
     */
    private static final int PALETTE_LEFT = 12;

    /**
     * 左侧元件库起始 Y 坐标，使用面板相对坐标。
     */
    private static final int PALETTE_TOP = 126;

    /**
     * 元件库单个按钮宽度。
     */
    private static final int PALETTE_BUTTON_WIDTH = 48;

    /**
     * 元件库单个按钮高度。
     */
    private static final int PALETTE_BUTTON_HEIGHT = 18;

    /**
     * 元件库按钮间距。
     */
    private static final int PALETTE_BUTTON_GAP = 4;

    /**
     * 元件库选中状态边框颜色。
     */
    private static final int SELECTED_ELEMENT_COLOR = 0xFFFFD54F;

    /**
     * 画布元件选中状态的外层边框颜色。
     *
     * <p>该颜色复用偏亮的黄色，和元件库选中态保持一致，便于玩家理解“当前选中对象”的统一语义。</p>
     */
    private static final int SELECTED_CANVAS_ELEMENT_COLOR = 0xFFFFD54F;

    /**
     * 输入引脚区左上角 X 坐标，使用面板相对坐标。
     */
    private static final int INPUT_PIN_LEFT = 126;

    /**
     * 输出引脚区左上角 X 坐标，使用面板相对坐标。
     */
    private static final int OUTPUT_PIN_LEFT = 318;

    /**
     * 引脚区顶部 Y 坐标，使用面板相对坐标。
     */
    private static final int PIN_TOP = 126;

    /**
     * 引脚区宽度。
     */
    private static final int PIN_PANEL_WIDTH = 42;

    /**
     * 引脚行高度。
     */
    private static final int PIN_ROW_HEIGHT = 15;

    /**
     * 引脚行间距。
     */
    private static final int PIN_ROW_GAP = 3;

    /**
     * 引脚节点尺寸。
     */
    private static final int PIN_NODE_SIZE = 6;

    /**
     * 引脚区背景色。
     */
    private static final int PIN_PANEL_COLOR = 0x6615171A;

    /**
     * 未匹配当前引脚区角色的面显示颜色。
     */
    private static final int PIN_INACTIVE_COLOR = 0xFF2B2F33;

    /**
     * 右侧输入信号调试区左上角 X 坐标，使用面板相对坐标。
     *
     * <p>该区域位于输出引脚区右侧，当前只展示随六面配置变化的调试占位值。
     * 后续接入实时输入信号同步时，应保持该固定坐标，避免影响画布和引脚区布局。</p>
     */
    private static final int SIGNAL_DEBUG_LEFT = 376;

    /**
     * 右侧输入信号调试区顶部 Y 坐标，使用面板相对坐标。
     */
    private static final int SIGNAL_DEBUG_TOP = 126;

    /**
     * 右侧输入信号调试区宽度。
     */
    private static final int SIGNAL_DEBUG_WIDTH = 130;

    /**
     * 右侧输入信号调试区单行高度。
     */
    private static final int SIGNAL_DEBUG_ROW_HEIGHT = 15;

    /**
     * 右侧输入信号调试区单行间距。
     */
    private static final int SIGNAL_DEBUG_ROW_GAP = 3;

    /**
     * 右侧输入信号调试区背景色。
     */
    private static final int SIGNAL_DEBUG_PANEL_COLOR = 0x6615171A;

    /**
     * 输入信号调试区数值条背景色。
     */
    private static final int SIGNAL_DEBUG_BAR_BACKGROUND_COLOR = 0xFF2B2F33;

    /**
     * 输入信号调试区数值条前景色。
     */
    private static final int SIGNAL_DEBUG_BAR_COLOR = 0xFF42A5F5;

    /**
     * 底部复杂度显示区左侧 X 坐标，使用面板相对坐标。
     */
    private static final int BOTTOM_COMPLEXITY_LEFT = 128;

    /**
     * 底部复杂度显示区文字 Y 坐标，使用面板相对坐标。
     *
     * <p>该行与底部固化次数和按钮共处同一底栏，必须保持紧凑，避免挤压保存草稿/固化按钮。</p>
     */
    private static final int BOTTOM_COMPLEXITY_TEXT_TOP = 278;

    /**
     * 底部复杂度进度条左侧 X 坐标，使用面板相对坐标。
     */
    private static final int BOTTOM_COMPLEXITY_BAR_LEFT = 242;

    /**
     * 底部复杂度进度条顶部 Y 坐标，使用面板相对坐标。
     */
    private static final int BOTTOM_COMPLEXITY_BAR_TOP = 280;

    /**
     * 底部复杂度进度条宽度。
     */
    private static final int BOTTOM_COMPLEXITY_BAR_WIDTH = 100;

    /**
     * 底部复杂度进度条高度。
     */
    private static final int BOTTOM_COMPLEXITY_BAR_HEIGHT = 6;

    /**
     * 复杂度进度条背景色。
     */
    private static final int COMPLEXITY_BAR_BACKGROUND_COLOR = 0xFF2B2F33;

    /**
     * 复杂度正常范围颜色。
     */
    private static final int COMPLEXITY_NORMAL_COLOR = 0xFF2E7D32;

    /**
     * 复杂度接近上限时的警告颜色。
     */
    private static final int COMPLEXITY_WARNING_COLOR = 0xFFFFB300;

    /**
     * 复杂度超过芯片等级上限时的错误颜色。
     */
    private static final int COMPLEXITY_OVER_LIMIT_COLOR = 0xFFC62828;

    /**
     * 中央画布左上角 X 坐标，使用面板相对坐标。
     */
    private static final int CANVAS_LEFT = 180;

    /**
     * 中央画布左上角 Y 坐标，使用面板相对坐标。
     */
    private static final int CANVAS_TOP = 126;

    /**
     * 画布网格行列数量。
     *
     * <p>需求指定 v0.1.0 编辑器中央区域为 8x8 画布，因此该值参与坐标映射和网格绘制，后续不应随意修改。</p>
     */
    private static final int CANVAS_GRID_SIZE = 8;

    /**
     * 画布单格像素尺寸。
     *
     * <p>16 像素可以容纳短元件名，同时让 8x8 画布在当前 Minecraft GUI 中保持紧凑。</p>
     */
    private static final int CANVAS_CELL_SIZE = 16;

    /**
     * 画布完整像素尺寸。
     */
    private static final int CANVAS_SIZE = CANVAS_GRID_SIZE * CANVAS_CELL_SIZE;

    /**
     * 画布最小缩放百分比。
     *
     * <p>50% 时每个逻辑格为 8 像素，可以在固定 128 像素画布窗口中看到更大范围的逻辑图。</p>
     */
    private static final int MIN_CANVAS_ZOOM_PERCENT = 50;

    /**
     * 画布最大缩放百分比。
     *
     * <p>200% 时每个逻辑格为 32 像素，适合后续进行端口连线和精细选择。</p>
     */
    private static final int MAX_CANVAS_ZOOM_PERCENT = 200;

    /**
     * 滚轮每次缩放的百分比步长。
     */
    private static final int CANVAS_ZOOM_STEP_PERCENT = 25;

    /**
     * 默认画布缩放百分比。
     *
     * <p>100% 对应原始 8x8 画布，每个逻辑格 16 像素，保持与前序 GUI 布局任务一致的初始体验。</p>
     */
    private static final int DEFAULT_CANVAS_ZOOM_PERCENT = 100;

    /**
     * 画布逻辑坐标原点最小值。
     *
     * <p>v0.1.0 的编辑器仍以非负网格坐标作为玩家可理解的画布坐标，空白拖拽平移时不会把可视窗口移到负坐标区域。</p>
     */
    private static final int MIN_CANVAS_ORIGIN = 0;

    /**
     * 画布背景色。
     */
    private static final int CANVAS_BACKGROUND_COLOR = 0xFF15171A;

    /**
     * 画布网格线颜色。
     */
    private static final int CANVAS_GRID_COLOR = 0xFF3C4043;

    /**
     * 画布悬停格颜色。
     */
    private static final int CANVAS_HOVER_COLOR = 0x55FFD54F;

    /**
     * 画布内元件占位块颜色。
     */
    private static final int CANVAS_ELEMENT_COLOR = 0xFF1976D2;

    /**
     * 画布内元件边框颜色。
     */
    private static final int CANVAS_ELEMENT_BORDER_COLOR = 0xFF90CAF9;

    /**
     * 输入面显示颜色。
     */
    private static final int INPUT_FACE_COLOR = 0xFF2E7D32;

    /**
     * 输出面显示颜色。
     */
    private static final int OUTPUT_FACE_COLOR = 0xFFC62828;

    /**
     * 禁用面显示颜色。
     */
    private static final int DISABLED_FACE_COLOR = 0xFF5F6368;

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
     * 打开界面时传入的玩家背包。
     *
     * <p>客户端只用它估算材料是否足够并灰显固化按钮；服务端固化时仍会重新读取真实库存。</p>
     */
    private final Inventory playerInventory;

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
     * 草稿状态下当前编辑的逻辑图。
     *
     * <p>当前最小 GUI 还没有画布操作，因此该字段初始化为菜单同步的图并原样提交。
     * 后续实现元件拖拽和连线后，所有画布编辑都应修改该字段，再由保存/固化 payload 发回服务端。</p>
     */
    private LogicGraph draftGraph;

    /**
     * 当前从左侧元件库中选中的元件类型。
     *
     * <p>该字段只表达客户端编辑意图。当前阶段尚未实现画布放置，后续中央 8x8 画布会读取该值创建 LogicElement。</p>
     */
    private ElementType selectedElementType = ElementType.AND;

    /**
     * 当前画布中被选中的元件 ID。
     *
     * <p>该状态只属于当前客户端 GUI 会话，用于高亮和后续拖拽/删除等操作的目标定位。
     * 保存草稿和固化时不会单独同步该字段，因为选中态不是芯片逻辑图的一部分。</p>
     */
    private String selectedElementId;

    /**
     * 当前正在拖拽的画布元件 ID。
     *
     * <p>该字段只在鼠标左键按下到释放之间有效。拖拽过程会修改 draftGraph 中对应元件的坐标，
     * 但不会修改元件 ID、类型、参数或连线，因此已有连线可以继续指向同一个元件。</p>
     */
    private String draggingElementId;

    /**
     * 当前是否正在通过空白画布区域拖拽平移视图。
     *
     * <p>平移状态和元件拖拽状态互斥：点击已有元件进入元件拖拽，点击空白格进入画布平移。</p>
     */
    private boolean panningCanvas;

    /**
     * 画布可视窗口左上角对应的逻辑 X 坐标。
     *
     * <p>元件自身的 x 坐标不会因为平移改变；该字段只决定当前 8x8 可视窗口显示逻辑图的哪一段。</p>
     */
    private int canvasOriginX;

    /**
     * 画布可视窗口左上角对应的逻辑 Y 坐标。
     *
     * <p>该字段只属于客户端 GUI 会话，不进入芯片 NBT。重新打开编辑器时默认回到原点。</p>
     */
    private int canvasOriginY;

    /**
     * 当前画布缩放百分比。
     *
     * <p>缩放只影响客户端编辑视图中逻辑格到像素的映射，不改变 LogicElement 保存的 x/y 坐标。</p>
     */
    private int canvasZoomPercent = DEFAULT_CANVAS_ZOOM_PERCENT;

    /**
     * 上一次处理空白拖拽平移时的鼠标 X 坐标。
     *
     * <p>空白拖拽按整格移动原点，该字段用于累计不足一格的像素位移，避免轻微鼠标移动造成视图抖动。</p>
     */
    private int lastCanvasPanMouseX;

    /**
     * 上一次处理空白拖拽平移时的鼠标 Y 坐标。
     */
    private int lastCanvasPanMouseY;

    /**
     * 六面配置按钮缓存。
     *
     * <p>切换任意面模式后会刷新对应按钮文案，避免重建整个界面。</p>
     */
    private final EnumMap<Direction, Button> faceButtons = new EnumMap<>(Direction.class);

    /**
     * 元件库按钮缓存。
     *
     * <p>切换选中元件后会刷新按钮 Tooltip 和高亮状态；实际高亮通过 renderElementPaletteSelection 绘制。</p>
     */
    private final EnumMap<ElementType, Button> elementButtons = new EnumMap<>(ElementType.class);

    /**
     * 草稿状态下的固化按钮。
     *
     * <p>按钮状态会根据客户端当前面配置和背包材料动态刷新；最终结果仍以服务端校验为准。</p>
     */
    private Button cureButton;

    /**
     * 构造芯片编辑器 Screen。
     *
     * @param menu 菜单实例。
     * @param playerInventory 玩家背包。
     * @param title 服务端提供的标题。
     */
    public ChipEditorScreen(ChipEditorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.playerInventory = playerInventory;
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
        elementButtons.clear();
        cureButton = null;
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
        draftGraph = menu.graph();

        nameEditBox = new EditBox(font, leftPos + 54, topPos + 28, 310, 18, Component.translatable("screen.chipforge.chip.name_input"));
        nameEditBox.setMaxLength(MAX_NAME_LENGTH);
        nameEditBox.setValue(menu.chipName());
        addRenderableWidget(nameEditBox);

        addRenderableWidget(new ThresholdSlider(leftPos + 54, topPos + 54, 310, 18, draftThreshold));

        int index = 0;
        for (Direction direction : Direction.values()) {
            int x = leftPos + CONTENT_LEFT + index * (FACE_BUTTON_WIDTH + FACE_BUTTON_GAP);
            int y = topPos + 93;
            Button faceButton = Button.builder(faceButtonText(direction), button -> cycleFaceMode(direction))
                    .bounds(x, y, FACE_BUTTON_WIDTH, 20)
                    .build();
            faceButton.setTooltip(faceTooltip(direction));
            faceButtons.put(direction, faceButton);
            addRenderableWidget(faceButton);
            index++;
        }

        initElementPalette();

        addRenderableWidget(Button.builder(Component.translatable("button.chipforge.chip.save_draft"), button -> sendSaveDraft())
                .bounds(leftPos + imageWidth - 150, topPos + imageHeight - 28, 64, 20)
                .build());
        cureButton = Button.builder(Component.translatable("button.chipforge.chip.cure"), button -> sendCure())
                .bounds(leftPos + imageWidth - 80, topPos + imageHeight - 28, 64, 20)
                .build();
        refreshCureButton();
        addRenderableWidget(cureButton);
    }

    /**
     * 初始化左侧元件库。
     *
     * <p>元件库以 ElementType 注册顺序展示 v0.1.0 支持的所有纯组合逻辑元件。
     * 点击按钮只更新 selectedElementType，后续画布任务会负责把选中元件放入草稿图。</p>
     */
    private void initElementPalette() {
        int index = 0;
        for (ElementType elementType : ElementType.values()) {
            int x = leftPos + PALETTE_LEFT + (index % 2) * (PALETTE_BUTTON_WIDTH + PALETTE_BUTTON_GAP);
            int y = topPos + PALETTE_TOP + (index / 2) * (PALETTE_BUTTON_HEIGHT + PALETTE_BUTTON_GAP);
            Button button = Button.builder(elementButtonText(elementType), ignored -> selectElementType(elementType))
                    .bounds(x, y, PALETTE_BUTTON_WIDTH, PALETTE_BUTTON_HEIGHT)
                    .build();
            button.setTooltip(elementTooltip(elementType));
            elementButtons.put(elementType, button);
            addRenderableWidget(button);
            index++;
        }
    }

    /**
     * 选择元件库中的元件类型。
     *
     * @param elementType 玩家选择的元件类型。
     */
    private void selectElementType(ElementType elementType) {
        selectedElementType = elementType;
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
            button.setTooltip(faceTooltip(direction));
        }
        refreshCureButton();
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
                draftFaceConfig,
                draftGraph
        ));
    }

    /**
     * 向服务端发送固化请求。
     */
    private void sendCure() {
        String chipName = nameEditBox == null ? menu.chipName() : nameEditBox.getValue();
        ClientPacketDistributor.sendToServer(new CureChipPayload(
                menu.containerId,
                menu.blockPos(),
                chipName,
                draftThreshold,
                draftFaceConfig,
                draftGraph
        ));
    }

    /**
     * 刷新固化按钮是否可点击。
     *
     * <p>客户端只做体验层面的预判：面配置必须至少有一个输入和一个输出，并且背包里有按当前复杂度估算的材料。
     * 服务端仍会重新校验逻辑图、复杂度和真实库存。</p>
     */
    private void refreshCureButton() {
        if (cureButton != null) {
            cureButton.active = draftFaceConfig != null
                    && draftFaceConfig.hasInput()
                    && draftFaceConfig.hasOutput()
                    && canAffordCure();
        }
    }

    /**
     * 判断客户端当前玩家是否看起来拥有足够固化材料。
     *
     * @return 创造模式或材料数量足够时返回 true。
     */
    private boolean canAffordCure() {
        if (minecraft != null && minecraft.player != null && minecraft.player.hasInfiniteMaterials()) {
            return true;
        }
        for (CureMaterialCost cost : CuringCosts.forTierAndComplexity(menu.tier(), currentDraftComplexity())) {
            if (countItem(cost.item()) < cost.count()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 统计客户端玩家背包中的指定物品数量。
     *
     * @param item 要统计的物品。
     * @return 当前背包中该物品数量。
     */
    private int countItem(Item item) {
        int count = 0;
        for (int slot = 0; slot < playerInventory.getContainerSize(); slot++) {
            ItemStack stack = playerInventory.getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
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
        refreshCureButton();
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderFaceModeIndicators(graphics);
        renderElementPaletteSelection(graphics);
        renderCanvasHover(graphics, mouseX, mouseY);
        renderCanvasElementSelection(graphics);
        renderPinTooltips(graphics, mouseX, mouseY);
        renderSignalDebugTooltip(graphics, mouseX, mouseY);
        renderTooltip(graphics, mouseX, mouseY);
    }

    /**
     * 处理画布元件点击选中。
     *
     * <p>该方法只响应草稿状态下的鼠标左键。点击已有元件会记录其 ID 并刷新高亮；
     * 点击画布空白格会清空当前选中态，为后续拖拽移动和删除操作提供明确的目标状态。</p>
     *
     * @param event 当前 Minecraft 客户端鼠标按键事件，包含鼠标坐标、按钮和修饰键。
     * @param doubleClick true 表示当前点击被 Minecraft 判定为双击。
     * @return 本界面是否处理了该点击。
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && menu.status() == ChipStatus.DRAFT && canvasCellAt((int) event.x(), (int) event.y()).isPresent()) {
            Optional<LogicElement> clickedElement = elementAt((int) event.x(), (int) event.y());
            selectedElementId = clickedElement.map(LogicElement::id).orElse(null);
            draggingElementId = selectedElementId;
            panningCanvas = clickedElement.isEmpty();
            lastCanvasPanMouseX = (int) event.x();
            lastCanvasPanMouseY = (int) event.y();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /**
     * 处理画布元件拖拽移动。
     *
     * <p>拖拽移动以 8x8 画布格为单位，而不是像素级自由移动。这样可以保证逻辑图坐标保持离散稳定，
     * 并与端口连线、保存 payload 和后续撤销重做快照使用同一套坐标语义。</p>
     *
     * @param event 当前 Minecraft 客户端鼠标按键事件，包含鼠标坐标和按钮。
     * @param dragX 本次拖拽的横向位移，由 Minecraft 事件系统提供。
     * @param dragY 本次拖拽的纵向位移，由 Minecraft 事件系统提供。
     * @return 本界面是否处理了该拖拽。
     */
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.button() == 0 && draggingElementId != null && menu.status() == ChipStatus.DRAFT) {
            canvasCellAt((int) event.x(), (int) event.y()).ifPresent(this::moveDraggingElementTo);
            return true;
        }
        if (event.button() == 0 && panningCanvas && menu.status() == ChipStatus.DRAFT) {
            panCanvasWithMouse((int) event.x(), (int) event.y());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    /**
     * 处理鼠标释放并结束画布拖拽状态。
     *
     * <p>拖拽状态必须在释放左键时清理，避免后续鼠标移动继续误改草稿图。</p>
     *
     * @param event 当前 Minecraft 客户端鼠标按键事件。
     * @return 本界面是否处理了该释放事件。
     */
    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && (draggingElementId != null || panningCanvas)) {
            draggingElementId = null;
            panningCanvas = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    /**
     * 处理画布滚轮缩放。
     *
     * <p>缩放只在鼠标位于中央画布窗口时生效，避免影响玩家在其他控件上的滚轮交互。
     * 缩放范围固定为 50%-200%，每次滚动按 25% 递增或递减。</p>
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @param scrollX 横向滚轮偏移，当前不使用。
     * @param scrollY 纵向滚轮偏移，正数放大，负数缩小。
     * @return 本界面是否处理了该滚轮事件。
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (menu.status() == ChipStatus.DRAFT && isInsideCanvas((int) mouseX, (int) mouseY) && scrollY != 0.0D) {
            int direction = scrollY > 0.0D ? 1 : -1;
            canvasZoomPercent = Mth.clamp(
                    canvasZoomPercent + direction * CANVAS_ZOOM_STEP_PERCENT,
                    MIN_CANVAS_ZOOM_PERCENT,
                    MAX_CANVAS_ZOOM_PERCENT
            );
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
        renderPinPanels(graphics);
        renderCanvas(graphics);
        renderSignalDebugPanel(graphics);
        renderBottomComplexityBar(graphics);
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
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.name_label"), CONTENT_LEFT, 33, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.threshold_label"), CONTENT_LEFT, 59, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.tier", menu.tier().displayName()), CONTENT_LEFT, 77, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.complexity", currentDraftComplexity(), menu.tier().complexityLimit()), 118, 77, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.faces"), CONTENT_LEFT, 84, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.elements"), PALETTE_LEFT, 116, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.input_pins"), INPUT_PIN_LEFT, 116, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.canvas"), CANVAS_LEFT, 116, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.canvas_zoom", canvasZoomPercent), CANVAS_LEFT + 48, 116, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.output_pins"), OUTPUT_PIN_LEFT, 116, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.input_signal_debug"), SIGNAL_DEBUG_LEFT, 116, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.cure_count", menu.cureCount()), 12, imageHeight - 22, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.chip.complexity", currentDraftComplexity(), menu.tier().complexityLimit()), BOTTOM_COMPLEXITY_LEFT, BOTTOM_COMPLEXITY_TEXT_TOP, complexityTextColor(), false);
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
        return Component.literal(directionIcon(direction) + " " + faceModeIcon(draftFaceConfig.mode(direction)));
    }

    /**
     * 创建单个面的悬浮提示。
     *
     * @param direction 芯片物理面。
     * @return 展示完整方向名称和当前输入/输出/禁用状态的 Tooltip。
     */
    private Tooltip faceTooltip(Direction direction) {
        return Tooltip.create(Component.translatable(
                "screen.chipforge.chip.face_button",
                Component.translatable("chipforge.chip.face." + direction.getName()),
                Component.translatable("chipforge.chip.face_mode." + draftFaceConfig.mode(direction).serializedName())
        ));
    }

    /**
     * 在六面按钮上叠加颜色状态条。
     *
     * <p>按钮本身仍负责点击和键盘可访问性，颜色条只提供额外视觉编码：输入为绿、输出为红、禁用为灰。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderFaceModeIndicators(GuiGraphics graphics) {
        if (menu.status() != ChipStatus.DRAFT) {
            return;
        }
        for (Map.Entry<Direction, Button> entry : faceButtons.entrySet()) {
            Button button = entry.getValue();
            FaceMode mode = draftFaceConfig.mode(entry.getKey());
            graphics.fill(button.getX() + 2, button.getY() + 2, button.getX() + 6, button.getY() + button.getHeight() - 2, faceModeColor(mode));
        }
    }

    /**
     * 绘制元件库选中态边框。
     *
     * <p>选中态不改变按钮文本，避免按钮宽度随状态切换产生视觉跳动。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderElementPaletteSelection(GuiGraphics graphics) {
        if (menu.status() != ChipStatus.DRAFT) {
            return;
        }
        Button button = elementButtons.get(selectedElementType);
        if (button != null) {
            graphics.renderOutline(button.getX() - 1, button.getY() - 1, button.getWidth() + 2, button.getHeight() + 2, SELECTED_ELEMENT_COLOR);
        }
    }

    /**
     * 绘制中央 8x8 画布。
     *
     * <p>当前画布只负责展示网格和已有元件位置。后续点击放置、拖拽移动和连线操作会复用这里的坐标体系，
     * 保证视觉网格和逻辑图中的 x/y 坐标一致。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderCanvas(GuiGraphics graphics) {
        if (menu.status() != ChipStatus.DRAFT) {
            return;
        }

        int cellSize = currentCanvasCellSize();
        int x = leftPos + CANVAS_LEFT;
        int y = topPos + CANVAS_TOP;
        graphics.enableScissor(x, y, x + CANVAS_SIZE, y + CANVAS_SIZE);
        graphics.fill(x, y, x + CANVAS_SIZE, y + CANVAS_SIZE, CANVAS_BACKGROUND_COLOR);
        for (int lineOffset = 0; lineOffset <= CANVAS_SIZE; lineOffset += cellSize) {
            graphics.fill(x + lineOffset, y, x + lineOffset + 1, y + CANVAS_SIZE, CANVAS_GRID_COLOR);
            graphics.fill(x, y + lineOffset, x + CANVAS_SIZE, y + lineOffset + 1, CANVAS_GRID_COLOR);
        }
        renderCanvasElements(graphics, x, y);
        graphics.disableScissor();
    }

    /**
     * 绘制输入和输出引脚区。
     *
     * <p>两个引脚区都展示六个物理面，但只高亮与该区角色匹配的面：输入区高亮 INPUT，输出区高亮 OUTPUT。
     * 这种布局让玩家能直接看到每个物理面当前是否可用于连线，同时为后续端口拖拽提供固定锚点。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderPinPanels(GuiGraphics graphics) {
        if (menu.status() != ChipStatus.DRAFT) {
            return;
        }
        renderPinPanel(graphics, INPUT_PIN_LEFT, true);
        renderPinPanel(graphics, OUTPUT_PIN_LEFT, false);
    }

    /**
     * 绘制单个引脚区。
     *
     * @param graphics GUI 绘制上下文。
     * @param panelLeft 面板相对 X 坐标。
     * @param inputPanel true 表示输入区，false 表示输出区。
     */
    private void renderPinPanel(GuiGraphics graphics, int panelLeft, boolean inputPanel) {
        int x = leftPos + panelLeft;
        int y = topPos + PIN_TOP;
        int height = Direction.values().length * PIN_ROW_HEIGHT + (Direction.values().length - 1) * PIN_ROW_GAP;
        graphics.fill(x, y, x + PIN_PANEL_WIDTH, y + height, PIN_PANEL_COLOR);
        graphics.renderOutline(x, y, PIN_PANEL_WIDTH, height, BORDER_COLOR);

        int index = 0;
        for (Direction direction : Direction.values()) {
            int rowY = y + index * (PIN_ROW_HEIGHT + PIN_ROW_GAP);
            FaceMode mode = draftFaceConfig.mode(direction);
            boolean active = inputPanel ? mode == FaceMode.INPUT : mode == FaceMode.OUTPUT;
            int color = active ? faceModeColor(mode) : PIN_INACTIVE_COLOR;
            int nodeX = inputPanel ? x + PIN_PANEL_WIDTH - PIN_NODE_SIZE - 4 : x + 4;
            int labelX = inputPanel ? x + 5 : x + 14;
            graphics.fill(nodeX, rowY + 4, nodeX + PIN_NODE_SIZE, rowY + 4 + PIN_NODE_SIZE, color);
            graphics.renderOutline(nodeX, rowY + 4, PIN_NODE_SIZE, PIN_NODE_SIZE, active ? SELECTED_ELEMENT_COLOR : CANVAS_GRID_COLOR);
            graphics.drawString(font, directionIcon(direction), labelX, rowY + 4, active ? TEXT_COLOR : MUTED_TEXT_COLOR, false);
            index++;
        }
    }

    /**
     * 绘制右侧输入信号调试区。
     *
     * <p>当前 v0.1.0 GUI 还没有服务端到客户端的实时红石信号同步，因此这里固定读取占位值 0。
     * 面板仍然完整展示六个方向，并只高亮配置为 INPUT 的物理面，让玩家在编辑阶段能核对“哪些面会作为输入”。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderSignalDebugPanel(GuiGraphics graphics) {
        if (menu.status() != ChipStatus.DRAFT) {
            return;
        }

        int x = leftPos + SIGNAL_DEBUG_LEFT;
        int y = topPos + SIGNAL_DEBUG_TOP;
        int height = Direction.values().length * SIGNAL_DEBUG_ROW_HEIGHT
                + (Direction.values().length - 1) * SIGNAL_DEBUG_ROW_GAP;
        graphics.fill(x, y, x + SIGNAL_DEBUG_WIDTH, y + height, SIGNAL_DEBUG_PANEL_COLOR);
        graphics.renderOutline(x, y, SIGNAL_DEBUG_WIDTH, height, BORDER_COLOR);

        int index = 0;
        for (Direction direction : Direction.values()) {
            int rowY = y + index * (SIGNAL_DEBUG_ROW_HEIGHT + SIGNAL_DEBUG_ROW_GAP);
            FaceMode mode = draftFaceConfig.mode(direction);
            int signal = debugInputSignal(direction);
            boolean activeInput = mode == FaceMode.INPUT;
            int textColor = activeInput ? TEXT_COLOR : MUTED_TEXT_COLOR;
            graphics.drawString(font, directionIcon(direction), x + 6, rowY + 4, textColor, false);
            graphics.drawString(font, faceModeIcon(mode), x + 23, rowY + 4, textColor, false);
            renderSignalDebugBar(graphics, x + 42, rowY + 4, signal, activeInput);
            graphics.drawString(font, Integer.toString(signal), x + SIGNAL_DEBUG_WIDTH - 20, rowY + 4, textColor, false);
            index++;
        }
    }

    /**
     * 绘制底部复杂度进度条。
     *
     * <p>底部区域只承担快速反馈职责：正常范围显示绿色，达到上限 80% 后显示黄色，超过等级上限显示红色。
     * 具体能否保存或固化仍由服务端完整校验决定。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderBottomComplexityBar(GuiGraphics graphics) {
        if (menu.status() != ChipStatus.DRAFT) {
            return;
        }
        int barX = leftPos + BOTTOM_COMPLEXITY_BAR_LEFT;
        int barY = topPos + BOTTOM_COMPLEXITY_BAR_TOP;
        graphics.fill(
                barX,
                barY,
                barX + BOTTOM_COMPLEXITY_BAR_WIDTH,
                barY + BOTTOM_COMPLEXITY_BAR_HEIGHT,
                COMPLEXITY_BAR_BACKGROUND_COLOR
        );
        int filledWidth = Math.round(BOTTOM_COMPLEXITY_BAR_WIDTH * complexityFillRatio());
        if (filledWidth > 0) {
            graphics.fill(
                    barX,
                    barY,
                    barX + filledWidth,
                    barY + BOTTOM_COMPLEXITY_BAR_HEIGHT,
                    complexityBarColor()
            );
        }
        graphics.renderOutline(barX, barY, BOTTOM_COMPLEXITY_BAR_WIDTH, BOTTOM_COMPLEXITY_BAR_HEIGHT, complexityBarColor());
    }

    /**
     * 绘制单行输入信号强度条。
     *
     * <p>强度条统一按 0-15 映射到固定宽度。当前占位值为 0 时仍绘制背景，
     * 后续接入实时同步后，玩家可以通过同一视觉结构快速观察输入信号变化。</p>
     *
     * @param graphics GUI 绘制上下文。
     * @param x 强度条左上角 X 坐标。
     * @param y 强度条左上角 Y 坐标。
     * @param signal 当前红石信号强度，合法范围 0-15。
     * @param activeInput 当前行是否为启用的输入面。
     */
    private void renderSignalDebugBar(GuiGraphics graphics, int x, int y, int signal, boolean activeInput) {
        int width = 58;
        int height = 6;
        graphics.fill(x, y + 1, x + width, y + 1 + height, SIGNAL_DEBUG_BAR_BACKGROUND_COLOR);
        int filledWidth = Math.round(width * Mth.clamp(signal, 0, 15) / 15.0F);
        if (activeInput && filledWidth > 0) {
            graphics.fill(x, y + 1, x + filledWidth, y + 1 + height, SIGNAL_DEBUG_BAR_COLOR);
        }
        graphics.renderOutline(x, y + 1, width, height, activeInput ? faceModeColor(FaceMode.INPUT) : CANVAS_GRID_COLOR);
    }

    /**
     * 鼠标悬停在输入信号调试区时显示详细说明。
     *
     * <p>这里显式提示当前为占位信号，避免玩家误以为草稿界面已经接入实时红石输入采样。</p>
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void renderSignalDebugTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        Optional<SignalDebugHover> hover = signalDebugAt(mouseX, mouseY);
        if (hover.isEmpty()) {
            return;
        }
        Direction direction = hover.get().direction();
        graphics.setTooltipForNextFrame(font, Component.translatable(
                "screen.chipforge.chip.input_signal_debug_tooltip",
                Component.translatable("chipforge.chip.face." + direction.getName()),
                Component.translatable("chipforge.chip.face_mode." + draftFaceConfig.mode(direction).serializedName()),
                debugInputSignal(direction)
        ), mouseX, mouseY);
    }

    /**
     * 将鼠标坐标转换为输入信号调试区中的行。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 鼠标位于调试区某个方向行内时返回对应方向。
     */
    private Optional<SignalDebugHover> signalDebugAt(int mouseX, int mouseY) {
        int x = leftPos + SIGNAL_DEBUG_LEFT;
        int y = topPos + SIGNAL_DEBUG_TOP;
        int height = Direction.values().length * SIGNAL_DEBUG_ROW_HEIGHT
                + (Direction.values().length - 1) * SIGNAL_DEBUG_ROW_GAP;
        if (menu.status() != ChipStatus.DRAFT
                || mouseX < x
                || mouseX >= x + SIGNAL_DEBUG_WIDTH
                || mouseY < y
                || mouseY >= y + height) {
            return Optional.empty();
        }
        int rowWithGap = mouseY - y;
        int index = rowWithGap / (SIGNAL_DEBUG_ROW_HEIGHT + SIGNAL_DEBUG_ROW_GAP);
        if (index >= Direction.values().length || rowWithGap % (SIGNAL_DEBUG_ROW_HEIGHT + SIGNAL_DEBUG_ROW_GAP) >= SIGNAL_DEBUG_ROW_HEIGHT) {
            return Optional.empty();
        }
        return Optional.of(new SignalDebugHover(Direction.values()[index]));
    }

    /**
     * 获取当前界面可展示的输入调试信号。
     *
     * <p>实时信号属于运行时状态，当前菜单只同步静态芯片配置和逻辑图，因此 v0.1.0 布局阶段统一返回 0。
     * 后续如果新增专用同步 payload 或菜单 DataSlot，应只替换本方法的数据来源，保留面板渲染结构。</p>
     *
     * @param direction 物理面方向。
     * @return 当前调试信号强度，占位阶段恒为 0。
     */
    private int debugInputSignal(Direction direction) {
        return 0;
    }

    /**
     * 获取当前草稿图复杂度。
     *
     * <p>菜单打开时同步的 complexity 只能代表初始快照。画布编辑阶段会直接修改 draftGraph，
     * 因此 GUI 内所有动态展示和客户端材料预估都应通过本方法读取最新草稿图复杂度。</p>
     *
     * @return 当前草稿逻辑图复杂度。
     */
    private int currentDraftComplexity() {
        if (draftGraph == null) {
            return menu.complexity();
        }
        return LOGIC_ENGINE.complexityOf(draftGraph);
    }

    /**
     * 计算复杂度进度条填充比例。
     *
     * <p>比例上限固定夹到 1.0，超过等级上限时通过颜色表达错误状态，避免进度条越界破坏底栏布局。</p>
     *
     * @return 0.0-1.0 之间的进度条填充比例。
     */
    private float complexityFillRatio() {
        int limit = Math.max(1, menu.tier().complexityLimit());
        return Mth.clamp((float) currentDraftComplexity() / limit, 0.0F, 1.0F);
    }

    /**
     * 获取底部复杂度文字颜色。
     *
     * @return 正常、警告或超限颜色。
     */
    private int complexityTextColor() {
        return complexityBarColor();
    }

    /**
     * 获取复杂度进度条颜色。
     *
     * <p>颜色规则与固化校验解耦：它只提示风险，不替代服务端对复杂度上限和图结构的强校验。</p>
     *
     * @return ARGB 颜色值。
     */
    private int complexityBarColor() {
        int complexity = currentDraftComplexity();
        int limit = menu.tier().complexityLimit();
        if (complexity > limit) {
            return COMPLEXITY_OVER_LIMIT_COLOR;
        }
        if (complexity * 5 >= limit * 4) {
            return COMPLEXITY_WARNING_COLOR;
        }
        return COMPLEXITY_NORMAL_COLOR;
    }

    /**
     * 鼠标悬停在引脚区时显示完整引脚信息。
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void renderPinTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        Optional<PinHover> hover = pinAt(mouseX, mouseY);
        if (hover.isEmpty()) {
            return;
        }
        PinHover pinHover = hover.get();
        graphics.setTooltipForNextFrame(font, Component.translatable(
                pinHover.inputPanel() ? "screen.chipforge.chip.input_pin_tooltip" : "screen.chipforge.chip.output_pin_tooltip",
                Component.translatable("chipforge.chip.face." + pinHover.direction().getName()),
                Component.translatable("chipforge.chip.face_mode." + draftFaceConfig.mode(pinHover.direction()).serializedName())
        ), mouseX, mouseY);
    }

    /**
     * 将鼠标坐标转换为引脚区悬停信息。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 鼠标位于任一引脚区行内时返回对应方向和区域角色。
     */
    private Optional<PinHover> pinAt(int mouseX, int mouseY) {
        Optional<PinHover> inputHover = pinAt(mouseX, mouseY, INPUT_PIN_LEFT, true);
        if (inputHover.isPresent()) {
            return inputHover;
        }
        return pinAt(mouseX, mouseY, OUTPUT_PIN_LEFT, false);
    }

    /**
     * 将鼠标坐标转换为指定引脚区中的行。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @param panelLeft 引脚区相对 X 坐标。
     * @param inputPanel true 表示输入区，false 表示输出区。
     * @return 鼠标位于该区某个方向行内时返回悬停信息。
     */
    private Optional<PinHover> pinAt(int mouseX, int mouseY, int panelLeft, boolean inputPanel) {
        int x = leftPos + panelLeft;
        int y = topPos + PIN_TOP;
        int height = Direction.values().length * PIN_ROW_HEIGHT + (Direction.values().length - 1) * PIN_ROW_GAP;
        if (mouseX < x || mouseX >= x + PIN_PANEL_WIDTH || mouseY < y || mouseY >= y + height) {
            return Optional.empty();
        }
        int rowWithGap = mouseY - y;
        int index = rowWithGap / (PIN_ROW_HEIGHT + PIN_ROW_GAP);
        if (index >= Direction.values().length || rowWithGap % (PIN_ROW_HEIGHT + PIN_ROW_GAP) >= PIN_ROW_HEIGHT) {
            return Optional.empty();
        }
        return Optional.of(new PinHover(Direction.values()[index], inputPanel));
    }

    /**
     * 绘制逻辑图中已经存在的元件占位块。
     *
     * <p>该阶段还没有完整元件皮肤和端口绘制，只用紧凑色块证明图中 x/y 坐标已经映射到中央画布。
     * 超出 8x8 范围的历史或异常数据不绘制，避免破坏界面布局。</p>
     *
     * @param graphics GUI 绘制上下文。
     * @param canvasX 画布绝对 X 坐标。
     * @param canvasY 画布绝对 Y 坐标。
     */
    private void renderCanvasElements(GuiGraphics graphics, int canvasX, int canvasY) {
        int cellSize = currentCanvasCellSize();
        int padding = canvasElementPadding(cellSize);
        for (LogicElement element : draftGraph.elements()) {
            if (!isVisibleCanvasCoordinate(element.x(), canvasOriginX, cellSize) || !isVisibleCanvasCoordinate(element.y(), canvasOriginY, cellSize)) {
                continue;
            }
            int elementX = canvasX + toViewportCoordinate(element.x(), canvasOriginX) * cellSize + padding;
            int elementY = canvasY + toViewportCoordinate(element.y(), canvasOriginY) * cellSize + padding;
            int elementSize = Math.max(2, cellSize - padding * 2);
            graphics.fill(elementX, elementY, elementX + elementSize, elementY + elementSize, CANVAS_ELEMENT_COLOR);
            graphics.renderOutline(elementX, elementY, elementSize, elementSize, CANVAS_ELEMENT_BORDER_COLOR);
            if (cellSize >= 12) {
                graphics.drawCenteredString(font, elementAbbreviation(element.type()), elementX + elementSize / 2, elementY + Math.max(2, padding), TEXT_COLOR);
            }
        }
    }

    /**
     * 绘制当前选中元件的高亮边框。
     *
     * <p>选中描边在画布悬停层之后绘制，确保鼠标位于同一格时选中态不会被悬停色覆盖。
     * 如果历史数据中的选中 ID 已不存在或坐标越界，则不绘制任何内容。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderCanvasElementSelection(GuiGraphics graphics) {
        graphics.enableScissor(leftPos + CANVAS_LEFT, topPos + CANVAS_TOP, leftPos + CANVAS_LEFT + CANVAS_SIZE, topPos + CANVAS_TOP + CANVAS_SIZE);
        selectedElement().ifPresent(element -> {
            int cellSize = currentCanvasCellSize();
            if (!isVisibleCanvasCoordinate(element.x(), canvasOriginX, cellSize) || !isVisibleCanvasCoordinate(element.y(), canvasOriginY, cellSize)) {
                return;
            }
            int elementX = leftPos + CANVAS_LEFT + toViewportCoordinate(element.x(), canvasOriginX) * cellSize + 1;
            int elementY = topPos + CANVAS_TOP + toViewportCoordinate(element.y(), canvasOriginY) * cellSize + 1;
            int elementSize = Math.max(2, Math.min(cellSize - 2, CANVAS_SIZE));
            graphics.renderOutline(elementX, elementY, elementSize, elementSize, SELECTED_CANVAS_ELEMENT_COLOR);
        });
        graphics.disableScissor();
    }

    /**
     * 绘制鼠标悬停格并显示坐标提示。
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void renderCanvasHover(GuiGraphics graphics, int mouseX, int mouseY) {
        Optional<CanvasCell> hoveredCell = canvasCellAt(mouseX, mouseY);
        if (hoveredCell.isEmpty()) {
            return;
        }
        int cellSize = currentCanvasCellSize();
        CanvasCell cell = hoveredCell.get();
        int x = leftPos + CANVAS_LEFT + toViewportCoordinate(cell.x(), canvasOriginX) * cellSize;
        int y = topPos + CANVAS_TOP + toViewportCoordinate(cell.y(), canvasOriginY) * cellSize;
        int right = Math.min(leftPos + CANVAS_LEFT + CANVAS_SIZE, x + cellSize);
        int bottom = Math.min(topPos + CANVAS_TOP + CANVAS_SIZE, y + cellSize);
        graphics.fill(x + 1, y + 1, right, bottom, CANVAS_HOVER_COLOR);
        graphics.renderOutline(x, y, Math.max(1, right - x), Math.max(1, bottom - y), SELECTED_ELEMENT_COLOR);
        graphics.setTooltipForNextFrame(font, Component.translatable("screen.chipforge.chip.canvas_cell", cell.x(), cell.y()), mouseX, mouseY);
    }

    /**
     * 将鼠标坐标转换为画布逻辑格坐标。
     *
     * <p>返回值已经叠加当前画布原点，因此同一个屏幕格在平移前后会对应不同逻辑坐标。
     * 这让元件拖拽移动和空白拖拽平移可以共享同一套坐标入口。</p>
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 鼠标位于 8x8 可视窗口内时返回逻辑格坐标，否则返回空。
     */
    private Optional<CanvasCell> canvasCellAt(int mouseX, int mouseY) {
        int canvasX = leftPos + CANVAS_LEFT;
        int canvasY = topPos + CANVAS_TOP;
        if (!isInsideCanvas(mouseX, mouseY)) {
            return Optional.empty();
        }
        int cellSize = currentCanvasCellSize();
        return Optional.of(new CanvasCell(
                canvasOriginX + (mouseX - canvasX) / cellSize,
                canvasOriginY + (mouseY - canvasY) / cellSize
        ));
    }

    /**
     * 根据鼠标坐标查找画布上的元件。
     *
     * <p>当前 v0.1.0 画布以单格承载一个元件，因此点击命中以网格坐标为准。
     * 如果异常数据导致多个元件落在同一格，优先选择列表后面的元件，便于后续编辑操作处理最近绘制的对象。</p>
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 命中的逻辑元件；鼠标不在画布内或该格无元件时返回空。
     */
    private Optional<LogicElement> elementAt(int mouseX, int mouseY) {
        Optional<CanvasCell> cell = canvasCellAt(mouseX, mouseY);
        if (cell.isEmpty()) {
            return Optional.empty();
        }
        CanvasCell canvasCell = cell.get();
        for (int index = draftGraph.elements().size() - 1; index >= 0; index--) {
            LogicElement element = draftGraph.elements().get(index);
            if (element.x() == canvasCell.x() && element.y() == canvasCell.y()) {
                return Optional.of(element);
            }
        }
        return Optional.empty();
    }

    /**
     * 将正在拖拽的元件移动到目标画布格。
     *
     * <p>该方法会拒绝移动到其他元件已经占用的格子，保证 v0.1.0 的“一格一个元件”编辑约束。
     * 元件移动只替换坐标字段，保留 ID、类型和参数；连线依赖 ID，因此无需同步修改 wires。</p>
     *
     * @param targetCell 鼠标当前所在的目标画布格。
     */
    private void moveDraggingElementTo(CanvasCell targetCell) {
        if (draggingElementId == null || isCellOccupiedByOtherElement(targetCell, draggingElementId)) {
            return;
        }

        ArrayList<LogicElement> movedElements = new ArrayList<>(draftGraph.elements().size());
        boolean moved = false;
        for (LogicElement element : draftGraph.elements()) {
            if (element.id().equals(draggingElementId)) {
                if (element.x() == targetCell.x() && element.y() == targetCell.y()) {
                    return;
                }
                movedElements.add(new LogicElement(element.id(), element.type(), targetCell.x(), targetCell.y(), element.params()));
                moved = true;
            } else {
                movedElements.add(element);
            }
        }

        if (moved) {
            draftGraph = new LogicGraph(draftGraph.schemaVersion(), movedElements, draftGraph.wires());
            selectedElementId = draggingElementId;
        } else {
            draggingElementId = null;
        }
    }

    /**
     * 判断目标画布格是否已被其他元件占用。
     *
     * @param targetCell 目标画布格。
     * @param movingElementId 当前正在移动的元件 ID。
     * @return 目标格存在非当前移动元件时返回 true。
     */
    private boolean isCellOccupiedByOtherElement(CanvasCell targetCell, String movingElementId) {
        return draftGraph.elements().stream()
                .anyMatch(element -> !element.id().equals(movingElementId)
                        && element.x() == targetCell.x()
                        && element.y() == targetCell.y());
    }

    /**
     * 根据鼠标拖拽距离平移画布可视窗口。
     *
     * <p>画布平移按整格生效：玩家拖动画布内容向左时，逻辑原点增大，看到更右侧的坐标；
     * 拖动画布内容向右时，逻辑原点减小，但不会小于 0。未达到一格的像素位移会累计到下一次拖拽事件。</p>
     *
     * @param mouseX 当前鼠标 X 坐标。
     * @param mouseY 当前鼠标 Y 坐标。
     */
    private void panCanvasWithMouse(int mouseX, int mouseY) {
        int deltaX = mouseX - lastCanvasPanMouseX;
        int deltaY = mouseY - lastCanvasPanMouseY;
        int cellSize = currentCanvasCellSize();
        int movedCellsX = deltaX / cellSize;
        int movedCellsY = deltaY / cellSize;
        if (movedCellsX == 0 && movedCellsY == 0) {
            return;
        }

        canvasOriginX = Math.max(MIN_CANVAS_ORIGIN, canvasOriginX - movedCellsX);
        canvasOriginY = Math.max(MIN_CANVAS_ORIGIN, canvasOriginY - movedCellsY);
        lastCanvasPanMouseX += movedCellsX * cellSize;
        lastCanvasPanMouseY += movedCellsY * cellSize;
    }

    /**
     * 查找当前选中的元件。
     *
     * @return 当前选中 ID 对应的元件；未选中或元件不存在时返回空。
     */
    private Optional<LogicElement> selectedElement() {
        if (selectedElementId == null) {
            return Optional.empty();
        }
        return draftGraph.elements().stream()
                .filter(element -> element.id().equals(selectedElementId))
                .findFirst();
    }

    /**
     * 判断逻辑图坐标是否位于当前 8x8 可视窗口范围内。
     *
     * @param coordinate 待检查的逻辑 x 或 y 坐标。
     * @param origin 当前可视窗口在同一轴上的逻辑原点。
     * @return 坐标位于当前可视窗口内时返回 true。
     */
    private static boolean isVisibleCanvasCoordinate(int coordinate, int origin, int cellSize) {
        int viewportCoordinate = coordinate - origin;
        return viewportCoordinate >= 0 && viewportCoordinate * cellSize < CANVAS_SIZE;
    }

    /**
     * 将逻辑坐标转换为当前 8x8 可视窗口内的格坐标。
     *
     * @param coordinate 逻辑坐标。
     * @param origin 当前可视窗口逻辑原点。
     * @return 相对于可视窗口左上角的格坐标。
     */
    private static int toViewportCoordinate(int coordinate, int origin) {
        return coordinate - origin;
    }

    /**
     * 判断鼠标坐标是否位于中央画布窗口内。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 鼠标在固定画布窗口内时返回 true。
     */
    private boolean isInsideCanvas(int mouseX, int mouseY) {
        int canvasX = leftPos + CANVAS_LEFT;
        int canvasY = topPos + CANVAS_TOP;
        return mouseX >= canvasX && mouseY >= canvasY && mouseX < canvasX + CANVAS_SIZE && mouseY < canvasY + CANVAS_SIZE;
    }

    /**
     * 获取当前缩放下单个逻辑格对应的像素尺寸。
     *
     * <p>该值由 100% 时的 16 像素按缩放百分比换算而来，并限制最小为 1 像素，避免异常配置导致除零。</p>
     *
     * @return 当前画布逻辑格像素尺寸。
     */
    private int currentCanvasCellSize() {
        return Math.max(1, Math.round(CANVAS_CELL_SIZE * canvasZoomPercent / 100.0F));
    }

    /**
     * 根据当前格子大小计算元件色块内边距。
     *
     * <p>缩小到 50% 时内边距必须足够小，否则元件色块会几乎不可见；放大时保持最大 4 像素，避免视觉过散。</p>
     *
     * @param cellSize 当前逻辑格像素尺寸。
     * @return 元件色块内边距。
     */
    private static int canvasElementPadding(int cellSize) {
        return Math.max(1, Math.min(4, cellSize / 4));
    }

    /**
     * 获取元件在画布中的短标签。
     *
     * @param elementType 元件类型。
     * @return 不超过两三个字符的显示文本，避免挤出单格。
     */
    private static String elementAbbreviation(ElementType elementType) {
        return switch (elementType) {
            case AND -> "A";
            case OR -> "O";
            case NOT -> "N";
            case NAND -> "NA";
            case NOR -> "NO";
            case XOR -> "X";
            case ADD -> "+";
            case SUB -> "-";
            case CMP -> "C";
            case MAP -> "M";
        };
    }

    /**
     * 创建元件库按钮文案。
     *
     * @param elementType 元件类型。
     * @return 元件类型的本地化名称。
     */
    private static Component elementButtonText(ElementType elementType) {
        return Component.translatable("chipforge.logic.element." + elementType.serializedName());
    }

    /**
     * 创建元件库按钮悬浮提示。
     *
     * @param elementType 元件类型。
     * @return 展示元件名称和复杂度权重的 Tooltip。
     */
    private static Tooltip elementTooltip(ElementType elementType) {
        return Tooltip.create(Component.translatable(
                "screen.chipforge.chip.element_tooltip",
                elementButtonText(elementType),
                elementType.complexityWeight()
        ));
    }

    /**
     * 获取物理方向的紧凑显示图标。
     *
     * @param direction 芯片物理面。
     * @return 用于顶部六面状态按钮的单字符方向图标。
     */
    private static String directionIcon(Direction direction) {
        return switch (direction) {
            case DOWN -> "D";
            case UP -> "U";
            case NORTH -> "N";
            case SOUTH -> "S";
            case WEST -> "W";
            case EAST -> "E";
        };
    }

    /**
     * 获取面模式的紧凑图标。
     *
     * @param mode 面模式。
     * @return 输入为 I、输出为 O、禁用为 -。
     */
    private static String faceModeIcon(FaceMode mode) {
        return switch (mode) {
            case INPUT -> "I";
            case OUTPUT -> "O";
            case DISABLED -> "-";
        };
    }

    /**
     * 获取面模式颜色。
     *
     * @param mode 面模式。
     * @return ARGB 颜色值。
     */
    private static int faceModeColor(FaceMode mode) {
        return switch (mode) {
            case INPUT -> INPUT_FACE_COLOR;
            case OUTPUT -> OUTPUT_FACE_COLOR;
            case DISABLED -> DISABLED_FACE_COLOR;
        };
    }

    /**
     * 阈值滑块控件。
     *
     * <p>滑块把 0-15 的整数阈值映射到 AbstractSliderButton 的 0.0-1.0 连续值。
     * 每次拖动只更新客户端草稿阈值，保存和固化时仍由服务端执行范围校验。</p>
     */
    private final class ThresholdSlider extends AbstractSliderButton {
        /**
         * 构造阈值滑块。
         *
         * @param x 控件左上角 X 坐标。
         * @param y 控件左上角 Y 坐标。
         * @param width 控件宽度。
         * @param height 控件高度。
         * @param threshold 初始阈值。
         */
        private ThresholdSlider(int x, int y, int width, int height, int threshold) {
            super(x, y, width, height, thresholdMessage(threshold), normalizeThreshold(threshold));
        }

        /**
         * 根据当前滑块值刷新显示文案。
         */
        @Override
        protected void updateMessage() {
            setMessage(thresholdMessage(draftThreshold));
        }

        /**
         * 将滑块值写回草稿阈值。
         */
        @Override
        protected void applyValue() {
            draftThreshold = thresholdFromSliderValue(value);
            updateMessage();
        }
    }

    /**
     * 创建阈值滑块显示文案。
     *
     * @param threshold 当前阈值。
     * @return 形如“阈值：8”的本地化文本。
     */
    private static Component thresholdMessage(int threshold) {
        return Component.translatable("screen.chipforge.chip.threshold", threshold);
    }

    /**
     * 将整数阈值转换为滑块标准值。
     *
     * @param threshold 当前阈值。
     * @return 0.0-1.0 范围内的滑块值。
     */
    private static double normalizeThreshold(int threshold) {
        return Mth.clamp(threshold, 0, 15) / 15.0D;
    }

    /**
     * 将滑块标准值转换为整数阈值。
     *
     * @param value 0.0-1.0 范围内的滑块值。
     * @return 0-15 范围内的整数阈值。
     */
    private static int thresholdFromSliderValue(double value) {
        return Mth.clamp((int) Math.round(value * 15.0D), 0, 15);
    }

    /**
     * 画布格坐标。
     *
     * <p>坐标使用逻辑图内部的 0-7 网格坐标，而不是屏幕像素坐标，避免后续画布缩放或平移时污染领域模型。</p>
     *
     * @param x 画布横向格坐标。
     * @param y 画布纵向格坐标。
     */
    private record CanvasCell(int x, int y) {
    }

    /**
     * 引脚区悬停信息。
     *
     * <p>该结构只用于客户端 GUI 命中测试，不进入网络 payload，也不进入芯片静态 NBT。</p>
     *
     * @param direction 被悬停的物理面方向。
     * @param inputPanel true 表示输入引脚区，false 表示输出引脚区。
     */
    private record PinHover(Direction direction, boolean inputPanel) {
    }

    /**
     * 输入信号调试区悬停信息。
     *
     * <p>该结构只保存被命中的物理面方向，不保存信号值，因为信号值可能在后续实时同步中随帧变化。</p>
     *
     * @param direction 被悬停的物理面方向。
     */
    private record SignalDebugHover(Direction direction) {
    }
}
