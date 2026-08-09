package com.github.zworion.client.gui;

import com.github.zworion.network.payload.ClearTestChipBoxCarriedPayload;
import com.github.zworion.network.payload.TakeTestChipPayload;
import com.github.zworion.testchip.menu.TestChipBoxMenu;
import com.github.zworion.testchip.model.TestChipCategory;
import com.github.zworion.testchip.model.TestChipDefinition;
import com.github.zworion.testchip.service.TestChipCatalog;
import com.github.zworion.testchip.service.TestChipItemFactory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 测试芯片箱界面。
 *
 * <p>界面左上提供搜索、分类和预设芯片格子，下方显示玩家背包槽位。玩家点击预设格子时，客户端发送预设 ID，
 * 服务端负责生成真实芯片并放到鼠标 carried stack，玩家随后可以把它放进自己的背包槽位。</p>
 */
public final class TestChipBoxScreen extends AbstractContainerScreen<TestChipBoxMenu> {
    /**
     * 面板宽度。
     */
    private static final int PANEL_WIDTH = 248;

    /**
     * 面板高度。
     */
    private static final int PANEL_HEIGHT = 256;

    /**
     * 面板背景色。
     */
    private static final int PANEL_COLOR = 0xEE1F2328;

    /**
     * 面板边框色。
     */
    private static final int BORDER_COLOR = 0xFF58616B;

    /**
     * 格子背景色。
     */
    private static final int SLOT_COLOR = 0xFF2C333A;

    /**
     * 格子悬停边框色。
     */
    private static final int HOVER_COLOR = 0xFFE6C15A;

    /**
     * 主文本颜色。
     */
    private static final int TEXT_COLOR = 0xFFE8EAED;

    /**
     * 次级文本颜色。
     */
    private static final int MUTED_TEXT_COLOR = 0xFFB8C0C8;

    /**
     * 预设格子大小。
     */
    private static final int SLOT_SIZE = 18;

    /**
     * 预设格子间距。
     */
    private static final int SLOT_GAP = 3;

    /**
     * 预设区列数。
     */
    private static final int GRID_COLUMNS = 5;

    /**
     * 预设网格左上角 X 坐标，使用面板相对坐标。
     */
    private static final int GRID_LEFT = 114;

    /**
     * 预设网格左上角 Y 坐标，使用面板相对坐标。
     */
    private static final int GRID_TOP = 28;

    /**
     * 预设网格可视行数。
     *
     * <p>5 行可以容纳当前 7 类 × 3 等级共 21 个预设，同时不会压到玩家背包分隔线。</p>
     */
    private static final int GRID_VISIBLE_ROWS = 5;

    /**
     * 预设网格可视高度。
     */
    private static final int GRID_VIEW_HEIGHT = GRID_VISIBLE_ROWS * SLOT_SIZE + (GRID_VISIBLE_ROWS - 1) * SLOT_GAP;

    /**
     * 滚动条宽度。
     */
    private static final int SCROLLBAR_WIDTH = 4;

    /**
     * 删除区大小。
     */
    private static final int TRASH_SIZE = 18;

    /**
     * 删除区左上角 X 坐标，使用面板相对坐标。
     *
     * <p>位置放在快捷栏右侧的空白区域，不覆盖玩家背包真实槽位。</p>
     */
    private static final int TRASH_LEFT = 218;

    /**
     * 删除区左上角 Y 坐标，使用面板相对坐标。
     */
    private static final int TRASH_TOP = 232;

    /**
     * 玩家背包标签在 GUI 中的相对 Y 坐标。
     */
    private static final int PLAYER_INVENTORY_LABEL_TOP = 162;

    /**
     * 搜索输入框。
     *
     * <p>搜索只在客户端过滤展示列表，服务端仍以预设 ID 目录校验发放请求。</p>
     */
    private EditBox searchBox;

    /**
     * 当前选中的分类；为 null 时表示全部分类。
     */
    private TestChipCategory selectedCategory;

    /**
     * 预设网格当前滚动行偏移。
     *
     * <p>滚动只改变客户端展示，不进入网络 payload。点击时仍用过滤后的定义 ID 发给服务端校验。</p>
     */
    private int scrollRowOffset;

