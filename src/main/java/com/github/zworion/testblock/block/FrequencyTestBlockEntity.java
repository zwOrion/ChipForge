package com.github.zworion.testblock.block;

import com.github.zworion.registry.ModBlockEntities;
import com.github.zworion.runtime.signal.FixedWindowPulseGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * 频率测试方块实体。
 *
 * <p>该实体只服务开发和手工验收：低频段按 0101 可见脉冲输出，高频段按同 Tick burst 输出，
 * 用于同时验证芯片的肉眼可读性和金基芯片的高频上限。它不读取任何输入，也不参与芯片逻辑图；
 * 持久化字段只包含频率和输出强度，方便重启测试世界后继续验证。</p>
 */
public final class FrequencyTestBlockEntity extends BlockEntity {
    /**
     * 频率 NBT 字段名。
     *
     * <p>单位为“20 Tick 窗口内的可见上升沿次数”，发布后改名需要提供数据迁移。</p>
     */
    private static final String FREQUENCY_KEY = "frequencyPerWindow";

    /**
     * 输出强度 NBT 字段名。
     *
     * <p>取值范围为 0-15，对应原版红石强度。</p>
     */
    private static final String STRENGTH_KEY = "outputStrength";

    /**
     * 最小发送频率，单位为次/20 Tick。
     */
    public static final int MIN_FREQUENCY_PER_WINDOW = 1;

    /**
     * 最大发送频率，单位为次/20 Tick。
     *
     * <p>1-10 走可见 0101 模式，11-40 走同 Tick burst 模式。这里保留更高的开发压测频率，
     * 用于把金基芯片稳定推过需求上限并触发熔毁。</p>
     */
    public static final int MAX_FREQUENCY_PER_WINDOW = FixedWindowPulseGenerator.WINDOW_TICKS * 2;

    /**
     * 默认发送频率，单位为次/20 Tick。
     *
     * <p>默认值选择 5，刚好等于铜基芯片上限，玩家调高一档即可触发铜基超频。</p>
     */
    public static final int DEFAULT_FREQUENCY_PER_WINDOW = 5;

    /**
     * 最小红石输出强度。
     */
    public static final int MIN_OUTPUT_STRENGTH = 0;

    /**
     * 最大红石输出强度。
     */
    public static final int MAX_OUTPUT_STRENGTH = 15;

    /**
     * 默认红石输出强度。
     */
    public static final int DEFAULT_OUTPUT_STRENGTH = 15;

    /**
     * 可见脉冲调度器。
     *
     * <p>该对象只保存在内存中，不写入 NBT。频率变化时会重置窗口，避免旧窗口进度污染新频率。</p>
     */
    private final FixedWindowPulseGenerator pulseGenerator = new FixedWindowPulseGenerator();

    /**
     * 高频 burst 的累计预算。
     *
     * <p>每 Tick 累加当前频率，累计到 20 时触发一次或多次瞬时脉冲。
     * 该状态只用于高频测试，不写入 NBT。</p>
     */
    private int pulseBudget;

    /**
     * 当前发送频率。
     *
     * <p>单位为 20 Tick 窗口内的可见上升沿次数，GUI 显示为“次/秒”。修改后需要调用 setChanged。</p>
     */
    private int frequencyPerWindow = DEFAULT_FREQUENCY_PER_WINDOW;

    /**
     * 当前输出红石强度。
     *
     * <p>所有六个方向共享该强度；当方块未处于 lit 脉冲 Tick 或强度为 0 时实际输出为 0。</p>
     */
    private int outputStrength = DEFAULT_OUTPUT_STRENGTH;

