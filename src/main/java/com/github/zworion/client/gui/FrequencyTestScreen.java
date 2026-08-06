package com.github.zworion.client.gui;

import com.github.zworion.network.payload.UpdateFrequencyTestPayload;
import com.github.zworion.testblock.block.FrequencyTestBlockEntity;
import com.github.zworion.testblock.menu.FrequencyTestMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * 频率测试方块设置界面。
 *
 * <p>该界面只提供两个滑块：发送频率和输出强度。它不展示玩家背包槽位，也不提供额外按钮；
 * 滑块变化会立即通过 C2S payload 同步到服务端，便于玩家站在方块旁实时观察芯片是否超频熔毁。</p>
 */
public final class FrequencyTestScreen extends AbstractContainerScreen<FrequencyTestMenu> {
    /**
     * 面板宽度。
     */
    private static final int PANEL_WIDTH = 180;

    /**
     * 面板高度。
     */
    private static final int PANEL_HEIGHT = 92;

    /**
     * 面板背景色。
     */
    private static final int PANEL_COLOR = 0xEE202124;

    /**
     * 面板边框色。
     */
    private static final int BORDER_COLOR = 0xFF545B64;

    /**
     * 主文本颜色。
     */
    private static final int TEXT_COLOR = 0xFFE8EAED;

    /**
     * 滑块左侧内边距。
     */
    private static final int SLIDER_LEFT = 14;

    /**
     * 滑块宽度。
     */
    private static final int SLIDER_WIDTH = 152;

    /**
     * 滑块高度。
     */
    private static final int SLIDER_HEIGHT = 20;

    /**
     * 当前客户端显示的频率。
     *
     * <p>该值来自菜单初始化数据，滑块变化时先更新本地值再发包；服务端会再次钳制范围。</p>
     */
    private int currentFrequencyPerWindow;

    /**
     * 当前客户端显示的输出强度。
     *
     * <p>该值只用于界面显示和发包，不直接改变本地世界状态。</p>
     */
    private int currentOutputStrength;

    /**
     * 构造频率测试方块设置界面。
     *
     * @param menu 已打开的测试方块菜单。
     * @param playerInventory 玩家背包；当前界面不渲染背包槽位。
     * @param title 界面标题。
     */
    public FrequencyTestScreen(FrequencyTestMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        imageWidth = PANEL_WIDTH;
        imageHeight = PANEL_HEIGHT;
        inventoryLabelY = 10000;
        currentFrequencyPerWindow = menu.initialFrequencyPerWindow();
        currentOutputStrength = menu.initialOutputStrength();
    }

    /**
     * 初始化两个滑块控件。
     */
    @Override
    protected void init() {
        super.init();
        addRenderableWidget(new FrequencySlider(
                leftPos + SLIDER_LEFT,
                topPos + 30,
                SLIDER_WIDTH,
                SLIDER_HEIGHT,
                currentFrequencyPerWindow
        ));
        addRenderableWidget(new StrengthSlider(
                leftPos + SLIDER_LEFT,
                topPos + 58,
                SLIDER_WIDTH,
                SLIDER_HEIGHT,
                currentOutputStrength
        ));
    }