    /**
     * 构造测试芯片箱界面。
     *
     * @param menu 已打开的测试芯片箱菜单。
     * @param playerInventory 玩家背包；当前界面在下方渲染玩家背包槽位。
     * @param title 界面标题。
     */
    public TestChipBoxScreen(TestChipBoxMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        imageWidth = PANEL_WIDTH;
        imageHeight = PANEL_HEIGHT;
        inventoryLabelX = TestChipBoxMenu.PLAYER_INVENTORY_LEFT;
        inventoryLabelY = PLAYER_INVENTORY_LABEL_TOP;
    }

    /**
     * 初始化搜索框和分类按钮。
     */
    @Override
    protected void init() {
        super.init();
        clearWidgets();
        searchBox = new EditBox(font, leftPos + 12, topPos + 24, 76, 14, Component.translatable("screen.chipforge.test_chip_box.search"));
        searchBox.setMaxLength(32);
        searchBox.setHint(Component.translatable("screen.chipforge.test_chip_box.search"));
        addRenderableWidget(searchBox);
        addCategoryButton(null, 0);
        TestChipCategory[] categories = TestChipCategory.values();
        for (int index = 0; index < categories.length; index++) {
            addCategoryButton(categories[index], index + 1);
        }
    }

    /**
     * 新增一个分类按钮。
     *
     * @param category 目标分类；null 表示全部。
     * @param index 分类按钮序号。
     */
    private void addCategoryButton(TestChipCategory category, int index) {
        Component label = category == null
                ? Component.translatable("screen.chipforge.test_chip_box.category.all")
                : Component.translatable(category.translationKey());
        addRenderableWidget(Button.builder(label, button -> {
                    selectedCategory = category;
                    scrollRowOffset = 0;
                })
                .bounds(leftPos + 12, topPos + 46 + index * 18, 76, 15)
                .build());
    }