    /**
     * 构造频率测试方块实体。
     *
     * @param pos 方块坐标。
     * @param blockState 当前方块状态。
     */
    public FrequencyTestBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.FREQUENCY_TEST_BLOCK.get(), pos, blockState);
    }

    /**
     * 服务端 Tick 入口。
     *
     * <p>每 Tick 根据频率调度器决定是否进入点亮状态。视觉状态变化时同步方块状态并通知六侧邻居，
     * 让相邻芯片或红石元件重新读取本方块输出。</p>
     *
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param state 当前方块状态。
     * @param blockEntity 当前方块实体。
     */
    public static void serverTick(Level level, BlockPos pos, BlockState state, FrequencyTestBlockEntity blockEntity) {
        if (blockEntity.outputStrength <= MIN_OUTPUT_STRENGTH) {
            blockEntity.applyLitState(level, pos, state, false);
            return;
        }
        if (blockEntity.frequencyPerWindow <= 10) {
            boolean nextLit = blockEntity.pulseGenerator.tick(blockEntity.frequencyPerWindow);
            blockEntity.applyLitState(level, pos, state, nextLit);
            return;
        }

        blockEntity.applyLitState(level, pos, state, false);
        blockEntity.pulseBudget += blockEntity.frequencyPerWindow;
        int pulses = blockEntity.pulseBudget / FixedWindowPulseGenerator.WINDOW_TICKS;
        blockEntity.pulseBudget %= FixedWindowPulseGenerator.WINDOW_TICKS;
        for (int i = 0; i < pulses; i++) {
            blockEntity.emitInstantPulse(level, pos);
        }
    }

    /**
     * 获取当前发送频率。
     *
     * @return 20 Tick 窗口内的可见上升沿次数。
     */
    public int frequencyPerWindow() {
        return frequencyPerWindow;
    }

    /**
     * 获取当前输出强度。
     *
     * @return 红石输出强度，范围为 0-15。
     */
    public int outputStrength() {
        return outputStrength;
    }

    /**
     * 获取当前实际红石输出。
     *
     * @return 方块处于点亮 Tick 时返回配置强度，否则返回 0。
     */
    public int redstoneSignal() {
        if (!getBlockState().hasProperty(FrequencyTestBlock.LIT) || !getBlockState().getValue(FrequencyTestBlock.LIT)) {
            return MIN_OUTPUT_STRENGTH;
        }
        return outputStrength;
    }

    /**
     * 更新测试方块配置。
     *
     * <p>服务端 payload 和后续命令/调试入口都应走该方法，集中执行范围钳制、窗口重置、落盘标记和邻居通知。</p>
     *
     * @param frequencyPerWindow 目标发送频率。
     * @param outputStrength 目标输出强度。
     */
    public void setSettings(int frequencyPerWindow, int outputStrength) {
        int normalizedFrequency = clampFrequency(frequencyPerWindow);
        int normalizedStrength = clampStrength(outputStrength);
        if (this.frequencyPerWindow == normalizedFrequency && this.outputStrength == normalizedStrength) {
            return;
        }

        int oldSignal = redstoneSignal();
        if (this.frequencyPerWindow != normalizedFrequency) {
            pulseGenerator.reset();
            pulseBudget = 0;
        }
        this.frequencyPerWindow = normalizedFrequency;
        this.outputStrength = normalizedStrength;
        setChanged();

        if (level != null && !level.isClientSide()) {
            if (normalizedStrength == MIN_OUTPUT_STRENGTH) {
                applyLitState(level, worldPosition, getBlockState(), false);
            }
            if (oldSignal != redstoneSignal()) {
                notifyOutputNeighbors(level, worldPosition);
            }
        }
    }

    /**
     * 将点亮状态写入方块状态。
     *
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param state 当前方块状态。
     * @param lit 是否点亮。
     */
    private void applyLitState(Level level, BlockPos pos, BlockState state, boolean lit) {
        if (!state.hasProperty(FrequencyTestBlock.LIT) || state.getValue(FrequencyTestBlock.LIT) == lit) {
            return;
        }
        level.setBlock(pos, state.setValue(FrequencyTestBlock.LIT, lit), Block.UPDATE_CLIENTS);
        notifyOutputNeighbors(level, pos);
    }

    /**
     * 通知六个方向的邻居重新读取红石信号。
     *
     * @param level 当前世界。
     * @param pos 当前方块坐标。
     */
    private static void notifyOutputNeighbors(Level level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        level.updateNeighborsAt(pos, block);
        for (Direction direction : Direction.values()) {
            level.updateNeighborsAt(pos.relative(direction), block);
        }
    }

    /**
     * 保存测试方块配置。
     *
     * @param output 写入目标。
     */
    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt(FREQUENCY_KEY, frequencyPerWindow);
        output.putInt(STRENGTH_KEY, outputStrength);
    }

    /**
     * 加载测试方块配置。
     *
     * @param input 读取来源。
     */
    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        frequencyPerWindow = clampFrequency(input.getIntOr(FREQUENCY_KEY, DEFAULT_FREQUENCY_PER_WINDOW));
        outputStrength = clampStrength(input.getIntOr(STRENGTH_KEY, DEFAULT_OUTPUT_STRENGTH));
        pulseGenerator.reset();
        pulseBudget = 0;
    }

    /**
     * 归一化发送频率。
     *
     * @param frequencyPerWindow 外部传入的频率。
     * @return 1-40 范围内的安全频率。
     */
    public static int clampFrequency(int frequencyPerWindow) {
        return Math.max(MIN_FREQUENCY_PER_WINDOW, Math.min(MAX_FREQUENCY_PER_WINDOW, frequencyPerWindow));
    }

    /**
     * 输出一次瞬时高频脉冲。
     *
     * <p>该方法在同一 Tick 内先点亮再熄灭，用于让芯片看到两个邻居更新事件，从而记录一次有效激活。
     * 这类 burst 只用于 11-20 的高频测试，不追求肉眼可见的亮灭节奏。</p>
     *
     * @param level 当前世界。
     * @param pos 方块坐标。
     */
    private void emitInstantPulse(Level level, BlockPos pos) {
        BlockState currentState = level.getBlockState(pos);
        applyLitState(level, pos, currentState, true);
        applyLitState(level, pos, level.getBlockState(pos), false);
    }

    /**
     * 归一化输出强度。
     *
     * @param outputStrength 外部传入的强度。
     * @return 0-15 范围内的安全红石强度。
     */
    public static int clampStrength(int outputStrength) {
        return Math.max(MIN_OUTPUT_STRENGTH, Math.min(MAX_OUTPUT_STRENGTH, outputStrength));
    }
}