    /**
     * 渲染界面背景和控件提示。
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
    }

    /**
     * 渲染标题文本。
     *
     * @param graphics GUI 绘制上下文。
     * @param mouseX 鼠标 X 坐标。
     * @param mouseY 鼠标 Y 坐标。
     */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 12, 12, TEXT_COLOR, false);
    }

    /**
     * 发送当前两个滑块值到服务端。
     */
    private void sendSettings() {
        ClientPacketDistributor.sendToServer(new UpdateFrequencyTestPayload(
                menu.containerId,
                menu.blockPos(),
                currentFrequencyPerWindow,
                currentOutputStrength
        ));
    }

    /**
     * 频率滑块。
     *
     * <p>滑块把 1-40 次/20 Tick 映射到 0.0-1.0，其中 1-10 采用可见 0101，11-40 采用同 Tick burst。</p>
     */
    private final class FrequencySlider extends AbstractSliderButton {
        /**
         * 构造频率滑块。
         *
         * @param x 控件左上角 X 坐标。
         * @param y 控件左上角 Y 坐标。
         * @param width 控件宽度。
         * @param height 控件高度。
         * @param frequencyPerWindow 初始频率。
         */
        private FrequencySlider(int x, int y, int width, int height, int frequencyPerWindow) {
            super(x, y, width, height, frequencyMessage(frequencyPerWindow), normalizeFrequency(frequencyPerWindow));
        }

        /**
         * 刷新滑块显示文案。
         */
        @Override
        protected void updateMessage() {
            setMessage(frequencyMessage(currentFrequencyPerWindow));
        }

        /**
         * 将滑块值写回客户端状态并同步服务端。
         */
        @Override
        protected void applyValue() {
            int nextFrequency = frequencyFromSliderValue(value);
            if (nextFrequency == currentFrequencyPerWindow) {
                return;
            }
            currentFrequencyPerWindow = nextFrequency;
            updateMessage();
            sendSettings();
        }
    }

    /**
     * 输出强度滑块。
     *
     * <p>滑块把红石强度 0-15 映射到 0.0-1.0，强度为 0 时测试方块保持无输出。</p>
     */
    private final class StrengthSlider extends AbstractSliderButton {
        /**
         * 构造输出强度滑块。
         *
         * @param x 控件左上角 X 坐标。
         * @param y 控件左上角 Y 坐标。
         * @param width 控件宽度。
         * @param height 控件高度。
         * @param outputStrength 初始输出强度。
         */
        private StrengthSlider(int x, int y, int width, int height, int outputStrength) {
            super(x, y, width, height, strengthMessage(outputStrength), normalizeStrength(outputStrength));
        }

        /**
         * 刷新滑块显示文案。
         */
        @Override
        protected void updateMessage() {
            setMessage(strengthMessage(currentOutputStrength));
        }

        /**
         * 将滑块值写回客户端状态并同步服务端。
         */
        @Override
        protected void applyValue() {
            int nextStrength = strengthFromSliderValue(value);
            if (nextStrength == currentOutputStrength) {
                return;
            }
            currentOutputStrength = nextStrength;
            updateMessage();
            sendSettings();
        }
    }

    /**
     * 构造频率滑块文案。
     *
     * @param frequencyPerWindow 当前频率。
     * @return 频率显示文本。
     */
    private static Component frequencyMessage(int frequencyPerWindow) {
        return Component.translatable("screen.chipforge.frequency_test_block.frequency", frequencyPerWindow);
    }

    /**
     * 构造强度滑块文案。
     *
     * @param outputStrength 当前强度。
     * @return 强度显示文本。
     */
    private static Component strengthMessage(int outputStrength) {
        return Component.translatable("screen.chipforge.frequency_test_block.strength", outputStrength);
    }

    /**
     * 将频率转换为滑块值。
     *
     * @param frequencyPerWindow 当前频率。
     * @return 0.0-1.0 范围内的滑块值。
     */
    private static double normalizeFrequency(int frequencyPerWindow) {
        int frequency = FrequencyTestBlockEntity.clampFrequency(frequencyPerWindow);
        return (frequency - FrequencyTestBlockEntity.MIN_FREQUENCY_PER_WINDOW)
                / (double) (FrequencyTestBlockEntity.MAX_FREQUENCY_PER_WINDOW - FrequencyTestBlockEntity.MIN_FREQUENCY_PER_WINDOW);
    }

    /**
     * 将滑块值转换为频率。
     *
     * @param value 0.0-1.0 范围内的滑块值。
     * @return 1-40 范围内的整数频率。
     */
    private static int frequencyFromSliderValue(double value) {
        double normalized = Mth.clamp(value, 0.0D, 1.0D);
        int range = FrequencyTestBlockEntity.MAX_FREQUENCY_PER_WINDOW - FrequencyTestBlockEntity.MIN_FREQUENCY_PER_WINDOW;
        return FrequencyTestBlockEntity.clampFrequency(FrequencyTestBlockEntity.MIN_FREQUENCY_PER_WINDOW + (int) Math.round(normalized * range));
    }

    /**
     * 将输出强度转换为滑块值。
     *
     * @param outputStrength 当前强度。
     * @return 0.0-1.0 范围内的滑块值。
     */
    private static double normalizeStrength(int outputStrength) {
        return FrequencyTestBlockEntity.clampStrength(outputStrength) / (double) FrequencyTestBlockEntity.MAX_OUTPUT_STRENGTH;
    }

    /**
     * 将滑块值转换为输出强度。
     *
     * @param value 0.0-1.0 范围内的滑块值。
     * @return 0-15 范围内的整数强度。
     */
    private static int strengthFromSliderValue(double value) {
        double normalized = Mth.clamp(value, 0.0D, 1.0D);
        return FrequencyTestBlockEntity.clampStrength((int) Math.round(normalized * FrequencyTestBlockEntity.MAX_OUTPUT_STRENGTH));
    }
}
