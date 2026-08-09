package com.github.zworion.client.gui;

import com.github.zworion.chip.menu.ChipEditorMenu;
import com.github.zworion.chip.service.CureMaterialCost;
import com.github.zworion.chip.service.CuringCosts;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.logic.DefaultLogicGraphEngine;
import com.github.zworion.logic.LogicGraphEngine;
import com.github.zworion.logic.compile.CompiledGraph;
import com.github.zworion.logic.element.ElementDefinition;
import com.github.zworion.logic.element.ElementDefinitions;
import com.github.zworion.logic.element.PortSpec;
import com.github.zworion.logic.element.impl.MapElementDefinition;
import com.github.zworion.logic.eval.EvaluationResult;
import com.github.zworion.logic.model.ElementType;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortDirection;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.PortRefs;
import com.github.zworion.logic.model.Wire;
import com.github.zworion.network.payload.CureChipPayload;
import com.github.zworion.network.payload.SaveDraftPayload;
import com.github.zworion.runtime.signal.SignalVector;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 芯片编辑器最小客户端界面。
 *
 * <p>该界面承担草稿保存、固化链路和 v0.1.0 的基础画布编辑能力：名称、阈值、六面输入输出、
 * 元件选择、点击放置、拖拽移动、画布平移和缩放。连线、撤销重做和元件参数编辑会在后续 GUI 阶段继续补齐。</p>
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
     * 当前 GUI 宽度。
     *
     * <p>宽度控制在常见高 GUI 缩放下仍能完整显示的范围内，避免 520 像素级面板在小窗口或高缩放下横向溢出。</p>
     */
    private static final int PANEL_WIDTH = 420;

    /**
     * 当前 GUI 高度。
     *
     * <p>高度压缩到 240 像素以内，保证底部保存、固化、复杂度和固化次数在高 GUI 缩放下不会被屏幕裁掉。</p>
     */
    private static final int PANEL_HEIGHT = 236;

    /**
     * 顶部基础信息区左侧内边距。
     */
    private static final int CONTENT_LEFT = 12;

    /**
     * 顶部输入框和滑块标签宽度。
     */
    private static final int TOP_LABEL_WIDTH = 28;

    /**
     * 顶部输入框和阈值滑块宽度。
     *
     * <p>该值给右侧等级和复杂度文本保留空间，避免顶部控件在中文环境下互相覆盖。</p>
     */
    private static final int TOP_CONTROL_WIDTH = 176;

    /**
     * 编辑器辅助标签的缩放比例。
     *
     * <p>Minecraft 默认 GUI 字体在高 GUI 缩放下会显得偏大。编辑器内部标签只承担定位说明职责，
     * 因此统一缩小到 75%，为画布、引脚列和底栏按钮保留更多可读空间。</p>
     */
    private static final float LABEL_TEXT_SCALE = 0.75F;

    /**
     * 底栏状态文字的缩放比例。
     *
     * <p>底栏需要同时放下固化次数、复杂度、进度条和两个按钮，使用比普通标签稍大的比例保证数字仍然清晰。</p>
     */
    private static final float FOOTER_TEXT_SCALE = 0.78F;

    /**
     * 紧凑按钮文字缩放比例。
     *
     * <p>原版按钮贴图保持不变，只缩小按钮文字，避免“保存草稿”“固化”在小按钮内显得拥挤。</p>
     */
    private static final float BUTTON_TEXT_SCALE = 0.72F;

    /**
     * 阈值滑块文字缩放比例。
     *
     * <p>滑块高度只有 12 像素，默认 9 像素字体会压满控件；缩小后滑块手柄和文字不再互相抢空间。</p>
     */
    private static final float SLIDER_TEXT_SCALE = 0.72F;

    /**
     * 左侧元件库起始 X 坐标，使用面板相对坐标。
     */
    private static final int PALETTE_LEFT = 12;

    /**
     * 左侧元件库起始 Y 坐标，使用面板相对坐标。
     */
    private static final int PALETTE_TOP = 84;

    /**
     * 元件库单个按钮宽度。
     *
     * <p>元件库只显示短标签，完整名称放入 Tooltip，避免大型按钮占用画布区域。</p>
     */
    private static final int PALETTE_BUTTON_WIDTH = 22;

    /**
     * 元件库单个按钮高度。
     */
    private static final int PALETTE_BUTTON_HEIGHT = 14;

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
     * 多选元件的辅助高亮颜色。
     *
     * <p>多选框和单选元件都使用黄色语义；多选边框略偏青，便于区分“主选中元件”和“跟随批量移动的元件”。</p>
     */
    private static final int MULTI_SELECTED_ELEMENT_COLOR = 0xFF80DEEA;

    /**
     * 画布连线默认颜色。
     *
     * <p>连线需要同时跨过暗色画布和半透明面板，因此使用中亮度蓝灰色，避免抢过元件本身的视觉权重。</p>
     */
    private static final int WIRE_COLOR = 0xFF7E8A97;

    /**
     * 画布连线悬停或选中颜色。
     */
    private static final int WIRE_HIGHLIGHT_COLOR = 0xFFFFD54F;

    /**
     * 正在拖拽创建的临时连线颜色。
     */
    private static final int WIRE_PREVIEW_COLOR = 0xAAFFD54F;

    /**
     * 元件输入端口节点颜色。
     */
    private static final int ELEMENT_INPUT_PORT_COLOR = 0xFF66BB6A;

    /**
     * 元件输出端口节点颜色。
     */
    private static final int ELEMENT_OUTPUT_PORT_COLOR = 0xFFEF5350;

    /**
     * 端口鼠标命中半径。
     */
    private static final int PORT_HIT_RADIUS = 4;

    /**
     * 端口侧边命中带最小宽度。
     *
     * <p>多输入元件在默认 100% 缩放下空间很紧，单纯依赖圆点半径会导致 in0/in1 命中区域重叠。
     * 侧边命中带按端口序号切分纵向区域，让玩家可以稳定连到 AND/OR 的两个输入。</p>
     */
    private static final int PORT_HIT_BAND_WIDTH = 4;

    /**
     * 连线鼠标命中距离。
     */
    private static final int WIRE_HIT_DISTANCE = 3;

    /**
     * 选框背景色。
     */
    private static final int SELECTION_BOX_FILL_COLOR = 0x2280DEEA;

    /**
     * 选框边框色。
     */
    private static final int SELECTION_BOX_BORDER_COLOR = 0xFF80DEEA;

    /**
     * 撤销历史最大步数。
     *
     * <p>需求要求保留最近 20 步快照。这里保存的是 LogicGraph 不可变快照，不包含名称、阈值或面配置。</p>
     */
    private static final int MAX_HISTORY_SIZE = 20;

    /**
     * MAP 参数弹层宽度。
     */
    private static final int MAP_EDITOR_WIDTH = 184;

    /**
     * MAP 参数弹层高度。
     */
    private static final int MAP_EDITOR_HEIGHT = 94;

    /**
     * MAP 参数弹层背景色。
     */
    private static final int MAP_EDITOR_BACKGROUND_COLOR = 0xEE202124;

    /**
     * 输入引脚区左上角 X 坐标，使用面板相对坐标。
     */
    private static final int INPUT_PIN_LEFT = 68;

    /**
     * 输出引脚区左上角 X 坐标，使用面板相对坐标。
     */
    private static final int OUTPUT_PIN_LEFT = 268;

    /**
     * 引脚区顶部 Y 坐标，使用面板相对坐标。
     */
    private static final int PIN_TOP = 84;

    /**
     * 引脚区宽度。
     */
    private static final int PIN_PANEL_WIDTH = 54;

    /**
     * 引脚行高度。
     */
    private static final int PIN_ROW_HEIGHT = 13;

    /**
     * 引脚行间距。
     */
    private static final int PIN_ROW_GAP = 2;

    /**
     * 引脚节点尺寸。
     */
    private static final int PIN_NODE_SIZE = 6;

    /**
     * 引脚区背景色。
     */
    private static final int PIN_PANEL_COLOR = 0x6615171A;

    /**
     * 输入信号调试区数值条背景色。
     */
    private static final int SIGNAL_DEBUG_BAR_BACKGROUND_COLOR = 0xFF2B2F33;

    /**
     * 输入信号调试区数值条前景色。
     */
    private static final int SIGNAL_DEBUG_BAR_COLOR = 0xFF42A5F5;

    /**
     * 引脚区信号强度条宽度。
     *
     * <p>该宽度要同时容纳在 54 像素引脚面板内，左侧还要放方向、数字和连接点，因此保持为 18 像素。</p>
     */
    private static final int SIGNAL_DEBUG_BAR_WIDTH = 16;

    /**
     * 引脚区信号强度条高度。
     */
    private static final int SIGNAL_DEBUG_BAR_HEIGHT = 5;

    /**
     * 自定义小号悬浮提示文字缩放比例。
     *
     * <p>原版 Tooltip 字体在当前编辑器高 GUI 缩放下显得过大。画布、端口和引脚这类高频提示统一使用更小字号自绘，
     * 避免遮挡正在编辑的连线和元件。</p>
     */
    private static final float SMALL_TOOLTIP_SCALE = 0.68F;

    /**
     * 底部复杂度显示区左侧 X 坐标，使用面板相对坐标。
     */
    private static final int BOTTOM_COMPLEXITY_LEFT = 84;

    /**
     * 底部复杂度显示区文字 Y 坐标，使用面板相对坐标。
     *
     * <p>该行与底部固化次数和按钮共处同一底栏，必须保持紧凑，避免挤压保存草稿/固化按钮。</p>
     */
    private static final int BOTTOM_COMPLEXITY_TEXT_TOP = 220;

    /**
     * 底部复杂度进度条左侧 X 坐标，使用面板相对坐标。
     */
    private static final int BOTTOM_COMPLEXITY_BAR_LEFT = 180;

    /**
     * 底部复杂度进度条顶部 Y 坐标，使用面板相对坐标。
     */
    private static final int BOTTOM_COMPLEXITY_BAR_TOP = 223;

    /**
     * 底部复杂度进度条宽度。
     */
    private static final int BOTTOM_COMPLEXITY_BAR_WIDTH = 80;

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
    private static final int CANVAS_LEFT = 132;

    /**
     * 中央画布左上角 Y 坐标，使用面板相对坐标。
     */
    private static final int CANVAS_TOP = 84;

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
     * 画布坐标点颜色。
     *
     * <p>画布使用弱化的点阵参考线，而不是完整格线，视觉上更接近节点编辑器，同时保留缩放和平移时的坐标感。</p>
     */
    private static final int CANVAS_DOT_COLOR = 0xFF34383D;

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
     * 上方面的固定识别色。
     *
     * <p>该颜色必须与芯片方块贴图中的 Top/U 面保持一致，用于 GUI 图示和引脚行物理面识别。</p>
     */
    private static final int FACE_UP_COLOR = 0xFFD94141;

    /**
     * 下方面的固定识别色。
     *
     * <p>该颜色必须与芯片方块贴图中的 Bottom/D 面保持一致。</p>
     */
    private static final int FACE_DOWN_COLOR = 0xFFD97A41;

    /**
     * 北面的固定识别色。
     *
     * <p>该颜色必须与芯片方块贴图中的 North/N 面保持一致。</p>
     */
    private static final int FACE_NORTH_COLOR = 0xFFDBA627;

    /**
     * 南面的固定识别色。
     *
     * <p>该颜色必须与芯片方块贴图中的 South/S 面保持一致。</p>
     */
    private static final int FACE_SOUTH_COLOR = 0xFF6AB84F;

    /**
     * 东面的固定识别色。
     *
     * <p>该颜色必须与芯片方块贴图中的 East/E 面保持一致。</p>
     */
    private static final int FACE_EAST_COLOR = 0xFF5A8CEA;

    /**
     * 西面的固定识别色。
     *
     * <p>该颜色必须与芯片方块贴图中的 West/W 面保持一致。</p>
     */
    private static final int FACE_WEST_COLOR = 0xFFE5E5E5;

    /**
     * 六面颜色图示左上角 X 坐标，使用面板相对坐标。
     */
    private static final int FACE_LEGEND_LEFT = 322;

    /**
     * 六面颜色图示左上角 Y 坐标，使用面板相对坐标。
     */
    private static final int FACE_LEGEND_TOP = 25;

    /**
     * 六面颜色图示单个色块尺寸。
     */
    private static final int FACE_LEGEND_CELL_SIZE = 10;

    /**
     * 六面颜色图示横向间距。
     */
    private static final int FACE_LEGEND_CELL_GAP = 10;

    /**
     * 六面颜色图示纵向间距。
     */
    private static final int FACE_LEGEND_ROW_GAP = 2;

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
     * <p>客户端只做交互限制，服务端仍会在保存 payload 中重新校验 1-15 范围。</p>
     */
    private int draftThreshold;

    /**
     * 草稿状态下当前编辑的六面配置。
     *
     * <p>初始化自服务端同步的快照，玩家点击对应面按钮后循环切换模式。</p>
     */
    private FaceConfig draftFaceConfig;

    /**
     * GUI 内用于测试草稿电路的输入信号强度。
     *
     * <p>该映射只存在于客户端编辑器会话中，不写入芯片 NBT，也不会发给服务端。
     * 玩家可以拖动左侧输入面板的强度条，右侧输出面板会用当前草稿逻辑图即时计算显示。</p>
     */
    private final EnumMap<Direction, Integer> debugInputSignals = new EnumMap<>(Direction.class);

    /**
     * 当前正在拖动调试输入强度条的方向。
     */
    private Direction draggingDebugInputDirection;

    /**
     * 草稿状态下当前编辑的逻辑图。
     *
     * <p>该字段初始化为菜单同步的图。点击放置、拖拽移动和后续连线编辑都会替换为新的不可变图实例，
     * 保存草稿和固化时再由 payload 发回服务端。</p>
     */
    private LogicGraph draftGraph;

    /**
     * 当前从左侧元件库中选中的待放置元件类型。
     *
     * <p>该字段只表达客户端编辑意图。玩家点击元件库后，再短点画布空白位置创建一个 LogicElement；
     * 放置成功或取消画布选择后会清空该字段，避免进入“持续添加元件”的模式。</p>
     */
    private ElementType selectedElementType;

    /**
     * 当前小号悬浮提示内容。
     *
     * <p>该提示只用于画布和引脚这类编辑区信息。原版按钮 Tooltip 仍由对应控件自己处理。</p>
     */
    private Component smallTooltipText;

    /**
     * 当前小号悬浮提示 X 坐标。
     */
    private int smallTooltipMouseX;

    /**
     * 当前小号悬浮提示 Y 坐标。
     */
    private int smallTooltipMouseY;

    /**
     * 当前画布中被选中的元件 ID。
     *
     * <p>该状态只属于当前客户端 GUI 会话，用于高亮和后续拖拽/删除等操作的目标定位。
     * 保存草稿和固化时不会单独同步该字段，因为选中态不是芯片逻辑图的一部分。</p>
     */
    private String selectedElementId;

    /**
     * 当前画布中被多选选中的元件 ID 集合。
     *
     * <p>集合只存在于当前 GUI 会话。主选中元件仍由 selectedElementId 表示，多选集合用于框选高亮和批量移动。</p>
     */
    private final Set<String> selectedElementIds = new HashSet<>();

    /**
     * 当前选中的连线 ID。
     *
     * <p>连线选中态用于 Delete/Backspace 删除前的反馈和悬停高亮，不进入逻辑图持久化数据。</p>
     */
    private String selectedWireId;

    /**
     * 当前正在被鼠标悬停的连线 ID。
     *
     * <p>该字段每帧根据鼠标位置重新计算，只用于渲染高亮和提示。</p>
     */
    private String hoveredWireId;

    /**
     * 当前正在拖拽创建连线的起始端口。
     *
     * <p>起点可以是元件输出端或物理输入引脚，也允许玩家从输入端反向开始拖拽；释放时会统一归一化为 output -> input。</p>
     */
    private PortHit draggingWireStart;

    /**
     * 当前连线拖拽过程中的鼠标 X 坐标。
     */
    private int draggingWireMouseX;

    /**
     * 当前连线拖拽过程中的鼠标 Y 坐标。
     */
    private int draggingWireMouseY;

    /**
     * 当前可能被短点切换模式的引脚节点。
     *
     * <p>外部引脚节点同时承担“短点切换输入/输出/禁用”和“拖拽创建连线”两种操作。
     * 鼠标释放时如果没有形成拖拽，则执行模式切换；如果已经拖出距离，则尝试创建连线。</p>
     */
    private PinHover pendingPinToggle;

    /**
     * 本次端口拖拽是否已经超过短点阈值。
     */
    private boolean wireDragMoved;

    /**
     * 端口按下时的鼠标 X 坐标。
     */
    private int wirePressMouseX;

    /**
     * 端口按下时的鼠标 Y 坐标。
     */
    private int wirePressMouseY;

    /**
     * 当前正在拖拽的画布元件 ID。
     *
     * <p>该字段只在鼠标左键按下到释放之间有效。拖拽过程会修改 draftGraph 中对应元件的坐标，
     * 但不会修改元件 ID、类型、参数或连线，因此已有连线可以继续指向同一个元件。</p>
     */
    private String draggingElementId;

    /**
     * 元件拖拽过程中作为位移基准的起始格。
     *
     * <p>批量移动时会用当前鼠标所在目标格与该起始格计算整体偏移，保证选中的多个元件保持相对位置。</p>
     */
    private CanvasCell dragStartCell;

    /**
     * 本次元件拖拽是否已经写入过撤销快照。
     *
     * <p>移动操作会产生连续 mouseDragged 事件，但撤销历史只应记录拖动前的一张快照，避免一次拖拽消耗多步历史。</p>
     */
    private boolean movementUndoRecorded;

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
     * 空白画布按下时记录的起始鼠标 X 坐标。
     *
     * <p>该字段用于区分“短点放置元件”和“拖动画布平移”，避免玩家尝试拖动画布时误放置元件。</p>
     */
    private int canvasPressMouseX;

    /**
     * 空白画布按下时记录的起始鼠标 Y 坐标。
     */
    private int canvasPressMouseY;

    /**
     * 当前空白画布按下后是否已经形成拖拽。
     *
     * <p>只有未形成拖拽的释放才会放置元件；拖拽过的释放只结束平移。</p>
     */
    private boolean canvasDragged;

    /**
     * 当前是否正在用左键框选元件。
     *
     * <p>左键空白长按拖拽只负责框选，右键空白拖拽只负责平移画布。两类操作分离后，
     * 玩家在画布中做范围选择时不会误移动视图，移动视图时也不会误修改选择集合。</p>
     */
    private boolean selectingElements;

    /**
     * 框选起点屏幕 X 坐标。
     */
    private int selectionStartMouseX;

    /**
     * 框选起点屏幕 Y 坐标。
     */
    private int selectionStartMouseY;

    /**
     * 框选当前终点屏幕 X 坐标。
     */
    private int selectionEndMouseX;

    /**
     * 框选当前终点屏幕 Y 坐标。
     */
    private int selectionEndMouseY;

    /**
     * 空白画布短点释放时准备放置元件的逻辑坐标。
     */
    private CanvasCell pendingPlacementCell;

    /**
     * 撤销历史栈。
     *
     * <p>每次可撤销编辑发生前压入当前 LogicGraph；执行撤销时再把当前图压入 redoStack。</p>
     */
    private final ArrayDeque<LogicGraph> undoStack = new ArrayDeque<>();

    /**
     * 重做历史栈。
     *
     * <p>任何新的编辑动作都会清空该栈，保持常见编辑器的线性历史语义。</p>
     */
    private final ArrayDeque<LogicGraph> redoStack = new ArrayDeque<>();

    /**
     * 当前正在编辑参数的 MAP 元件 ID。
     *
     * <p>为空表示 MAP 参数弹层关闭。弹层只编辑元件 params，不改变元件类型或坐标。</p>
     */
    private String editingMapElementId;

    /**
     * MAP 输入端口数量输入框。
     */
    private EditBox mapInputCountBox;

    /**
     * MAP 输出端口数量输入框。
     */
    private EditBox mapOutputCountBox;

    /**
     * MAP 映射表输入框。
     */
    private EditBox mapTableBox;

    /**
     * MAP 参数保存按钮。
     */
    private Button mapSaveButton;

    /**
     * MAP 参数取消按钮。
     */
    private Button mapCancelButton;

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
        elementButtons.clear();
        cureButton = null;
        resetCanvasSessionState();
        if (menu.status() == ChipStatus.SEALED) {
            addRenderableWidget(new CompactTextButton(
                    leftPos + imageWidth - 68,
                    topPos + imageHeight - 20,
                    56,
                    16,
                    Component.translatable("button.chipforge.chip.adjust"),
                    button -> {
                        if (minecraft != null && minecraft.gameMode != null) {
                            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ChipEditorMenu.ADJUST_BUTTON_ID);
                        }
                    }
            ));
        } else if (menu.status() == ChipStatus.DRAFT) {
            initDraftControls();
        }
    }

    /**
     * 初始化草稿编辑控件。
     */
    private void initDraftControls() {
        draftThreshold = Mth.clamp(menu.threshold(), 1, 15);
        draftFaceConfig = menu.faceConfig();
        draftGraph = menu.graph();

        nameEditBox = new EditBox(font, leftPos + CONTENT_LEFT + TOP_LABEL_WIDTH, topPos + 25, TOP_CONTROL_WIDTH, 12, Component.translatable("screen.chipforge.chip.name_input"));
        nameEditBox.setMaxLength(MAX_NAME_LENGTH);
        nameEditBox.setValue(menu.chipName());
        addRenderableWidget(nameEditBox);

        addRenderableWidget(new ThresholdSlider(leftPos + CONTENT_LEFT + TOP_LABEL_WIDTH, topPos + 44, TOP_CONTROL_WIDTH, 12, draftThreshold));

        initElementPalette();

        addRenderableWidget(new CompactTextButton(
                leftPos + imageWidth - 134,
                topPos + imageHeight - 20,
                60,
                16,
                Component.translatable("button.chipforge.chip.save_draft"),
                button -> sendSaveDraft()
        ));
        cureButton = new CompactTextButton(
                leftPos + imageWidth - 68,
                topPos + imageHeight - 20,
                56,
                16,
                Component.translatable("button.chipforge.chip.cure"),
                button -> sendCure()
        );
        refreshCureButton();
        addRenderableWidget(cureButton);
    }

    /**
     * 清理当前编辑器会话内的临时画布状态。
     *
     * <p>这些状态不属于芯片数据：选择、高亮、拖拽和撤销历史只服务于当前打开的 GUI。
     * 重新 init、保存、固化或关闭界面时都可以安全丢弃，避免跨会话残留引用已经不存在的元件 ID。</p>
     */
    private void resetCanvasSessionState() {
        selectedElementId = null;
        selectedElementType = null;
        selectedElementIds.clear();
        selectedWireId = null;
        hoveredWireId = null;
        draggingWireStart = null;
        pendingPinToggle = null;
        wireDragMoved = false;
        draggingElementId = null;
        dragStartCell = null;
        movementUndoRecorded = false;
        panningCanvas = false;
        selectingElements = false;
        pendingPlacementCell = null;
        undoStack.clear();
        redoStack.clear();
        editingMapElementId = null;
        draggingDebugInputDirection = null;
        debugInputSignals.clear();
        for (Direction direction : Direction.values()) {
            debugInputSignals.put(direction, 0);
        }
        mapInputCountBox = null;
        mapOutputCountBox = null;
        mapTableBox = null;
        mapSaveButton = null;
        mapCancelButton = null;
    }

    /**
     * 关闭 MAP 参数弹层并移除相关控件。
     *
     * <p>弹层控件通过 Screen 的 widget 列表参与焦点、键盘和鼠标事件。关闭时必须从列表移除，
     * 否则不可见输入框仍可能消费键盘输入。</p>
     */
    private void closeMapEditor() {
        if (mapInputCountBox != null) {
            removeWidget(mapInputCountBox);
        }
        if (mapOutputCountBox != null) {
            removeWidget(mapOutputCountBox);
        }
        if (mapTableBox != null) {
            removeWidget(mapTableBox);
        }
        if (mapSaveButton != null) {
            removeWidget(mapSaveButton);
        }
        if (mapCancelButton != null) {
            removeWidget(mapCancelButton);
        }
        editingMapElementId = null;
        mapInputCountBox = null;
        mapOutputCountBox = null;
        mapTableBox = null;
        mapSaveButton = null;
        mapCancelButton = null;
    }

    /**
     * 初始化左侧元件库。
     *
     * <p>元件库以 ElementType 注册顺序展示 v0.1.0 支持的所有纯组合逻辑元件。
     * 按钮只显示短标签，完整名称和复杂度通过 Tooltip 展示；点击后，短点画布空白位置即可放置该元件。</p>
     */
    private void initElementPalette() {
        int index = 0;
        for (ElementType elementType : ElementType.values()) {
            int x = leftPos + PALETTE_LEFT + (index % 2) * (PALETTE_BUTTON_WIDTH + PALETTE_BUTTON_GAP);
            int y = topPos + PALETTE_TOP + (index / 2) * (PALETTE_BUTTON_HEIGHT + PALETTE_BUTTON_GAP);
            Button button = Button.builder(Component.literal(elementAbbreviation(elementType)), ignored -> selectElementType(elementType))
                    .bounds(x, y, PALETTE_BUTTON_WIDTH, PALETTE_BUTTON_HEIGHT)
                    .build();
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
        if (selectedElementType == elementType) {
            selectedElementType = null;
            return;
        }
        selectedElementType = elementType;
        selectedElementId = null;
        selectedElementIds.clear();
        selectedWireId = null;
    }

    /**
     * 通过画布左右侧引脚列切换指定物理面的模式。
     *
     * <p>点击左侧输入列会在 INPUT 和 DISABLED 之间切换；点击右侧输出列会在 OUTPUT 和 DISABLED 之间切换。
     * 如果当前面已经是另一种角色，则直接切换到点击列对应的角色，符合“一个面一个引脚”的配置规则。</p>
     *
     * @param pinHover 被点击的引脚列和方向。
     */
    private void toggleFaceModeFromPin(PinHover pinHover) {
        FaceMode targetMode = pinHover.inputPanel() ? FaceMode.INPUT : FaceMode.OUTPUT;
        FaceMode nextMode = draftFaceConfig.mode(pinHover.direction()) == targetMode ? FaceMode.DISABLED : targetMode;
        draftFaceConfig = draftFaceConfig.withMode(pinHover.direction(), nextMode);
        refreshCureButton();
    }

    /**
     * 向服务端发送草稿保存请求。
     */
    private void sendSaveDraft() {
        String chipName = nameEditBox == null ? menu.chipName() : nameEditBox.getValue();
        closeMapEditor();
        undoStack.clear();
        redoStack.clear();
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
        closeMapEditor();
        undoStack.clear();
        redoStack.clear();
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
        smallTooltipText = null;
        hoveredWireId = isDraftEditingReady() ? wireAt(mouseX, mouseY).map(Wire::id).orElse(null) : null;
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderElementPaletteSelection(graphics);
        renderElementPaletteTooltip(mouseX, mouseY);
        if (isDraftEditingReady()) {
            renderCanvasHover(graphics, mouseX, mouseY);
            renderWireDragPreview(graphics);
            renderSelectionBox(graphics);
            renderCanvasElementSelection(graphics);
            renderCanvasPortTooltips(graphics, mouseX, mouseY);
            renderWireTooltip(graphics, mouseX, mouseY);
            renderPinTooltips(graphics, mouseX, mouseY);
        }
        renderTooltip(graphics, mouseX, mouseY);
        renderSmallTooltip(graphics);
    }

    /**
     * 判断当前界面是否具备草稿编辑所需的完整客户端状态。
     *
     * <p>已固化查看界面不会初始化 draftFaceConfig 和 draftGraph，只展示静态信息和“调整”按钮。
     * 所有画布悬停、端口命中、连线高亮和调试信号都必须先通过该守卫，避免查看态复用编辑态渲染路径时访问空草稿数据。</p>
     *
     * @return 当前处于草稿状态且草稿面配置、逻辑图都已经初始化时返回 true。
     */
    private boolean isDraftEditingReady() {
        return menu.status() == ChipStatus.DRAFT && draftFaceConfig != null && draftGraph != null;
    }

    /**
     * 处理引脚列点击、画布元件点击选中和画布空白短点放置。
     *
     * <p>该方法只响应草稿状态下的鼠标左键。点击左右引脚列会切换对应面的输入/输出状态；
     * 点击已有元件会记录其 ID 并允许拖拽移动；点击画布空白位置时先记录候选放置点，
     * 如果释放前没有形成拖拽，则在该位置创建当前选中的元件。</p>
     *
     * @param event 当前 Minecraft 客户端鼠标按键事件，包含鼠标坐标、按钮和修饰键。
     * @param doubleClick true 表示当前点击被 Minecraft 判定为双击。
     * @return 本界面是否处理了该点击。
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (isMapEditorOpen()) {
            if (isInsideMapEditor((int) event.x(), (int) event.y())) {
                return super.mouseClicked(event, doubleClick);
            }
            closeMapEditor();
            return true;
        }
        if (event.button() == 1 && menu.status() == ChipStatus.DRAFT && isInsideCanvas((int) event.x(), (int) event.y())) {
            clearFocus();
            Optional<LogicElement> clickedElement = elementAt((int) event.x(), (int) event.y());
            if (clickedElement.isPresent()) {
                selectedElementId = clickedElement.get().id();
                selectedWireId = null;
                if (!selectedElementIds.contains(selectedElementId)) {
                    selectedElementIds.clear();
                    selectedElementIds.add(selectedElementId);
                }
                selectedElementType = null;
                draggingElementId = selectedElementId;
                canvasCellAt((int) event.x(), (int) event.y()).ifPresent(cell -> dragStartCell = cell);
                movementUndoRecorded = false;
            } else {
                draggingElementId = null;
                panningCanvas = true;
                canvasDragged = false;
                canvasPressMouseX = (int) event.x();
                canvasPressMouseY = (int) event.y();
                lastCanvasPanMouseX = (int) event.x();
                lastCanvasPanMouseY = (int) event.y();
            }
            return true;
        }
        if (event.button() == 0 && menu.status() == ChipStatus.DRAFT) {
            Optional<Direction> signalBar = inputSignalBarAt((int) event.x(), (int) event.y());
            if (signalBar.isPresent()) {
                clearFocus();
                draggingDebugInputDirection = signalBar.get();
                updateDebugInputSignal(signalBar.get(), (int) event.x());
                return true;
            }
        }
        if (event.button() == 0 && menu.status() == ChipStatus.DRAFT) {
            Optional<PinHover> pinNode = pinNodeAt((int) event.x(), (int) event.y());
            if (pinNode.isPresent()) {
                clearFocus();
                pendingPinToggle = pinNode.get();
                wirePressMouseX = (int) event.x();
                wirePressMouseY = (int) event.y();
                wireDragMoved = false;
                draggingWireStart = activeExternalPortHit(pinNode.get()).orElse(null);
                draggingWireMouseX = (int) event.x();
                draggingWireMouseY = (int) event.y();
                selectedWireId = null;
                return true;
            }
        }
        if (event.button() == 0 && menu.status() == ChipStatus.DRAFT) {
            Optional<PortHit> portHit = internalPortAt((int) event.x(), (int) event.y());
            if (portHit.isPresent()) {
                clearFocus();
                draggingWireStart = portHit.get();
                draggingWireMouseX = (int) event.x();
                draggingWireMouseY = (int) event.y();
                wirePressMouseX = (int) event.x();
                wirePressMouseY = (int) event.y();
                wireDragMoved = true;
                selectedWireId = null;
                return true;
            }
        }
        if (event.button() == 0 && menu.status() == ChipStatus.DRAFT) {
            clearFocus();
            Optional<CanvasCell> clickedCell = canvasCellAt((int) event.x(), (int) event.y());
            if (clickedCell.isEmpty()) {
                Optional<Wire> clickedWire = wireAt((int) event.x(), (int) event.y());
                if (clickedWire.isPresent()) {
                    selectedWireId = clickedWire.get().id();
                    selectedElementId = null;
                    selectedElementIds.clear();
                    selectedElementType = null;
                    return true;
                }
                return super.mouseClicked(event, doubleClick);
            }
            Optional<LogicElement> clickedElement = elementAt((int) event.x(), (int) event.y());
            Optional<Wire> clickedWire = wireAt((int) event.x(), (int) event.y());
            if (clickedElement.isEmpty() && clickedWire.isPresent()) {
                selectedWireId = clickedWire.get().id();
                selectedElementId = null;
                selectedElementIds.clear();
                selectedElementType = null;
                return true;
            }
            if (doubleClick && clickedElement.isPresent() && clickedElement.get().type() == ElementType.MAP) {
                openMapEditor(clickedElement.get());
                return true;
            }
            if (event.hasShiftDown() && clickedElement.isPresent()) {
                toggleElementSelection(clickedElement.get().id());
                return true;
            }
            if (clickedElement.isPresent()) {
                String clickedElementId = clickedElement.get().id();
                if (selectedElementIds.size() == 1 && selectedElementIds.contains(clickedElementId)) {
                    selectedElementId = null;
                    selectedElementIds.clear();
                    selectedWireId = null;
                    return true;
                }
                selectedElementId = clickedElementId;
                selectedWireId = null;
                selectedElementType = null;
                if (!selectedElementIds.contains(selectedElementId)) {
                    selectedElementIds.clear();
                    selectedElementIds.add(selectedElementId);
                }
            } else {
                selectedElementId = null;
                selectedElementIds.clear();
                selectedWireId = null;
                if (selectedElementType == null) {
                    selectingElements = true;
                    selectionStartMouseX = (int) event.x();
                    selectionStartMouseY = (int) event.y();
                    selectionEndMouseX = selectionStartMouseX;
                    selectionEndMouseY = selectionStartMouseY;
                }
            }
            panningCanvas = false;
            pendingPlacementCell = clickedElement.isEmpty() && selectedElementType != null ? clickedCell.get() : null;
            canvasDragged = false;
            canvasPressMouseX = (int) event.x();
            canvasPressMouseY = (int) event.y();
            lastCanvasPanMouseX = (int) event.x();
            lastCanvasPanMouseY = (int) event.y();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /**
     * 处理画布元件拖拽移动和空白画布平移。
     *
     * <p>拖拽移动以 8x8 画布格为单位，而不是像素级自由移动。这样可以保证逻辑图坐标保持离散稳定，
     * 并与端口连线、保存 payload 和后续撤销重做快照使用同一套坐标语义。
     * 空白区域拖拽仍然平移画布，但短点释放会被解释为放置当前元件。</p>
     *
     * @param event 当前 Minecraft 客户端鼠标按键事件，包含鼠标坐标和按钮。
     * @param dragX 本次拖拽的横向位移，由 Minecraft 事件系统提供。
     * @param dragY 本次拖拽的纵向位移，由 Minecraft 事件系统提供。
     * @return 本界面是否处理了该拖拽。
     */
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.button() == 0 && draggingDebugInputDirection != null && menu.status() == ChipStatus.DRAFT) {
            updateDebugInputSignal(draggingDebugInputDirection, (int) event.x());
            return true;
        }
        if (event.button() == 0 && draggingWireStart != null && menu.status() == ChipStatus.DRAFT) {
            if (Math.abs((int) event.x() - wirePressMouseX) >= 3 || Math.abs((int) event.y() - wirePressMouseY) >= 3) {
                wireDragMoved = true;
            }
            draggingWireMouseX = (int) event.x();
            draggingWireMouseY = (int) event.y();
            return true;
        }
        if (event.button() == 0 && pendingPinToggle != null && draggingWireStart == null && menu.status() == ChipStatus.DRAFT) {
            if (Math.abs((int) event.x() - wirePressMouseX) >= 3 || Math.abs((int) event.y() - wirePressMouseY) >= 3) {
                wireDragMoved = true;
            }
            return true;
        }
        if (event.button() == 0 && selectingElements && menu.status() == ChipStatus.DRAFT) {
            selectionEndMouseX = (int) event.x();
            selectionEndMouseY = (int) event.y();
            canvasDragged = true;
            return true;
        }
        if (event.button() == 0 && pendingPlacementCell != null && menu.status() == ChipStatus.DRAFT) {
            if (Math.abs((int) event.x() - canvasPressMouseX) >= 3 || Math.abs((int) event.y() - canvasPressMouseY) >= 3) {
                canvasDragged = true;
            }
            return true;
        }
        if (event.button() == 1 && draggingElementId != null && menu.status() == ChipStatus.DRAFT) {
            canvasCellAt((int) event.x(), (int) event.y()).ifPresent(this::moveDraggingElementTo);
            return true;
        }
        if (event.button() == 1 && panningCanvas && menu.status() == ChipStatus.DRAFT) {
            if (Math.abs((int) event.x() - canvasPressMouseX) >= 3 || Math.abs((int) event.y() - canvasPressMouseY) >= 3) {
                canvasDragged = true;
            }
            panCanvasWithMouse((int) event.x(), (int) event.y());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    /**
     * 处理鼠标释放并结束画布拖拽状态。
     *
     * <p>拖拽状态必须在释放左键时清理，避免后续鼠标移动继续误改草稿图。
     * 如果玩家只是短点画布空白位置，则在释放时执行元件放置，和视觉画图类工具的“选工具后点画布”交互一致。</p>
     *
     * @param event 当前 Minecraft 客户端鼠标按键事件。
     * @return 本界面是否处理了该释放事件。
     */
    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && draggingDebugInputDirection != null) {
            updateDebugInputSignal(draggingDebugInputDirection, (int) event.x());
            draggingDebugInputDirection = null;
            return true;
        }
        if (event.button() == 0 && draggingWireStart != null) {
            if (wireDragMoved) {
                finishWireDrag((int) event.x(), (int) event.y());
            } else if (pendingPinToggle != null) {
                toggleFaceModeFromPin(pendingPinToggle);
            }
            draggingWireStart = null;
            pendingPinToggle = null;
            wireDragMoved = false;
            return true;
        }
        if (event.button() == 0 && pendingPinToggle != null) {
            if (!wireDragMoved) {
                toggleFaceModeFromPin(pendingPinToggle);
            }
            pendingPinToggle = null;
            wireDragMoved = false;
            return true;
        }
        if (event.button() == 0 && selectingElements) {
            selectionEndMouseX = (int) event.x();
            selectionEndMouseY = (int) event.y();
            selectElementsInBox();
            selectingElements = false;
            pendingPlacementCell = null;
            return true;
        }
        if (event.button() == 0 && pendingPlacementCell != null) {
            if (!canvasDragged) {
                placeSelectedElementAt(pendingPlacementCell);
            }
            pendingPlacementCell = null;
            return true;
        }
        if (event.button() == 1 && (draggingElementId != null || panningCanvas)) {
            draggingElementId = null;
            dragStartCell = null;
            movementUndoRecorded = false;
            panningCanvas = false;
            pendingPlacementCell = null;
            return true;
        }
        return super.mouseReleased(event);
    }

    /**
     * 处理撤销和重做快捷键。
     *
     * <p>当文本输入框获得焦点时，键盘事件优先交给原版控件，避免玩家编辑芯片名称或 MAP 参数时误触画布历史。
     * 画布获得焦点后，Ctrl+Z 撤销最近一次图编辑，Ctrl+Y 恢复最近一次撤销。</p>
     *
     * @param event 当前键盘事件。
     * @return 本界面是否处理了该按键。
     */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (isEditBoxFocused()) {
            return super.keyPressed(event);
        }
        if (menu.status() == ChipStatus.DRAFT && event.hasControlDownWithQuirk() && !event.hasAltDown()) {
            if (event.key() == 90) {
                undoGraphEdit();
                return true;
            }
            if (event.key() == 89) {
                redoGraphEdit();
                return true;
            }
        }
        if (menu.status() == ChipStatus.DRAFT && !event.hasControlDownWithQuirk() && !event.hasAltDown() && (event.key() == 261 || event.key() == 259)) {
            deleteSelectedCanvasObjects();
            return true;
        }
        return super.keyPressed(event);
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
     * 关闭界面并销毁本次会话的撤销历史。
     *
     * <p>撤销/重做只服务于当前编辑会话，不写入 NBT 或网络 payload。关闭时显式清空，避免后续重新打开误认为历史可恢复。</p>
     */
    @Override
    public void onClose() {
        closeMapEditor();
        undoStack.clear();
        redoStack.clear();
        super.onClose();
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
        renderMapEditorBackground(graphics);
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
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.name_label"), CONTENT_LEFT, 29, MUTED_TEXT_COLOR, LABEL_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.threshold_label"), CONTENT_LEFT, 47, MUTED_TEXT_COLOR, LABEL_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.tier", menu.tier().displayName()), 228, 29, MUTED_TEXT_COLOR, LABEL_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.elements"), PALETTE_LEFT, 73, MUTED_TEXT_COLOR, LABEL_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.input_pins"), INPUT_PIN_LEFT, 73, MUTED_TEXT_COLOR, LABEL_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.canvas"), CANVAS_LEFT, 73, MUTED_TEXT_COLOR, LABEL_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.canvas_zoom", canvasZoomPercent), CANVAS_LEFT + 32, 73, MUTED_TEXT_COLOR, LABEL_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.output_pins"), OUTPUT_PIN_LEFT, 73, MUTED_TEXT_COLOR, LABEL_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.cure_count", menu.cureCount()), CONTENT_LEFT, imageHeight - 15, MUTED_TEXT_COLOR, FOOTER_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.complexity", currentDraftComplexity(), menu.tier().complexityLimit()), BOTTOM_COMPLEXITY_LEFT, BOTTOM_COMPLEXITY_TEXT_TOP, complexityTextColor(), FOOTER_TEXT_SCALE);
        renderFaceColorLegend(graphics);
        renderMapEditorLabels(graphics);
    }

    /**
     * 绘制芯片六个物理面的固定颜色图示。
     *
     * <p>图示采用展开立方体布局：上方 U，中间 W/N/E/S，下方 D。它只说明物理方向颜色，
     * 不表达输入/输出/禁用状态；引脚状态仍由左右引脚列和模式高亮表达。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderFaceColorLegend(GuiGraphics graphics) {
        drawFaceLegendCell(graphics, Direction.UP, FACE_LEGEND_LEFT + FACE_LEGEND_CELL_SIZE + FACE_LEGEND_CELL_GAP, FACE_LEGEND_TOP);
        int middleY = FACE_LEGEND_TOP + FACE_LEGEND_CELL_SIZE + FACE_LEGEND_ROW_GAP;
        drawFaceLegendCell(graphics, Direction.WEST, FACE_LEGEND_LEFT, middleY);
        drawFaceLegendCell(graphics, Direction.NORTH, FACE_LEGEND_LEFT + FACE_LEGEND_CELL_SIZE + FACE_LEGEND_CELL_GAP, middleY);
        drawFaceLegendCell(graphics, Direction.EAST, FACE_LEGEND_LEFT + (FACE_LEGEND_CELL_SIZE + FACE_LEGEND_CELL_GAP) * 2, middleY);
        drawFaceLegendCell(graphics, Direction.SOUTH, FACE_LEGEND_LEFT + (FACE_LEGEND_CELL_SIZE + FACE_LEGEND_CELL_GAP) * 3, middleY);
        drawFaceLegendCell(graphics, Direction.DOWN, FACE_LEGEND_LEFT + FACE_LEGEND_CELL_SIZE + FACE_LEGEND_CELL_GAP, middleY + FACE_LEGEND_CELL_SIZE + FACE_LEGEND_ROW_GAP);
    }

    /**
     * 绘制单个方向色块。
     *
     * @param graphics GUI 绘制上下文。
     * @param direction 物理面方向。
     * @param x 色块左上角 X 坐标。
     * @param y 色块左上角 Y 坐标。
     */
    private void drawFaceLegendCell(GuiGraphics graphics, Direction direction, int x, int y) {
        int color = directionFaceColor(direction);
        graphics.fill(x, y, x + FACE_LEGEND_CELL_SIZE, y + FACE_LEGEND_CELL_SIZE, color);
        graphics.renderOutline(x, y, FACE_LEGEND_CELL_SIZE, FACE_LEGEND_CELL_SIZE, BORDER_COLOR);
        graphics.drawString(font, directionIcon(direction), x + 2, y + 1, directionTextColor(direction), false);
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
        if (selectedElementType == null) {
            return;
        }
        Button button = elementButtons.get(selectedElementType);
        if (button != null) {
            graphics.renderOutline(button.getX() - 1, button.getY() - 1, button.getWidth() + 2, button.getHeight() + 2, SELECTED_ELEMENT_COLOR);
        }
    }

    /**
     * 绘制元件库按钮的小号悬浮提示。
     *
     * <p>元件库按钮不再使用原版 Tooltip，因为原版字号在紧凑编辑器中会遮挡画布。这里按按钮命中后复用同一套
     * 小号提示渲染，让元件、端口、引脚和信号条的提示视觉保持一致。</p>
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void renderElementPaletteTooltip(int mouseX, int mouseY) {
        if (menu.status() != ChipStatus.DRAFT) {
            return;
        }
        for (Map.Entry<ElementType, Button> entry : elementButtons.entrySet()) {
            Button button = entry.getValue();
            if (mouseX >= button.getX()
                    && mouseX < button.getX() + button.getWidth()
                    && mouseY >= button.getY()
                    && mouseY < button.getY() + button.getHeight()) {
                setSmallTooltip(elementTooltipText(entry.getKey()), mouseX, mouseY);
                return;
            }
        }
    }

    /**
     * 绘制中央画布。
     *
     * <p>画布使用弱化点阵作为坐标参考，不绘制完整格线，避免界面看起来像固定方格棋盘。
     * 逻辑坐标仍然是离散整数，保证保存、拖拽和后续连线校验可以稳定落到同一套模型。</p>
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
        for (int dotX = 0; dotX < CANVAS_SIZE; dotX += cellSize) {
            for (int dotY = 0; dotY < CANVAS_SIZE; dotY += cellSize) {
                graphics.fill(x + dotX, y + dotY, x + dotX + 1, y + dotY + 1, CANVAS_DOT_COLOR);
            }
        }
        graphics.disableScissor();
        renderCanvasWires(graphics);
        graphics.enableScissor(x, y, x + CANVAS_SIZE, y + CANVAS_SIZE);
        renderCanvasElements(graphics, x, y);
        renderCanvasElementPorts(graphics);
        graphics.disableScissor();
        graphics.renderOutline(x, y, CANVAS_SIZE, CANVAS_SIZE, BORDER_COLOR);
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
            int color = directionFaceColor(direction);
            int nodeX = inputPanel ? inputPinNodeX(x) : outputPinNodeX(x);
            int labelX = inputPanel ? x + 4 : x + 12;
            graphics.fill(nodeX, rowY + 3, nodeX + PIN_NODE_SIZE, rowY + 3 + PIN_NODE_SIZE, color);
            graphics.renderOutline(nodeX, rowY + 3, PIN_NODE_SIZE, PIN_NODE_SIZE, active ? faceModeColor(mode) : CANVAS_DOT_COLOR);
            graphics.drawString(font, directionIcon(direction), labelX, rowY + 2, active ? TEXT_COLOR : MUTED_TEXT_COLOR, false);
            if (inputPanel) {
                int signal = debugInputSignal(direction);
                renderSignalDebugBar(graphics, inputSignalBarX(x), rowY + 2, signal, mode == FaceMode.INPUT, faceModeColor(FaceMode.INPUT));
                String signalText = Integer.toString(signal);
                graphics.drawString(font, signalText, nodeX - 2 - font.width(signalText), rowY + 2, active ? TEXT_COLOR : MUTED_TEXT_COLOR, false);
            } else {
                int signal = debugOutputSignal(direction);
                renderSignalDebugBar(graphics, outputSignalBarX(x), rowY + 2, signal, mode == FaceMode.OUTPUT, faceModeColor(FaceMode.OUTPUT));
                graphics.drawString(font, Integer.toString(signal), x + 42, rowY + 2, active ? TEXT_COLOR : MUTED_TEXT_COLOR, false);
            }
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
     * @param active 当前行是否为启用的输入或输出面。
     * @param activeColor 当前行启用时使用的边框和输出填充颜色。
     */
    private void renderSignalDebugBar(GuiGraphics graphics, int x, int y, int signal, boolean active, int activeColor) {
        graphics.fill(x, y + 1, x + SIGNAL_DEBUG_BAR_WIDTH, y + 1 + SIGNAL_DEBUG_BAR_HEIGHT, SIGNAL_DEBUG_BAR_BACKGROUND_COLOR);
        int filledWidth = Math.round(SIGNAL_DEBUG_BAR_WIDTH * Mth.clamp(signal, 0, 15) / 15.0F);
        if (active && filledWidth > 0) {
            graphics.fill(x, y + 1, x + filledWidth, y + 1 + SIGNAL_DEBUG_BAR_HEIGHT, activeColor == INPUT_FACE_COLOR ? SIGNAL_DEBUG_BAR_COLOR : activeColor);
        }
        graphics.renderOutline(x, y + 1, SIGNAL_DEBUG_BAR_WIDTH, SIGNAL_DEBUG_BAR_HEIGHT, active ? activeColor : CANVAS_DOT_COLOR);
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
        return debugInputSignals.getOrDefault(direction, 0);
    }

    /**
     * 获取当前草稿图在指定输出面的调试输出信号。
     *
     * <p>该值只用于 GUI 预览。图结构未连完整、存在环路或当前面不是输出面时返回 0，
     * 避免玩家编辑半成品电路时因为预览计算异常影响界面操作。</p>
     *
     * @param direction 物理面方向。
     * @return 当前预览输出强度，范围 0-15。
     */
    private int debugOutputSignal(Direction direction) {
        if (draftFaceConfig.mode(direction) != FaceMode.OUTPUT) {
            return 0;
        }
        try {
            if (!LOGIC_ENGINE.validate(draftGraph, draftFaceConfig).valid()) {
                return 0;
            }
            CompiledGraph compiledGraph = LOGIC_ENGINE.compile(draftGraph, draftFaceConfig);
            EvaluationResult result = LOGIC_ENGINE.evaluate(compiledGraph, new SignalVector(debugInputSignals), draftThreshold);
            return result.outputs().get(direction);
        } catch (RuntimeException ignored) {
            return 0;
        }
    }

    /**
     * 命中测试左侧输入强度条。
     *
     * <p>只有已经配置为 INPUT 的面可以调整调试输入值；禁用或输出面点击强度条不会产生效果。</p>
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 命中的输入方向。
     */
    private Optional<Direction> inputSignalBarAt(int mouseX, int mouseY) {
        int panelX = leftPos + INPUT_PIN_LEFT;
        int panelY = topPos + PIN_TOP;
        for (Direction direction : Direction.values()) {
            if (draftFaceConfig.mode(direction) != FaceMode.INPUT) {
                continue;
            }
            int rowY = panelY + direction.ordinal() * (PIN_ROW_HEIGHT + PIN_ROW_GAP);
            int barX = inputSignalBarX(panelX);
            int barY = rowY + 3;
            if (mouseX >= barX && mouseX < barX + SIGNAL_DEBUG_BAR_WIDTH && mouseY >= barY && mouseY < barY + SIGNAL_DEBUG_BAR_HEIGHT + 2) {
                return Optional.of(direction);
            }
        }
        return Optional.empty();
    }

    /**
     * 命中测试右侧输出强度条。
     *
     * <p>输出强度条只用于展示当前草稿图的即时计算结果，不允许玩家拖动修改。该方法只服务于小号 Tooltip，
     * 所以只在对应物理面已经配置为 OUTPUT 时返回命中结果。</p>
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 命中的输出方向。
     */
    private Optional<Direction> outputSignalBarAt(int mouseX, int mouseY) {
        int panelX = leftPos + OUTPUT_PIN_LEFT;
        int panelY = topPos + PIN_TOP;
        for (Direction direction : Direction.values()) {
            if (draftFaceConfig.mode(direction) != FaceMode.OUTPUT) {
                continue;
            }
            int rowY = panelY + direction.ordinal() * (PIN_ROW_HEIGHT + PIN_ROW_GAP);
            int barX = outputSignalBarX(panelX);
            int barY = rowY + 3;
            if (mouseX >= barX && mouseX < barX + SIGNAL_DEBUG_BAR_WIDTH && mouseY >= barY && mouseY < barY + SIGNAL_DEBUG_BAR_HEIGHT + 2) {
                return Optional.of(direction);
            }
        }
        return Optional.empty();
    }

    /**
     * 根据鼠标位置更新调试输入信号。
     *
     * @param direction 正在调整的输入方向。
     * @param mouseX 鼠标 X 坐标。
     */
    private void updateDebugInputSignal(Direction direction, int mouseX) {
        int barX = inputSignalBarX(leftPos + INPUT_PIN_LEFT);
        int raw = Math.round((mouseX - barX) * 15.0F / Math.max(1, SIGNAL_DEBUG_BAR_WIDTH - 1));
        debugInputSignals.put(direction, Mth.clamp(raw, 0, 15));
    }

    /**
     * 获取左侧输入面板内强度条 X 坐标。
     *
     * @param panelX 输入面板左上角 X 坐标。
     * @return 强度条左上角 X 坐标。
     */
    private static int inputSignalBarX(int panelX) {
        return panelX + 16;
    }

    /**
     * 获取右侧输出面板内强度条 X 坐标。
     *
     * @param panelX 输出面板左上角 X 坐标。
     * @return 强度条左上角 X 坐标。
     */
    private static int outputSignalBarX(int panelX) {
        return panelX + 22;
    }

    /**
     * 获取左侧输入面板连接点 X 坐标。
     *
     * @param panelX 输入面板左上角 X 坐标。
     * @return 连接点左上角 X 坐标。
     */
    private static int inputPinNodeX(int panelX) {
        return panelX + 42;
    }

    /**
     * 获取右侧输出面板连接点 X 坐标。
     *
     * @param panelX 输出面板左上角 X 坐标。
     * @return 连接点左上角 X 坐标。
     */
    private static int outputPinNodeX(int panelX) {
        return panelX + 4;
    }

    /**
     * 打开 MAP 参数编辑弹层。
     *
     * <p>弹层直接读取 LogicElement.params 中的持久化字符串，保存时再写回新的不可变 LogicElement。
     * 当前 v0.1.0 不引入复杂表格控件，映射表仍使用底层定义支持的紧凑字符串格式。</p>
     *
     * @param element 被双击的 MAP 元件。
     */
    private void openMapEditor(LogicElement element) {
        closeMapEditor();
        editingMapElementId = element.id();
        int x = mapEditorX();
        int y = mapEditorY();
        mapInputCountBox = new EditBox(font, x + 72, y + 20, 32, 12, Component.translatable("screen.chipforge.chip.map_input_count"));
        mapInputCountBox.setMaxLength(2);
        mapInputCountBox.setValue(element.params().getOrDefault(MapElementDefinition.INPUT_COUNT, Integer.toString(MapElementDefinition.DEFAULT_INPUT_COUNT)));
        mapOutputCountBox = new EditBox(font, x + 72, y + 36, 32, 12, Component.translatable("screen.chipforge.chip.map_output_count"));
        mapOutputCountBox.setMaxLength(2);
        mapOutputCountBox.setValue(element.params().getOrDefault(MapElementDefinition.OUTPUT_COUNT, Integer.toString(MapElementDefinition.DEFAULT_OUTPUT_COUNT)));
        mapTableBox = new EditBox(font, x + 46, y + 52, 126, 12, Component.translatable("screen.chipforge.chip.map_table"));
        mapTableBox.setMaxLength(512);
        mapTableBox.setValue(element.params().getOrDefault(MapElementDefinition.TABLE, ""));
        mapSaveButton = new CompactTextButton(x + 50, y + 72, 48, 14, Component.translatable("button.chipforge.chip.map_save"), ignored -> saveMapEditor());
        mapCancelButton = new CompactTextButton(x + 104, y + 72, 48, 14, Component.translatable("button.chipforge.chip.map_cancel"), ignored -> closeMapEditor());
        addRenderableWidget(mapInputCountBox);
        addRenderableWidget(mapOutputCountBox);
        addRenderableWidget(mapTableBox);
        addRenderableWidget(mapSaveButton);
        addRenderableWidget(mapCancelButton);
        setInitialFocus(mapInputCountBox);
    }

    /**
     * 保存 MAP 参数编辑结果。
     *
     * <p>端口数量变化会改变有效端口集合。为了避免旧连线引用不存在的端口，保存 MAP 参数时移除该元件上的全部关联连线，
     * 玩家可以随后按新的端口重新连线。</p>
     */
    private void saveMapEditor() {
        if (editingMapElementId == null || mapInputCountBox == null || mapOutputCountBox == null || mapTableBox == null) {
            closeMapEditor();
            return;
        }
        Optional<LogicElement> editedElement = elementById(editingMapElementId);
        if (editedElement.isEmpty()) {
            closeMapEditor();
            return;
        }
        HashMap<String, String> params = new HashMap<>();
        params.put(MapElementDefinition.INPUT_COUNT, mapInputCountBox.getValue().trim());
        params.put(MapElementDefinition.OUTPUT_COUNT, mapOutputCountBox.getValue().trim());
        params.put(MapElementDefinition.TABLE, mapTableBox.getValue().trim());
        pushUndoSnapshot();
        ArrayList<LogicElement> changedElements = new ArrayList<>(draftGraph.elements().size());
        for (LogicElement element : draftGraph.elements()) {
            if (element.id().equals(editingMapElementId)) {
                changedElements.add(new LogicElement(element.id(), element.type(), element.x(), element.y(), params));
            } else {
                changedElements.add(element);
            }
        }
        ArrayList<Wire> changedWires = new ArrayList<>();
        for (Wire wire : draftGraph.wires()) {
            if (!wire.from().ownerId().equals(editingMapElementId) && !wire.to().ownerId().equals(editingMapElementId)) {
                changedWires.add(wire);
            }
        }
        setDraftGraph(new LogicGraph(draftGraph.schemaVersion(), changedElements, changedWires));
        selectedElementId = editingMapElementId;
        selectedElementIds.clear();
        selectedElementIds.add(editingMapElementId);
        closeMapEditor();
    }

    /**
     * 绘制 MAP 参数弹层背景。
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderMapEditorBackground(GuiGraphics graphics) {
        if (!isMapEditorOpen()) {
            return;
        }
        int x = mapEditorX();
        int y = mapEditorY();
        graphics.fill(x, y, x + MAP_EDITOR_WIDTH, y + MAP_EDITOR_HEIGHT, MAP_EDITOR_BACKGROUND_COLOR);
        graphics.renderOutline(x, y, MAP_EDITOR_WIDTH, MAP_EDITOR_HEIGHT, BORDER_COLOR);
    }

    /**
     * 绘制 MAP 参数弹层标签。
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderMapEditorLabels(GuiGraphics graphics) {
        if (!isMapEditorOpen()) {
            return;
        }
        int x = mapEditorX() - leftPos;
        int y = mapEditorY() - topPos;
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.map_editor"), x + 8, y + 7, TEXT_COLOR, LABEL_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.map_input_count"), x + 8, y + 23, MUTED_TEXT_COLOR, LABEL_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.map_output_count"), x + 8, y + 39, MUTED_TEXT_COLOR, LABEL_TEXT_SCALE);
        drawScaledString(graphics, Component.translatable("screen.chipforge.chip.map_table"), x + 8, y + 55, MUTED_TEXT_COLOR, LABEL_TEXT_SCALE);
    }

    /**
     * 判断 MAP 参数弹层是否处于打开状态。
     *
     * @return 打开时返回 true。
     */
    private boolean isMapEditorOpen() {
        return editingMapElementId != null;
    }

    /**
     * 获取 MAP 参数弹层左上角 X 坐标。
     *
     * @return 屏幕 X 坐标。
     */
    private int mapEditorX() {
        return leftPos + CANVAS_LEFT - 28;
    }

    /**
     * 获取 MAP 参数弹层左上角 Y 坐标。
     *
     * @return 屏幕 Y 坐标。
     */
    private int mapEditorY() {
        return topPos + CANVAS_TOP + 16;
    }

    /**
     * 判断鼠标是否位于 MAP 参数弹层内。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 位于弹层内时返回 true。
     */
    private boolean isInsideMapEditor(int mouseX, int mouseY) {
        int x = mapEditorX();
        int y = mapEditorY();
        return mouseX >= x && mouseX < x + MAP_EDITOR_WIDTH && mouseY >= y && mouseY < y + MAP_EDITOR_HEIGHT;
    }

    /**
     * 渲染端口悬浮提示。
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void renderCanvasPortTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        Optional<PortHit> hit = portAt(mouseX, mouseY);
        if (hit.isEmpty()) {
            return;
        }
        setSmallTooltip(Component.translatable(
                "screen.chipforge.chip.port_tooltip",
                portOwnerDisplayName(hit.get()),
                portDisplayName(hit.get()),
                Component.translatable("chipforge.logic.port_direction." + hit.get().direction().name().toLowerCase())
        ), mouseX, mouseY);
    }

    /**
     * 渲染连线悬浮提示。
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void renderWireTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (hoveredWireId == null || portAt(mouseX, mouseY).isPresent()) {
            return;
        }
        setSmallTooltip(Component.translatable("screen.chipforge.chip.wire_tooltip"), mouseX, mouseY);
    }

    /**
     * 设置本帧的小号悬浮提示。
     *
     * @param text 提示内容。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void setSmallTooltip(Component text, int mouseX, int mouseY) {
        if (smallTooltipText != null) {
            return;
        }
        smallTooltipText = text;
        smallTooltipMouseX = mouseX;
        smallTooltipMouseY = mouseY;
    }

    /**
     * 绘制小号悬浮提示。
     *
     * <p>该提示不使用原版 Tooltip 渲染，目的是降低字号并减少对画布连线区域的遮挡。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderSmallTooltip(GuiGraphics graphics) {
        if (smallTooltipText == null) {
            return;
        }
        int tooltipWidth = Math.round(font.width(smallTooltipText) * SMALL_TOOLTIP_SCALE) + 6;
        int tooltipHeight = Math.round(font.lineHeight * SMALL_TOOLTIP_SCALE) + 5;
        int x = Math.min(width - tooltipWidth - 4, smallTooltipMouseX + 8);
        int y = Math.min(height - tooltipHeight - 4, smallTooltipMouseY + 10);
        graphics.fill(x, y, x + tooltipWidth, y + tooltipHeight, 0xEE15171A);
        graphics.renderOutline(x, y, tooltipWidth, tooltipHeight, BORDER_COLOR);
        drawScaledString(graphics, smallTooltipText, x + 3, y + 3, TEXT_COLOR, SMALL_TOOLTIP_SCALE);
    }

    /**
     * 获取端口所属对象的可读名称。
     *
     * <p>GUI 不展示图内 ownerId，因为这些 ID 只服务于连线引用。玩家只需要知道端口属于哪个元件或哪个物理面。</p>
     *
     * @param hit 端口命中结果。
     * @return 可读名称组件。
     */
    private Component portOwnerDisplayName(PortHit hit) {
        Optional<Direction> externalDirection = PortRefs.externalPinDirection(hit.ref().ownerId());
        if (externalDirection.isPresent()) {
            return Component.translatable("screen.chipforge.chip.external_pin_owner", Component.translatable("chipforge.chip.face." + externalDirection.get().getName()));
        }
        return elementById(hit.ref().ownerId())
                .map(element -> Component.translatable("chipforge.logic.element." + element.type().serializedName()))
                .orElseGet(() -> Component.translatable("screen.chipforge.chip.unknown_port_owner"));
    }

    /**
     * 获取端口自身的可读名称。
     *
     * @param hit 端口命中结果。
     * @return 可读端口名称组件。
     */
    private Component portDisplayName(PortHit hit) {
        if (hit.external()) {
            return Component.translatable("screen.chipforge.chip.external_pin_port");
        }
        String portId = hit.ref().portId();
        if (portId.startsWith("in")) {
            return Component.translatable("screen.chipforge.chip.input_port_index", portIndexLabel(portId));
        }
        if (portId.startsWith("out")) {
            return Component.translatable("screen.chipforge.chip.output_port_index", portIndexLabel(portId));
        }
        return Component.literal(portId);
    }

    /**
     * 将端口 ID 尾部数字转换为从 1 开始的显示序号。
     *
     * @param portId 端口 ID，例如 in0、out1 或 out。
     * @return 展示序号，无法解析时返回端口原文。
     */
    private static String portIndexLabel(String portId) {
        String digits = portId.replaceAll("\\D+", "");
        if (digits.isBlank()) {
            return "1";
        }
        try {
            return Integer.toString(Integer.parseInt(digits) + 1);
        } catch (NumberFormatException ignored) {
            return portId;
        }
    }

    /**
     * 判断当前是否有文本输入框获得焦点。
     *
     * @return 任意输入框聚焦时返回 true。
     */
    private boolean isEditBoxFocused() {
        return nameEditBox != null && nameEditBox.isFocused()
                || mapInputCountBox != null && mapInputCountBox.isFocused()
                || mapOutputCountBox != null && mapOutputCountBox.isFocused()
                || mapTableBox != null && mapTableBox.isFocused();
    }

    /**
     * 写入新的草稿逻辑图并刷新派生 UI 状态。
     *
     * @param graph 新的草稿图。
     */
    private void setDraftGraph(LogicGraph graph) {
        draftGraph = graph;
        selectedElementIds.removeIf(elementId -> elementById(elementId).isEmpty());
        if (selectedElementId != null && elementById(selectedElementId).isEmpty()) {
            selectedElementId = null;
        }
        if (selectedWireId != null && draftGraph.wires().stream().noneMatch(wire -> wire.id().equals(selectedWireId))) {
            selectedWireId = null;
        }
        refreshCureButton();
    }

    /**
     * 在图变更前压入撤销快照。
     */
    private void pushUndoSnapshot() {
        if (undoStack.peekLast() != null && undoStack.peekLast().equals(draftGraph)) {
            return;
        }
        undoStack.addLast(draftGraph);
        while (undoStack.size() > MAX_HISTORY_SIZE) {
            undoStack.removeFirst();
        }
        redoStack.clear();
    }

    /**
     * 撤销最近一次逻辑图编辑。
     */
    private void undoGraphEdit() {
        if (undoStack.isEmpty()) {
            return;
        }
        redoStack.addLast(draftGraph);
        setDraftGraph(undoStack.removeLast());
        draggingElementId = null;
        draggingWireStart = null;
        selectingElements = false;
        closeMapEditor();
    }

    /**
     * 重做最近一次撤销的逻辑图编辑。
     */
    private void redoGraphEdit() {
        if (redoStack.isEmpty()) {
            return;
        }
        undoStack.addLast(draftGraph);
        while (undoStack.size() > MAX_HISTORY_SIZE) {
            undoStack.removeFirst();
        }
        setDraftGraph(redoStack.removeLast());
        draggingElementId = null;
        draggingWireStart = null;
        selectingElements = false;
        closeMapEditor();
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
        if (portAt(mouseX, mouseY).isPresent()) {
            return;
        }
        Optional<Direction> inputSignalBar = inputSignalBarAt(mouseX, mouseY);
        if (inputSignalBar.isPresent()) {
            Direction direction = inputSignalBar.get();
            setSmallTooltip(Component.translatable(
                    "screen.chipforge.chip.input_signal_debug_tooltip",
                    Component.translatable("chipforge.chip.face." + direction.getName()),
                    Component.translatable("chipforge.chip.face_mode." + draftFaceConfig.mode(direction).serializedName()),
                    debugInputSignal(direction)
            ), mouseX, mouseY);
            return;
        }
        Optional<Direction> outputSignalBar = outputSignalBarAt(mouseX, mouseY);
        if (outputSignalBar.isPresent()) {
            Direction direction = outputSignalBar.get();
            setSmallTooltip(Component.translatable(
                    "screen.chipforge.chip.output_signal_debug_tooltip",
                    Component.translatable("chipforge.chip.face." + direction.getName()),
                    Component.translatable("chipforge.chip.face_mode." + draftFaceConfig.mode(direction).serializedName()),
                    debugOutputSignal(direction)
            ), mouseX, mouseY);
            return;
        }
        Optional<PinHover> hover = pinAt(mouseX, mouseY);
        if (hover.isEmpty()) {
            return;
        }
        PinHover pinHover = hover.get();
        setSmallTooltip(Component.translatable(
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
     * 命中测试输入/输出面板中的针脚小方块。
     *
     * <p>只有小方块区域会触发输入/输出/禁用切换，方向字母、强度条和数字都不会再改变面配置。</p>
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 命中的针脚节点。
     */
    private Optional<PinHover> pinNodeAt(int mouseX, int mouseY) {
        for (boolean inputPanel : new boolean[]{true, false}) {
            int panelX = leftPos + (inputPanel ? INPUT_PIN_LEFT : OUTPUT_PIN_LEFT);
            int panelY = topPos + PIN_TOP;
            for (Direction direction : Direction.values()) {
                int rowY = panelY + direction.ordinal() * (PIN_ROW_HEIGHT + PIN_ROW_GAP);
                int nodeX = inputPanel ? inputPinNodeX(panelX) : outputPinNodeX(panelX);
                int nodeY = rowY + 3;
                if (mouseX >= nodeX && mouseX < nodeX + PIN_NODE_SIZE && mouseY >= nodeY && mouseY < nodeY + PIN_NODE_SIZE) {
                    return Optional.of(new PinHover(direction, inputPanel));
                }
            }
        }
        return Optional.empty();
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
     * 绘制当前逻辑图中的全部连线。
     *
     * <p>连线使用由起点、水平中点和终点组成的直角折线，命中测试也复用同一套路径计算。
     * 这样后续如果替换为曲线或贝塞尔线，只需要同时替换这组路径方法。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderCanvasWires(GuiGraphics graphics) {
        for (Wire wire : draftGraph.wires()) {
            Optional<PortPoint> from = portScreenPosition(wire.from());
            Optional<PortPoint> to = portScreenPosition(wire.to());
            if (from.isEmpty() || to.isEmpty()) {
                continue;
            }
            int color = Objects.equals(wire.id(), selectedWireId) || Objects.equals(wire.id(), hoveredWireId) ? WIRE_HIGHLIGHT_COLOR : WIRE_COLOR;
            drawWirePath(graphics, from.get().x(), from.get().y(), to.get().x(), to.get().y(), color);
        }
    }

    /**
     * 绘制正在创建的临时连线。
     *
     * <p>预览线从起始端口中心连接到当前鼠标位置，不会修改 draftGraph；只有释放到合法目标端口后才会生成 Wire。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderWireDragPreview(GuiGraphics graphics) {
        if (draggingWireStart == null || !wireDragMoved) {
            return;
        }
        portScreenPosition(draggingWireStart.ref()).ifPresent(start ->
                drawWirePath(graphics, start.x(), start.y(), draggingWireMouseX, draggingWireMouseY, WIRE_PREVIEW_COLOR)
        );
    }

    /**
     * 绘制所有可连线端口节点。
     *
     * <p>元件输入端显示在左侧，元件输出端显示在右侧。物理引脚节点已经由引脚面板绘制，
     * 这里只补内部元件端口，避免玩家不知道从哪里开始拖线。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderCanvasElementPorts(GuiGraphics graphics) {
        for (LogicElement element : draftGraph.elements()) {
            renderElementPorts(graphics, element, ElementDefinitions.get(element.type()).inputPorts(element.params()), PortDirection.INPUT);
            renderElementPorts(graphics, element, ElementDefinitions.get(element.type()).outputPorts(element.params()), PortDirection.OUTPUT);
        }
    }

    /**
     * 绘制单个元件某一方向的端口列表。
     *
     * @param graphics GUI 绘制上下文。
     * @param element 元件实例。
     * @param ports 端口规格列表。
     * @param direction 端口方向。
     */
    private void renderElementPorts(GuiGraphics graphics, LogicElement element, List<PortSpec> ports, PortDirection direction) {
        for (int index = 0; index < ports.size(); index++) {
            PortRef ref = new PortRef(element.id(), ports.get(index).id());
            Optional<PortPoint> point = elementPortScreenPosition(element, direction, index, ports.size());
            if (point.isEmpty()) {
                continue;
            }
            boolean highlighted = portAt(point.get().x(), point.get().y())
                    .map(hit -> hit.ref().equals(ref))
                    .orElse(false);
            int color = direction == PortDirection.INPUT ? ELEMENT_INPUT_PORT_COLOR : ELEMENT_OUTPUT_PORT_COLOR;
            int lineStartX = direction == PortDirection.INPUT ? point.get().x() - 4 : point.get().x();
            int lineEndX = direction == PortDirection.INPUT ? point.get().x() : point.get().x() + 4;
            graphics.fill(lineStartX, point.get().y(), lineEndX + 1, point.get().y() + 1, highlighted ? WIRE_HIGHLIGHT_COLOR : color);
        }
    }

    /**
     * 绘制一条直角连线路径。
     *
     * @param graphics GUI 绘制上下文。
     * @param fromX 起点 X 坐标。
     * @param fromY 起点 Y 坐标。
     * @param toX 终点 X 坐标。
     * @param toY 终点 Y 坐标。
     * @param color ARGB 颜色。
     */
    private static void drawWirePath(GuiGraphics graphics, int fromX, int fromY, int toX, int toY, int color) {
        int midX = (fromX + toX) / 2;
        drawSegment(graphics, fromX, fromY, midX, fromY, color);
        drawSegment(graphics, midX, fromY, midX, toY, color);
        drawSegment(graphics, midX, toY, toX, toY, color);
    }

    /**
     * 绘制一段水平或垂直线段。
     *
     * @param graphics GUI 绘制上下文。
     * @param fromX 起点 X 坐标。
     * @param fromY 起点 Y 坐标。
     * @param toX 终点 X 坐标。
     * @param toY 终点 Y 坐标。
     * @param color ARGB 颜色。
     */
    private static void drawSegment(GuiGraphics graphics, int fromX, int fromY, int toX, int toY, int color) {
        int minX = Math.min(fromX, toX);
        int maxX = Math.max(fromX, toX);
        int minY = Math.min(fromY, toY);
        int maxY = Math.max(fromY, toY);
        graphics.fill(minX, minY, Math.max(minX + 1, maxX + 1), Math.max(minY + 1, maxY + 1), color);
    }

    /**
     * 命中测试当前鼠标下的可连线端口。
     *
     * <p>先检测外部引脚节点，再检测内部元件端口。外部输入面被视为逻辑输出端口，
     * 外部输出面被视为逻辑输入端口，这与执行器的端口方向模型保持一致。</p>
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 命中的端口；没有命中时返回空。
     */
    private Optional<PortHit> portAt(int mouseX, int mouseY) {
        if (!isDraftEditingReady()) {
            return Optional.empty();
        }
        Optional<PortHit> external = externalPortAt(mouseX, mouseY);
        if (external.isPresent()) {
            return external;
        }
        return internalPortAt(mouseX, mouseY);
    }

    /**
     * 命中测试画布内部元件端口。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 命中的内部端口。
     */
    private Optional<PortHit> internalPortAt(int mouseX, int mouseY) {
        if (draftGraph == null) {
            return Optional.empty();
        }
        for (LogicElement element : draftGraph.elements()) {
            ElementDefinition definition = ElementDefinitions.get(element.type());
            Optional<PortHit> input = elementPortAt(mouseX, mouseY, element, definition.inputPorts(element.params()), PortDirection.INPUT);
            if (input.isPresent()) {
                return input;
            }
            Optional<PortHit> output = elementPortAt(mouseX, mouseY, element, definition.outputPorts(element.params()), PortDirection.OUTPUT);
            if (output.isPresent()) {
                return output;
            }
        }
        return Optional.empty();
    }

    /**
     * 将处于启用状态的外部针脚节点转换为连线端口。
     *
     * @param pinHover 被按下的针脚节点。
     * @return 该节点当前可连线时返回端口命中结果。
     */
    private Optional<PortHit> activeExternalPortHit(PinHover pinHover) {
        FaceMode mode = draftFaceConfig.mode(pinHover.direction());
        if (pinHover.inputPanel() && mode == FaceMode.INPUT) {
            return Optional.of(new PortHit(PortRefs.externalPin(pinHover.direction()), PortDirection.OUTPUT, true));
        }
        if (!pinHover.inputPanel() && mode == FaceMode.OUTPUT) {
            return Optional.of(new PortHit(PortRefs.externalPin(pinHover.direction()), PortDirection.INPUT, true));
        }
        return Optional.empty();
    }

    /**
     * 命中测试外部引脚端口。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 命中的外部端口。
     */
    private Optional<PortHit> externalPortAt(int mouseX, int mouseY) {
        if (draftFaceConfig == null) {
            return Optional.empty();
        }
        for (Direction direction : Direction.values()) {
            FaceMode mode = draftFaceConfig.mode(direction);
            if (mode == FaceMode.INPUT) {
                Optional<PortPoint> point = externalPinScreenPosition(direction, true);
                if (point.isPresent() && isNear(mouseX, mouseY, point.get().x(), point.get().y(), PORT_HIT_RADIUS)) {
                    return Optional.of(new PortHit(PortRefs.externalPin(direction), PortDirection.OUTPUT, true));
                }
            }
            if (mode == FaceMode.OUTPUT) {
                Optional<PortPoint> point = externalPinScreenPosition(direction, false);
                if (point.isPresent() && isNear(mouseX, mouseY, point.get().x(), point.get().y(), PORT_HIT_RADIUS)) {
                    return Optional.of(new PortHit(PortRefs.externalPin(direction), PortDirection.INPUT, true));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * 命中测试单个元件的端口列表。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @param element 元件实例。
     * @param ports 端口列表。
     * @param direction 端口方向。
     * @return 命中的端口。
     */
    private Optional<PortHit> elementPortAt(int mouseX, int mouseY, LogicElement element, List<PortSpec> ports, PortDirection direction) {
        for (int index = 0; index < ports.size(); index++) {
            Optional<PortPoint> point = elementPortScreenPosition(element, direction, index, ports.size());
            Optional<ElementBounds> bounds = elementScreenBounds(element);
            if (point.isPresent() && bounds.isPresent() && isInsidePortHitBand(mouseX, mouseY, point.get(), bounds.get(), direction, index, ports.size())) {
                return Optional.of(new PortHit(new PortRef(element.id(), ports.get(index).id()), direction, false));
            }
        }
        return Optional.empty();
    }

    /**
     * 判断鼠标是否命中元件侧边的端口区域。
     *
     * <p>命中区域按端口数量切分为多个纵向带。这样双输入门在默认缩放下也能稳定区分 in0 和 in1；
     * 圆点附近额外保留半径命中，方便玩家在放大后直接点小节点。</p>
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @param point 端口节点中心。
     * @param bounds 元件屏幕矩形。
     * @param direction 端口方向。
     * @param index 端口序号。
     * @param total 同方向端口总数。
     * @return 命中该端口时返回 true。
     */
    private static boolean isInsidePortHitBand(int mouseX, int mouseY, PortPoint point, ElementBounds bounds, PortDirection direction, int index, int total) {
        int bandTop = bounds.top() + Math.round(index * bounds.height() / (float) total);
        int bandBottom = bounds.top() + Math.round((index + 1) * bounds.height() / (float) total);
        int bandLeft = direction == PortDirection.INPUT ? bounds.left() - PORT_HIT_BAND_WIDTH : bounds.right() - 1;
        int bandRight = direction == PortDirection.INPUT ? bounds.left() + PORT_HIT_BAND_WIDTH : bounds.right() + PORT_HIT_BAND_WIDTH;
        boolean inSplitBand = mouseX >= bandLeft && mouseX <= bandRight && mouseY >= bandTop && mouseY < bandBottom;
        if (inSplitBand) {
            return true;
        }
        return total == 1 && isNear(mouseX, mouseY, point.x(), point.y(), PORT_HIT_RADIUS);
    }

    /**
     * 获取端口引用当前的屏幕中心点。
     *
     * @param portRef 端口引用。
     * @return 端口可见时返回屏幕点；元件或端口不可见时返回空。
     */
    private Optional<PortPoint> portScreenPosition(PortRef portRef) {
        if (portRef.isExternalPin()) {
            Optional<Direction> direction = PortRefs.externalPinDirection(portRef.ownerId());
            if (direction.isEmpty()) {
                return Optional.empty();
            }
            FaceMode mode = draftFaceConfig.mode(direction.get());
            if (mode == FaceMode.INPUT) {
                return externalPinScreenPosition(direction.get(), true);
            }
            if (mode == FaceMode.OUTPUT) {
                return externalPinScreenPosition(direction.get(), false);
            }
            return Optional.empty();
        }
        Optional<LogicElement> element = elementById(portRef.ownerId());
        if (element.isEmpty()) {
            return Optional.empty();
        }
        ElementDefinition definition = ElementDefinitions.get(element.get().type());
        Optional<Integer> inputIndex = portIndex(definition.inputPorts(element.get().params()), portRef.portId());
        if (inputIndex.isPresent()) {
            return elementPortScreenPosition(element.get(), PortDirection.INPUT, inputIndex.get(), definition.inputPorts(element.get().params()).size());
        }
        Optional<Integer> outputIndex = portIndex(definition.outputPorts(element.get().params()), portRef.portId());
        if (outputIndex.isPresent()) {
            return elementPortScreenPosition(element.get(), PortDirection.OUTPUT, outputIndex.get(), definition.outputPorts(element.get().params()).size());
        }
        return Optional.empty();
    }

    /**
     * 获取外部引脚节点屏幕中心点。
     *
     * @param direction 物理面方向。
     * @param inputPanel true 表示左侧输入面板，false 表示右侧输出面板。
     * @return 屏幕中心点。
     */
    private Optional<PortPoint> externalPinScreenPosition(Direction direction, boolean inputPanel) {
        int index = direction.ordinal();
        int x = leftPos + (inputPanel ? INPUT_PIN_LEFT : OUTPUT_PIN_LEFT);
        int y = topPos + PIN_TOP + index * (PIN_ROW_HEIGHT + PIN_ROW_GAP);
        int nodeX = inputPanel ? inputPinNodeX(x) : outputPinNodeX(x);
        return Optional.of(new PortPoint(nodeX + PIN_NODE_SIZE / 2, y + 3 + PIN_NODE_SIZE / 2));
    }

    /**
     * 获取元件端口节点屏幕中心点。
     *
     * @param element 元件实例。
     * @param direction 端口方向。
     * @param index 端口序号。
     * @param total 同方向端口总数。
     * @return 端口可见时返回屏幕中心点。
     */
    private Optional<PortPoint> elementPortScreenPosition(LogicElement element, PortDirection direction, int index, int total) {
        int cellSize = currentCanvasCellSize();
        if (!isVisibleCanvasCoordinate(element.x(), canvasOriginX, cellSize) || !isVisibleCanvasCoordinate(element.y(), canvasOriginY, cellSize)) {
            return Optional.empty();
        }
        int padding = canvasElementPadding(cellSize);
        int elementX = leftPos + CANVAS_LEFT + toViewportCoordinate(element.x(), canvasOriginX) * cellSize + padding;
        int elementY = topPos + CANVAS_TOP + toViewportCoordinate(element.y(), canvasOriginY) * cellSize + padding;
        int elementSize = Math.max(2, cellSize - padding * 2);
        int x = direction == PortDirection.INPUT ? elementX : elementX + elementSize;
        int available = Math.max(1, elementSize - 2);
        int y = elementY + 1 + Math.round((index + 1) * available / (float) (total + 1));
        return Optional.of(new PortPoint(x, y));
    }

    /**
     * 查找端口 ID 在端口列表中的序号。
     *
     * @param ports 端口列表。
     * @param portId 端口 ID。
     * @return 找到时返回序号。
     */
    private static Optional<Integer> portIndex(List<PortSpec> ports, String portId) {
        for (int index = 0; index < ports.size(); index++) {
            if (ports.get(index).id().equals(portId)) {
                return Optional.of(index);
            }
        }
        return Optional.empty();
    }

    /**
     * 判断鼠标是否位于指定点的命中半径内。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @param pointX 目标点 X 坐标。
     * @param pointY 目标点 Y 坐标。
     * @param radius 命中半径。
     * @return 鼠标到目标点的矩形距离不超过半径时返回 true。
     */
    private static boolean isNear(int mouseX, int mouseY, int pointX, int pointY, int radius) {
        return Math.abs(mouseX - pointX) <= radius && Math.abs(mouseY - pointY) <= radius;
    }

    /**
     * 完成端口拖拽并尝试创建连线。
     *
     * <p>释放到合法的另一端口时才会写入 Wire。若玩家从输入端开始拖拽，本方法会反向归一化为 output -> input。</p>
     *
     * @param mouseX 释放时鼠标 X 坐标。
     * @param mouseY 释放时鼠标 Y 坐标。
     */
    private void finishWireDrag(int mouseX, int mouseY) {
        Optional<PortHit> target = portAt(mouseX, mouseY);
        if (target.isEmpty() || draggingWireStart == null || target.get().ref().equals(draggingWireStart.ref())) {
            return;
        }
        PortHit first = draggingWireStart;
        PortHit second = target.get();
        PortRef from;
        PortRef to;
        if (first.direction() == PortDirection.OUTPUT && second.direction() == PortDirection.INPUT) {
            from = first.ref();
            to = second.ref();
        } else if (first.direction() == PortDirection.INPUT && second.direction() == PortDirection.OUTPUT) {
            from = second.ref();
            to = first.ref();
        } else {
            return;
        }
        if (hasIncomingWire(to) || hasDuplicateWire(from, to)) {
            return;
        }
        pushUndoSnapshot();
        Wire wire = new Wire("wire-" + UUID.randomUUID(), from, to);
        ArrayList<Wire> changedWires = new ArrayList<>(draftGraph.wires());
        changedWires.add(wire);
        setDraftGraph(new LogicGraph(draftGraph.schemaVersion(), draftGraph.elements(), changedWires));
        selectedWireId = wire.id();
        selectedElementId = null;
        selectedElementIds.clear();
    }

    /**
     * 判断指定输入端口是否已经被连线驱动。
     *
     * @param to 输入端口引用。
     * @return 已存在入线时返回 true。
     */
    private boolean hasIncomingWire(PortRef to) {
        return draftGraph.wires().stream().anyMatch(wire -> wire.to().equals(to));
    }

    /**
     * 判断是否已经存在完全相同的连线。
     *
     * @param from 输出端口。
     * @param to 输入端口。
     * @return 已存在时返回 true。
     */
    private boolean hasDuplicateWire(PortRef from, PortRef to) {
        return draftGraph.wires().stream().anyMatch(wire -> wire.from().equals(from) && wire.to().equals(to));
    }

    /**
     * 根据鼠标位置命中测试连线。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 命中的连线；多条重叠时返回列表后面的连线。
     */
    private Optional<Wire> wireAt(int mouseX, int mouseY) {
        if (draftGraph == null) {
            return Optional.empty();
        }
        for (int index = draftGraph.wires().size() - 1; index >= 0; index--) {
            Wire wire = draftGraph.wires().get(index);
            Optional<PortPoint> from = portScreenPosition(wire.from());
            Optional<PortPoint> to = portScreenPosition(wire.to());
            if (from.isPresent() && to.isPresent() && isNearWirePath(mouseX, mouseY, from.get(), to.get())) {
                return Optional.of(wire);
            }
        }
        return Optional.empty();
    }

    /**
     * 判断鼠标是否接近一条直角连线路径。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @param from 起点。
     * @param to 终点。
     * @return 接近任一线段时返回 true。
     */
    private static boolean isNearWirePath(int mouseX, int mouseY, PortPoint from, PortPoint to) {
        int midX = (from.x() + to.x()) / 2;
        return isNearSegment(mouseX, mouseY, from.x(), from.y(), midX, from.y())
                || isNearSegment(mouseX, mouseY, midX, from.y(), midX, to.y())
                || isNearSegment(mouseX, mouseY, midX, to.y(), to.x(), to.y());
    }

    /**
     * 判断鼠标是否接近水平或垂直线段。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @param fromX 线段起点 X。
     * @param fromY 线段起点 Y。
     * @param toX 线段终点 X。
     * @param toY 线段终点 Y。
     * @return 距离小于命中阈值时返回 true。
     */
    private static boolean isNearSegment(int mouseX, int mouseY, int fromX, int fromY, int toX, int toY) {
        int minX = Math.min(fromX, toX) - WIRE_HIT_DISTANCE;
        int maxX = Math.max(fromX, toX) + WIRE_HIT_DISTANCE;
        int minY = Math.min(fromY, toY) - WIRE_HIT_DISTANCE;
        int maxY = Math.max(fromY, toY) + WIRE_HIT_DISTANCE;
        return mouseX >= minX && mouseX <= maxX && mouseY >= minY && mouseY <= maxY;
    }

    /**
     * 删除指定元件和所有关联连线。
     *
     * @param elementId 元件 ID。
     */
    private void deleteElement(String elementId) {
        deleteElements(Set.of(elementId));
    }

    /**
     * 删除当前选中的画布对象。
     *
     * <p>删除优先级为连线优先，其次元件多选集合，最后主选中元件。这样玩家点中一条线后按 Delete 不会误删附近元件。</p>
     */
    private void deleteSelectedCanvasObjects() {
        if (selectedWireId != null) {
            deleteWire(selectedWireId);
            return;
        }
        if (!selectedElementIds.isEmpty()) {
            deleteElements(Set.copyOf(selectedElementIds));
            return;
        }
        if (selectedElementId != null) {
            deleteElement(selectedElementId);
        }
    }

    /**
     * 批量删除元件和所有关联连线。
     *
     * @param elementIds 待删除的元件 ID 集合。
     */
    private void deleteElements(Set<String> elementIds) {
        Set<String> existingIds = new HashSet<>();
        for (LogicElement element : draftGraph.elements()) {
            if (elementIds.contains(element.id())) {
                existingIds.add(element.id());
            }
        }
        if (existingIds.isEmpty()) {
            return;
        }
        pushUndoSnapshot();
        ArrayList<LogicElement> changedElements = new ArrayList<>();
        for (LogicElement element : draftGraph.elements()) {
            if (!existingIds.contains(element.id())) {
                changedElements.add(element);
            }
        }
        ArrayList<Wire> changedWires = new ArrayList<>();
        for (Wire wire : draftGraph.wires()) {
            if (!existingIds.contains(wire.from().ownerId()) && !existingIds.contains(wire.to().ownerId())) {
                changedWires.add(wire);
            }
        }
        setDraftGraph(new LogicGraph(draftGraph.schemaVersion(), changedElements, changedWires));
        selectedElementId = null;
        selectedElementIds.clear();
        selectedWireId = null;
    }

    /**
     * 删除指定连线。
     *
     * @param wireId 连线 ID。
     */
    private void deleteWire(String wireId) {
        boolean exists = draftGraph.wires().stream().anyMatch(wire -> wire.id().equals(wireId));
        if (!exists) {
            return;
        }
        pushUndoSnapshot();
        ArrayList<Wire> changedWires = new ArrayList<>();
        for (Wire wire : draftGraph.wires()) {
            if (!wire.id().equals(wireId)) {
                changedWires.add(wire);
            }
        }
        setDraftGraph(new LogicGraph(draftGraph.schemaVersion(), draftGraph.elements(), changedWires));
        selectedWireId = null;
    }

    /**
     * 切换单个元件在多选集合中的状态。
     *
     * @param elementId 元件 ID。
     */
    private void toggleElementSelection(String elementId) {
        if (selectedElementIds.contains(elementId)) {
            selectedElementIds.remove(elementId);
        } else {
            selectedElementIds.add(elementId);
            selectedElementId = elementId;
        }
        selectedWireId = null;
        if (selectedElementIds.isEmpty()) {
            selectedElementId = null;
        }
    }

    /**
     * 根据当前框选矩形选择元件。
     */
    private void selectElementsInBox() {
        int left = Math.min(selectionStartMouseX, selectionEndMouseX);
        int right = Math.max(selectionStartMouseX, selectionEndMouseX);
        int top = Math.min(selectionStartMouseY, selectionEndMouseY);
        int bottom = Math.max(selectionStartMouseY, selectionEndMouseY);
        selectedElementIds.clear();
        for (LogicElement element : draftGraph.elements()) {
            Optional<ElementBounds> bounds = elementScreenBounds(element);
            if (bounds.isPresent() && intersects(bounds.get(), left, top, right, bottom)) {
                selectedElementIds.add(element.id());
                selectedElementId = element.id();
            }
        }
        if (selectedElementIds.isEmpty()) {
            selectedElementId = null;
        }
        selectedWireId = null;
    }

    /**
     * 绘制当前框选矩形。
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderSelectionBox(GuiGraphics graphics) {
        if (!selectingElements) {
            return;
        }
        int left = Math.min(selectionStartMouseX, selectionEndMouseX);
        int right = Math.max(selectionStartMouseX, selectionEndMouseX);
        int top = Math.min(selectionStartMouseY, selectionEndMouseY);
        int bottom = Math.max(selectionStartMouseY, selectionEndMouseY);
        graphics.fill(left, top, right, bottom, SELECTION_BOX_FILL_COLOR);
        graphics.renderOutline(left, top, Math.max(1, right - left), Math.max(1, bottom - top), SELECTION_BOX_BORDER_COLOR);
    }

    /**
     * 判断元素矩形是否和框选矩形相交。
     *
     * @param bounds 元件屏幕矩形。
     * @param left 框选左边界。
     * @param top 框选上边界。
     * @param right 框选右边界。
     * @param bottom 框选下边界。
     * @return 相交时返回 true。
     */
    private static boolean intersects(ElementBounds bounds, int left, int top, int right, int bottom) {
        return bounds.right() >= left && bounds.left() <= right && bounds.bottom() >= top && bounds.top() <= bottom;
    }

    /**
     * 查找指定 ID 的元件。
     *
     * @param elementId 元件 ID。
     * @return 找到时返回元件。
     */
    private Optional<LogicElement> elementById(String elementId) {
        return draftGraph.elements().stream()
                .filter(element -> element.id().equals(elementId))
                .findFirst();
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
        for (String elementId : selectedElementIds) {
            if (elementId.equals(selectedElementId)) {
                continue;
            }
            elementById(elementId).flatMap(this::elementScreenBounds).ifPresent(bounds ->
                    graphics.renderOutline(bounds.left(), bounds.top(), bounds.width(), bounds.height(), MULTI_SELECTED_ELEMENT_COLOR)
            );
        }
        selectedElement().ifPresent(element -> {
            elementScreenBounds(element).ifPresent(bounds ->
                    graphics.renderOutline(bounds.left(), bounds.top(), bounds.width(), bounds.height(), SELECTED_CANVAS_ELEMENT_COLOR)
            );
        });
        graphics.disableScissor();
    }

    /**
     * 获取元件当前在屏幕上的矩形。
     *
     * @param element 元件实例。
     * @return 元件可见时返回矩形。
     */
    private Optional<ElementBounds> elementScreenBounds(LogicElement element) {
        int cellSize = currentCanvasCellSize();
        if (!isVisibleCanvasCoordinate(element.x(), canvasOriginX, cellSize) || !isVisibleCanvasCoordinate(element.y(), canvasOriginY, cellSize)) {
            return Optional.empty();
        }
        int elementX = leftPos + CANVAS_LEFT + toViewportCoordinate(element.x(), canvasOriginX) * cellSize + 1;
        int elementY = topPos + CANVAS_TOP + toViewportCoordinate(element.y(), canvasOriginY) * cellSize + 1;
        int elementSize = Math.max(2, Math.min(cellSize - 2, CANVAS_SIZE));
        return Optional.of(new ElementBounds(elementX, elementY, elementX + elementSize, elementY + elementSize));
    }

    /**
     * 绘制鼠标悬停格并显示坐标提示。
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void renderCanvasHover(GuiGraphics graphics, int mouseX, int mouseY) {
        if (draggingWireStart != null || selectingElements || portAt(mouseX, mouseY).isPresent()) {
            return;
        }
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
        Component selectedElementName = selectedElementType == null
                ? Component.translatable("screen.chipforge.chip.no_pending_element")
                : elementButtonText(selectedElementType);
        setSmallTooltip(Component.translatable("screen.chipforge.chip.canvas_cell", cell.x(), cell.y(), selectedElementName), mouseX, mouseY);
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
        if (!isInsideCanvas(mouseX, mouseY)) {
            return Optional.empty();
        }
        for (int index = draftGraph.elements().size() - 1; index >= 0; index--) {
            LogicElement element = draftGraph.elements().get(index);
            Optional<ElementBounds> bounds = elementScreenBounds(element);
            if (bounds.isPresent()
                    && mouseX >= bounds.get().left()
                    && mouseX <= bounds.get().right()
                    && mouseY >= bounds.get().top()
                    && mouseY <= bounds.get().bottom()) {
                return Optional.of(element);
            }
        }
        return Optional.empty();
    }

    /**
     * 在指定画布坐标放置当前元件库选中的元件。
     *
     * <p>v0.1.0 暂时保持“一格一个元件”的编辑约束。新元件使用 UUID 作为图内 ID，避免玩家反复放置、
     * 移动和保存后出现 ID 冲突；参数先写入空 Map，由 ElementDefinition 在计算或校验阶段应用默认参数。</p>
     *
     * @param targetCell 玩家短点释放时命中的画布逻辑坐标。
     */
    private void placeSelectedElementAt(CanvasCell targetCell) {
        if (selectedElementType == null || isCellOccupiedByAnyElement(targetCell)) {
            return;
        }

        pushUndoSnapshot();
        String elementId = "element-" + UUID.randomUUID();
        ArrayList<LogicElement> changedElements = new ArrayList<>(draftGraph.elements());
        changedElements.add(new LogicElement(elementId, selectedElementType, targetCell.x(), targetCell.y(), Map.of()));
        setDraftGraph(new LogicGraph(draftGraph.schemaVersion(), changedElements, draftGraph.wires()));
        selectedElementId = elementId;
        selectedElementIds.clear();
        selectedElementIds.add(elementId);
        selectedWireId = null;
        selectedElementType = null;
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
        if (draggingElementId == null || dragStartCell == null) {
            return;
        }
        int deltaX = targetCell.x() - dragStartCell.x();
        int deltaY = targetCell.y() - dragStartCell.y();
        if (deltaX == 0 && deltaY == 0) {
            return;
        }
        Set<String> movingIds = selectedElementIds.contains(draggingElementId) ? Set.copyOf(selectedElementIds) : Set.of(draggingElementId);
        if (wouldCollideAfterMove(movingIds, deltaX, deltaY)) {
            return;
        }
        if (!movementUndoRecorded) {
            pushUndoSnapshot();
            movementUndoRecorded = true;
        }

        ArrayList<LogicElement> movedElements = new ArrayList<>(draftGraph.elements().size());
        boolean moved = false;
        for (LogicElement element : draftGraph.elements()) {
            if (movingIds.contains(element.id())) {
                movedElements.add(new LogicElement(element.id(), element.type(), element.x() + deltaX, element.y() + deltaY, element.params()));
                moved = true;
            } else {
                movedElements.add(element);
            }
        }

        if (moved) {
            setDraftGraph(new LogicGraph(draftGraph.schemaVersion(), movedElements, draftGraph.wires()));
            selectedElementId = draggingElementId;
            dragStartCell = targetCell;
        } else {
            draggingElementId = null;
        }
    }

    /**
     * 判断批量移动后是否会撞到未被选中的元件。
     *
     * @param movingIds 正在移动的元件 ID 集合。
     * @param deltaX 横向移动格数。
     * @param deltaY 纵向移动格数。
     * @return 移动目标被未移动元件占用时返回 true。
     */
    private boolean wouldCollideAfterMove(Set<String> movingIds, int deltaX, int deltaY) {
        Set<CanvasCell> occupiedByStaticElements = new HashSet<>();
        for (LogicElement element : draftGraph.elements()) {
            if (!movingIds.contains(element.id())) {
                occupiedByStaticElements.add(new CanvasCell(element.x(), element.y()));
            }
        }
        for (LogicElement element : draftGraph.elements()) {
            if (movingIds.contains(element.id()) && occupiedByStaticElements.contains(new CanvasCell(element.x() + deltaX, element.y() + deltaY))) {
                return true;
            }
        }
        return false;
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
     * 判断目标画布格是否已经有任意元件。
     *
     * @param targetCell 目标画布格。
     * @return 该格已有元件时返回 true。
     */
    private boolean isCellOccupiedByAnyElement(CanvasCell targetCell) {
        return draftGraph.elements().stream()
                .anyMatch(element -> element.x() == targetCell.x() && element.y() == targetCell.y());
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
        return Math.max(1, Math.min(2, cellSize / 6));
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
     * 创建元件库按钮悬浮提示文本。
     *
     * @param elementType 元件类型。
     * @return 展示元件名称和复杂度权重的本地化文本。
     */
    private static Component elementTooltipText(ElementType elementType) {
        return Component.translatable(
                "screen.chipforge.chip.element_tooltip",
                elementButtonText(elementType),
                elementType.complexityWeight()
        );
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
     * 获取物理面的固定识别色。
     *
     * <p>该颜色描述“方块上的哪一个面”，与输入/输出/禁用模式无关。GUI 中所有方向色块都必须使用该方法，
     * 避免后续维护时出现引脚列表、图示和方块贴图三套颜色不一致。</p>
     *
     * @param direction 芯片物理面。
     * @return 与需求和贴图一致的 ARGB 颜色值。
     */
    private static int directionFaceColor(Direction direction) {
        return switch (direction) {
            case DOWN -> FACE_DOWN_COLOR;
            case UP -> FACE_UP_COLOR;
            case NORTH -> FACE_NORTH_COLOR;
            case SOUTH -> FACE_SOUTH_COLOR;
            case WEST -> FACE_WEST_COLOR;
            case EAST -> FACE_EAST_COLOR;
        };
    }

    /**
     * 获取方向色块内部文字颜色。
     *
     * <p>西面使用接近白色的固定色，如果继续绘制白字会不可读，因此只对西面切换为深色文字。</p>
     *
     * @param direction 芯片物理面。
     * @return 能在对应方向色块上保持可读的 ARGB 文本颜色。
     */
    private static int directionTextColor(Direction direction) {
        return direction == Direction.WEST ? 0xFF202124 : TEXT_COLOR;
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
     * 绘制缩放后的左对齐文本。
     *
     * <p>GuiGraphics 的坐标会跟随当前矩阵缩放，因此这里把目标坐标除以缩放比例后再提交给字体渲染，
     * 让最终屏幕位置仍落在调用方传入的坐标上。该方法只用于编辑器内部标签和紧凑控件文本。</p>
     *
     * @param graphics GUI 绘制上下文。
     * @param text 要绘制的文本。
     * @param x 最终屏幕 X 坐标。
     * @param y 最终屏幕 Y 坐标。
     * @param color ARGB 颜色值。
     * @param scale 文本缩放比例。
     */
    private void drawScaledString(GuiGraphics graphics, Component text, int x, int y, int color, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().scale(scale, scale);
        graphics.drawString(font, text, Math.round(x / scale), Math.round(y / scale), color, false);
        graphics.pose().popMatrix();
    }

    /**
     * 绘制缩放后的居中文本。
     *
     * <p>按钮和滑块仍保留原版贴图，仅把文字按控件中心重新定位并缩放，避免在小高度控件中出现文字拥挤或截断。</p>
     *
     * @param graphics GUI 绘制上下文。
     * @param text 要绘制的文本。
     * @param centerX 最终文本中心 X 坐标。
     * @param y 最终文本顶部 Y 坐标。
     * @param color ARGB 颜色值。
     * @param scale 文本缩放比例。
     */
    private void drawScaledCenteredString(GuiGraphics graphics, Component text, int centerX, int y, int color, float scale) {
        int textWidth = font.width(text.getVisualOrderText());
        int drawX = centerX - Math.round(textWidth * scale / 2.0F);
        drawScaledString(graphics, text, drawX, y, color, scale);
    }

    /**
     * 只缩小文字的紧凑按钮。
     *
     * <p>该按钮复用原版按钮背景和点击/键盘行为，避免自绘按钮破坏 Minecraft 的可访问性和声音反馈。
     * 覆盖渲染内容只是为了在编辑器底栏中放下较长中文按钮文案。</p>
     */
    private final class CompactTextButton extends Button {
        /**
         * 构造紧凑文本按钮。
         *
         * @param x 控件左上角 X 坐标。
         * @param y 控件左上角 Y 坐标。
         * @param width 控件宽度。
         * @param height 控件高度。
         * @param message 按钮显示文案。
         * @param onPress 点击回调。
         */
        private CompactTextButton(int x, int y, int width, int height, Component message, OnPress onPress) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        }

        /**
         * 绘制按钮背景和缩放后的居中文案。
         *
         * @param graphics GUI 绘制上下文。
         * @param mouseX 鼠标 X 坐标。
         * @param mouseY 鼠标 Y 坐标。
         * @param partialTick 局部 Tick。
         */
        @Override
        protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            renderDefaultSprite(graphics);
            int textY = getY() + Math.max(1, Math.round((getHeight() - font.lineHeight * BUTTON_TEXT_SCALE) / 2.0F));
            drawScaledCenteredString(graphics, getMessage(), getX() + getWidth() / 2, textY, getFGColor(), BUTTON_TEXT_SCALE);
        }
    }

    /**
     * 阈值滑块控件。
     *
     * <p>滑块把 1-15 的整数阈值映射到 AbstractSliderButton 的 0.0-1.0 连续值。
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

        /**
         * 绘制更细的阈值滑块和缩放后的阈值文本。
         *
         * <p>默认滑块会用原版字号绘制文本，在 12 像素高度内非常拥挤。这里只重绘文本层，
         * 滑块背景和手柄仍使用原版资源，保证交互反馈一致。</p>
         *
         * @param graphics GUI 绘制上下文。
         * @param mouseX 鼠标 X 坐标。
         * @param mouseY 鼠标 Y 坐标。
         * @param partialTick 局部 Tick。
         */
        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, getSprite(), getX(), getY(), getWidth(), getHeight(), ARGB.white(alpha));
            graphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    getHandleSprite(),
                    getX() + (int) (value * (getWidth() - 8)),
                    getY(),
                    8,
                    getHeight(),
                    ARGB.white(alpha)
            );
            int textY = getY() + Math.max(1, Math.round((getHeight() - font.lineHeight * SLIDER_TEXT_SCALE) / 2.0F));
            drawScaledCenteredString(graphics, getMessage(), getX() + getWidth() / 2, textY, getFGColor(), SLIDER_TEXT_SCALE);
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
     * @return 0.0-1.0 范围内的滑块值，其中 0.0 对应阈值 1。
     */
    private static double normalizeThreshold(int threshold) {
        return (Mth.clamp(threshold, 1, 15) - 1) / 14.0D;
    }

    /**
     * 将滑块标准值转换为整数阈值。
     *
     * @param value 0.0-1.0 范围内的滑块值。
     * @return 1-15 范围内的整数阈值。
     */
    private static int thresholdFromSliderValue(double value) {
        return Mth.clamp(1 + (int) Math.round(value * 14.0D), 1, 15);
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
     * 端口命中结果。
     *
     * <p>该记录把端口引用、逻辑方向和是否外部引脚放在一起，避免拖拽连线时反复解析 ownerId。</p>
     *
     * @param ref 被命中的端口引用。
     * @param direction 该端口在逻辑图中的方向。
     * @param external true 表示芯片物理引脚端口。
     */
    private record PortHit(PortRef ref, PortDirection direction, boolean external) {
    }

    /**
     * 端口屏幕坐标。
     *
     * <p>坐标是当前 GUI 帧内的绝对屏幕像素坐标，只用于绘制和鼠标命中测试。</p>
     *
     * @param x 屏幕 X 坐标。
     * @param y 屏幕 Y 坐标。
     */
    private record PortPoint(int x, int y) {
    }

    /**
     * 元件屏幕矩形。
     *
     * <p>矩形用于多选框相交测试和选中高亮。right/bottom 使用右下边界坐标，不是宽高。</p>
     *
     * @param left 左边界。
     * @param top 上边界。
     * @param right 右边界。
     * @param bottom 下边界。
     */
    private record ElementBounds(int left, int top, int right, int bottom) {
        /**
         * 获取矩形宽度。
         *
         * @return 至少为 1 的宽度。
         */
        private int width() {
            return Math.max(1, right - left);
        }

        /**
         * 获取矩形高度。
         *
         * @return 至少为 1 的高度。
         */
        private int height() {
            return Math.max(1, bottom - top);
        }
    }

}