    /**
     * 渲染界面、预设芯片格子和悬停提示。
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
        renderDefinitionTooltip(graphics, mouseX, mouseY);
    }

    /**
     * 渲染面板背景。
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
        graphics.fill(leftPos + 104, topPos + 20, leftPos + 105, topPos + imageHeight - 12, BORDER_COLOR);
        graphics.fill(leftPos + 12, topPos + PLAYER_INVENTORY_LABEL_TOP - 8, leftPos + imageWidth - 12, topPos + PLAYER_INVENTORY_LABEL_TOP - 7, BORDER_COLOR);
        renderDefinitions(graphics, mouseX, mouseY);
        renderScrollbar(graphics);
        renderPlayerInventorySlotBackgrounds(graphics);
        renderTrash(graphics, mouseX, mouseY);
    }

    /**
     * 渲染标题和分区文字。
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 12, 10, TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.chipforge.test_chip_box.presets"), 114, 10, MUTED_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("container.inventory"), TestChipBoxMenu.PLAYER_INVENTORY_LEFT, PLAYER_INVENTORY_LABEL_TOP, MUTED_TEXT_COLOR, false);
    }

    /**
     * 渲染过滤后的预设芯片格子。
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void renderDefinitions(GuiGraphics graphics, int mouseX, int mouseY) {
        List<TestChipDefinition> definitions = visibleDefinitions();
        clampScrollRowOffset(definitions);
        int startIndex = scrollRowOffset * GRID_COLUMNS;
        int endIndex = Math.min(definitions.size(), startIndex + GRID_VISIBLE_ROWS * GRID_COLUMNS);
        for (int index = startIndex; index < endIndex; index++) {
            int visibleIndex = index - startIndex;
            int x = gridX(visibleIndex);
            int y = gridY(visibleIndex);
            boolean hovered = mouseX >= x && mouseX < x + SLOT_SIZE && mouseY >= y && mouseY < y + SLOT_SIZE;
            graphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_COLOR);
            graphics.fill(x, y, x + SLOT_SIZE, y + 1, hovered ? HOVER_COLOR : BORDER_COLOR);
            graphics.fill(x, y + SLOT_SIZE - 1, x + SLOT_SIZE, y + SLOT_SIZE, hovered ? HOVER_COLOR : BORDER_COLOR);
            graphics.fill(x, y, x + 1, y + SLOT_SIZE, hovered ? HOVER_COLOR : BORDER_COLOR);
            graphics.fill(x + SLOT_SIZE - 1, y, x + SLOT_SIZE, y + SLOT_SIZE, hovered ? HOVER_COLOR : BORDER_COLOR);

            ItemStack preview = TestChipItemFactory.createPreviewStack(definitions.get(index));
            graphics.renderItem(preview, x + 1, y + 1);
        }
    }

    /**
     * 绘制预设网格滚动条。
     *
     * <p>当前预设数量不超过可视容量时隐藏滚动条。后续新增更多测试芯片后，滚动条会自动按总行数显示。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderScrollbar(GuiGraphics graphics) {
        List<TestChipDefinition> definitions = visibleDefinitions();
        int maxScroll = maxScrollRow(definitions);
        if (maxScroll <= 0) {
            return;
        }
        int x = leftPos + GRID_LEFT + GRID_COLUMNS * SLOT_SIZE + (GRID_COLUMNS - 1) * SLOT_GAP + 6;
        int y = topPos + GRID_TOP;
        graphics.fill(x, y, x + SCROLLBAR_WIDTH, y + GRID_VIEW_HEIGHT, 0xFF14181D);
        int thumbHeight = Math.max(12, GRID_VIEW_HEIGHT * GRID_VISIBLE_ROWS / totalRows(definitions));
        int thumbTravel = GRID_VIEW_HEIGHT - thumbHeight;
        int thumbY = y + Math.round(thumbTravel * (scrollRowOffset / (float) maxScroll));
        graphics.fill(x, thumbY, x + SCROLLBAR_WIDTH, thumbY + thumbHeight, BORDER_COLOR);
    }

    /**
     * 绘制右下角删除区。
     *
     * <p>删除区用于丢弃鼠标指针上的物品，行为类似创造模式物品栏垃圾桶。服务端会再次校验当前菜单。</p>
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void renderTrash(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + TRASH_LEFT;
        int y = topPos + TRASH_TOP;
        boolean hovered = isInsideTrash(mouseX, mouseY);
        int border = hovered ? HOVER_COLOR : BORDER_COLOR;
        graphics.fill(x - 1, y - 1, x + TRASH_SIZE + 1, y + TRASH_SIZE + 1, 0xFF111417);
        graphics.fill(x, y, x + TRASH_SIZE, y + TRASH_SIZE, hovered ? 0xFF3A2830 : SLOT_COLOR);
        graphics.fill(x, y, x + TRASH_SIZE, y + 1, border);
        graphics.fill(x, y + TRASH_SIZE - 1, x + TRASH_SIZE, y + TRASH_SIZE, border);
        graphics.fill(x, y, x + 1, y + TRASH_SIZE, border);
        graphics.fill(x + TRASH_SIZE - 1, y, x + TRASH_SIZE, y + TRASH_SIZE, border);
        graphics.fill(x + 5, y + 6, x + 13, y + 14, 0xFFC9D1D9);
        graphics.fill(x + 4, y + 5, x + 14, y + 6, 0xFFC9D1D9);
        graphics.fill(x + 7, y + 3, x + 11, y + 5, 0xFFC9D1D9);
        graphics.fill(x + 7, y + 8, x + 8, y + 13, 0xFF2C333A);
        graphics.fill(x + 10, y + 8, x + 11, y + 13, 0xFF2C333A);
    }

    /**
     * 绘制玩家背包槽位背景。
     *
     * <p>菜单只添加真实玩家背包槽位，Minecraft 会负责渲染物品和处理点击。这里单独绘制背景框，
     * 让玩家能明确看到鼠标拿到的测试芯片应该放到哪里。</p>
     *
     * @param graphics GUI 绘制上下文。
     */
    private void renderPlayerInventorySlotBackgrounds(GuiGraphics graphics) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                renderInventorySlotBackground(
                        graphics,
                        leftPos + TestChipBoxMenu.PLAYER_INVENTORY_LEFT + column * TestChipBoxMenu.SLOT_SPACING,
                        topPos + TestChipBoxMenu.PLAYER_INVENTORY_TOP + row * TestChipBoxMenu.SLOT_SPACING
                );
            }
        }
        for (int column = 0; column < 9; column++) {
            renderInventorySlotBackground(
                    graphics,
                    leftPos + TestChipBoxMenu.PLAYER_INVENTORY_LEFT + column * TestChipBoxMenu.SLOT_SPACING,
                    topPos + TestChipBoxMenu.HOTBAR_TOP
            );
        }
    }

    /**
     * 绘制单个玩家背包槽位背景。
     *
     * @param graphics GUI 绘制上下文。
     * @param x 槽位左上角 X 坐标。
     * @param y 槽位左上角 Y 坐标。
     */
    private void renderInventorySlotBackground(GuiGraphics graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF111417);
        graphics.fill(x, y, x + 16, y + 16, SLOT_COLOR);
        graphics.fill(x - 1, y - 1, x + 17, y, BORDER_COLOR);
        graphics.fill(x - 1, y + 16, x + 17, y + 17, BORDER_COLOR);
        graphics.fill(x - 1, y - 1, x, y + 17, BORDER_COLOR);
        graphics.fill(x + 16, y - 1, x + 17, y + 17, BORDER_COLOR);
    }

    /**
     * 渲染预设芯片悬停提示。
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void renderDefinitionTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        TestChipDefinition hovered = definitionAt(mouseX, mouseY);
        if (hovered == null) {
            return;
        }
        renderSmallTooltip(
                graphics,
                List.of(Component.translatable(hovered.nameKey()), Component.translatable(hovered.descriptionKey())),
                mouseX,
                mouseY
        );
    }

    /**
     * 自绘预设芯片悬停提示。
     *
     * <p>Minecraft 1.21.11 当前映射下 AbstractContainerScreen 只暴露普通槽位 tooltip 入口。
     * 预设芯片格子不是菜单 Slot，因此这里绘制一个轻量两行提示，避免依赖具体版本的 GuiGraphics tooltip 重载。</p>
     *
     * @param graphics GUI 绘制上下文。
     * @param lines 提示文本行。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    private void renderSmallTooltip(GuiGraphics graphics, List<Component> lines, int mouseX, int mouseY) {
        int width = 0;
        for (Component line : lines) {
            width = Math.max(width, font.width(line));
        }
        int x = mouseX + 10;
        int y = mouseY + 10;
        int height = lines.size() * (font.lineHeight + 2) + 4;
        graphics.fill(x, y, x + width + 8, y + height, 0xF0101010);
        graphics.fill(x, y, x + width + 8, y + 1, BORDER_COLOR);
        graphics.fill(x, y + height - 1, x + width + 8, y + height, BORDER_COLOR);
        graphics.fill(x, y, x + 1, y + height, BORDER_COLOR);
        graphics.fill(x + width + 7, y, x + width + 8, y + height, BORDER_COLOR);
        for (int index = 0; index < lines.size(); index++) {
            graphics.drawString(font, lines.get(index), x + 4, y + 4 + index * (font.lineHeight + 2), index == 0 ? TEXT_COLOR : MUTED_TEXT_COLOR, false);
        }
    }

    /**
     * 处理鼠标点击。
     *
     * @param event 当前 Minecraft 客户端鼠标按键事件，包含鼠标坐标、按钮和修饰键。
     * @param doubleClick true 表示当前点击被 Minecraft 判定为双击。
     * @return 点击到预设格子时返回 true，否则交给父类处理。
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            TestChipDefinition definition = definitionAt((int) event.x(), (int) event.y());
            if (definition != null) {
                takeDefinition(definition, event.hasShiftDown() ? 64 : 1);
                return true;
            }
            if (isInsideTrash((int) event.x(), (int) event.y())) {
                clearCarriedStack();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /**
     * 处理鼠标滚轮。
     *
     * <p>只有鼠标位于预设网格内时才滚动预设列表，避免影响玩家背包槽位或其他控件。</p>
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @param scrollX 横向滚动量。
     * @param scrollY 纵向滚动量。
     * @return 滚动预设区时返回 true。
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isInsideGridViewport((int) mouseX, (int) mouseY)) {
            List<TestChipDefinition> definitions = visibleDefinitions();
            int maxScroll = maxScrollRow(definitions);
            if (maxScroll > 0) {
                scrollRowOffset = Math.max(0, Math.min(maxScroll, scrollRowOffset - (int) Math.signum(scrollY)));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * 请求服务端取出指定预设芯片。
     *
     * @param definition 预设芯片定义。
     * @param count 请求数量。
     */
    private void takeDefinition(TestChipDefinition definition, int count) {
        ClientPacketDistributor.sendToServer(new TakeTestChipPayload(
                menu.containerId,
                menu.blockPos(),
                definition.id(),
                count
        ));
    }

    /**
     * 请求服务端清空鼠标指针上的物品。
     */
    private void clearCarriedStack() {
        ClientPacketDistributor.sendToServer(new ClearTestChipBoxCarriedPayload(menu.containerId, menu.blockPos()));
    }

    /**
     * 根据鼠标坐标查找悬停的预设芯片。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 命中的预设定义；未命中时返回 null。
     */
    private TestChipDefinition definitionAt(int mouseX, int mouseY) {
        List<TestChipDefinition> definitions = visibleDefinitions();
        clampScrollRowOffset(definitions);
        int startIndex = scrollRowOffset * GRID_COLUMNS;
        int endIndex = Math.min(definitions.size(), startIndex + GRID_VISIBLE_ROWS * GRID_COLUMNS);
        for (int index = startIndex; index < endIndex; index++) {
            int visibleIndex = index - startIndex;
            int x = gridX(visibleIndex);
            int y = gridY(visibleIndex);
            if (mouseX >= x && mouseX < x + SLOT_SIZE && mouseY >= y && mouseY < y + SLOT_SIZE) {
                return definitions.get(index);
            }
        }
        return null;
    }

    /**
     * 获取当前搜索和分类过滤后的预设列表。
     *
     * @return 过滤后的定义列表。
     */
    private List<TestChipDefinition> visibleDefinitions() {
        String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        List<TestChipDefinition> visible = new ArrayList<>();
        for (TestChipDefinition definition : TestChipCatalog.all()) {
            if (selectedCategory != null && definition.category() != selectedCategory) {
                continue;
            }
            if (!query.isEmpty()
                    && !definition.id().toLowerCase(Locale.ROOT).contains(query)
                    && !definition.displayName().toLowerCase(Locale.ROOT).contains(query)) {
                continue;
            }
            visible.add(definition);
        }
        return visible;
    }

    /**
     * 约束滚动行偏移不超过当前过滤结果范围。
     *
     * @param definitions 当前过滤后的预设列表。
     */
    private void clampScrollRowOffset(List<TestChipDefinition> definitions) {
        scrollRowOffset = Math.max(0, Math.min(maxScrollRow(definitions), scrollRowOffset));
    }

    /**
     * 计算最大可滚动行。
     *
     * @param definitions 当前过滤后的预设列表。
     * @return 最大滚动行偏移。
     */
    private static int maxScrollRow(List<TestChipDefinition> definitions) {
        return Math.max(0, totalRows(definitions) - GRID_VISIBLE_ROWS);
    }

    /**
     * 计算预设列表总行数。
     *
     * @param definitions 当前过滤后的预设列表。
     * @return 按固定列数排列后的总行数。
     */
    private static int totalRows(List<TestChipDefinition> definitions) {
        return (definitions.size() + GRID_COLUMNS - 1) / GRID_COLUMNS;
    }

    /**
     * 判断鼠标是否位于预设网格可视区域。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 位于预设可视区域时返回 true。
     */
    private boolean isInsideGridViewport(int mouseX, int mouseY) {
        int x = leftPos + GRID_LEFT;
        int y = topPos + GRID_TOP;
        int width = GRID_COLUMNS * SLOT_SIZE + (GRID_COLUMNS - 1) * SLOT_GAP;
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + GRID_VIEW_HEIGHT;
    }

    /**
     * 判断鼠标是否位于删除区。
     *
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     * @return 位于删除区时返回 true。
     */
    private boolean isInsideTrash(int mouseX, int mouseY) {
        int x = leftPos + TRASH_LEFT;
        int y = topPos + TRASH_TOP;
        return mouseX >= x && mouseX < x + TRASH_SIZE && mouseY >= y && mouseY < y + TRASH_SIZE;
    }

    /**
     * 计算指定索引格子的 X 坐标。
     *
     * @param index 预设列表索引。
     * @return 屏幕绝对 X 坐标。
     */
    private int gridX(int index) {
        return leftPos + GRID_LEFT + (index % GRID_COLUMNS) * (SLOT_SIZE + SLOT_GAP);
    }

    /**
     * 计算指定索引格子的 Y 坐标。
     *
     * @param index 预设列表索引。
     * @return 屏幕绝对 Y 坐标。
     */
    private int gridY(int index) {
        return topPos + GRID_TOP + (index / GRID_COLUMNS) * (SLOT_SIZE + SLOT_GAP);
    }
}
