package com.github.zworion.chip.block;

import com.github.zworion.ChipForge;
import com.github.zworion.chip.codec.ChipNbtCodec;
import com.github.zworion.chip.model.BurnReason;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.logic.DefaultLogicGraphEngine;
import com.github.zworion.logic.LogicGraphEngine;
import com.github.zworion.logic.compile.CompiledGraph;
import com.github.zworion.logic.eval.EvaluationResult;
import com.github.zworion.registry.ModBlockEntities;
import com.github.zworion.runtime.power.PulseWindow;
import com.github.zworion.runtime.signal.SignalVector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.EnumMap;

/**
 * 逻辑芯片 BlockEntity。
 *
 * <p>该对象承载芯片静态配置快照，并负责把快照写入方块实体 NBT。
 * v0.1.0 后续的编辑、固化、红石计算都会围绕该快照进行；运行时频率窗口等动态数据不应写入这里。</p>
 */
public final class LogicChipBlockEntity extends BlockEntity {
    /**
     * 逻辑图执行器。
     *
     * <p>执行器是无世界副作用的纯 Java 服务，可以在所有芯片 BlockEntity 间复用。</p>
     */
    private static final LogicGraphEngine LOGIC_ENGINE = new DefaultLogicGraphEngine();

    /**
     * 当前方块实体持有的芯片静态配置。
     *
     * <p>新放置方块会按方块等级创建默认草稿芯片；从存档加载时会由 NBT 覆盖。
     * 修改该字段后必须调用 setChanged，确保 Minecraft 世界保存能落盘。</p>
     */
    private ChipSnapshot snapshot;

    /**
     * 当前芯片独立的输入脉冲统计窗口。
     *
     * <p>该窗口只存在于内存中，不写入芯片 NBT。它统计的是外部输入信号变化次数，
     * 不统计内部逻辑图里具体元件的触发数量。</p>
     */
    private final PulseWindow pulseWindow = new PulseWindow();

    /**
     * 上一次参与频率判断的输入信号快照。
     *
     * <p>只包含配置为 INPUT 的物理面信号；输出面和禁用面在读取阶段已归零。
     * 它用于判断本次邻居更新是否出现 0 到有效电平的激活沿。</p>
     */
    private SignalVector lastInput = SignalVector.zero();

    /**
     * 上一次输入面相邻方块类型快照。
     *
     * <p>超频统计只应该统计“既有输入面收到红石信号变化”，不能把玩家放置红石线、拉杆、
     * 频率测试方块等拓扑变化本身算作一次激活。这里记录输入面旁边的方块类型，
     * 当类型发生变化时只刷新输入基线，不记录脉冲。</p>
     */
    private EnumMap<Direction, Block> lastInputNeighborBlocks = emptyInputNeighborBlocks();

    /**
     * 最近一次输入面拓扑变化所在的游戏 Tick。
     *
     * <p>原版红石线放置时可能在同一 Tick 内触发多轮形状更新和邻居更新。
     * 一旦某个输入面邻居方块类型发生变化，本 Tick 内后续输入读取都只同步基线，
     * 防止一次放置操作被重复解释成 0 -> 有效电平脉冲。</p>
     */
    private long lastInputTopologyChangeTick = Long.MIN_VALUE;

    /**
     * 是否已经建立输入基线。
     *
     * <p>芯片首次固化、区块加载或从非固化状态切换回来时，第一次读取输入只建立基线，
     * 不计为脉冲，避免把世界加载时已有的红石电平误判为信号变化。</p>
     */
    private boolean inputBaselineReady;

    /**
     * 当前六个物理面的输出信号。
     *
     * <p>这是运行时派生状态，只用于红石查询，不写入芯片静态 NBT。
     * 服务端重启或区块重新加载后会在邻居变化时重新计算。</p>
     */
    private SignalVector currentOutput = SignalVector.zero();

    /**
     * 构造逻辑芯片方块实体。
     *
     * @param pos 方块坐标。
     * @param blockState 当前方块状态；用于从 LogicChipBlock 推断芯片等级。
     */
    public LogicChipBlockEntity(BlockPos pos, BlockState blockState) {
        super(typeFor(blockState), pos, blockState);
        applySnapshot(ChipSnapshot.newDraft(tierFor(blockState)), false);
    }

    /**
     * 获取当前芯片快照。
     *
     * @return 当前静态配置快照。
     */
    public ChipSnapshot snapshot() {
        return snapshot;
    }

    /**
     * 替换芯片快照并标记方块实体已变更。
     *
     * @param snapshot 新的芯片静态配置。
     */
    public void setSnapshot(ChipSnapshot snapshot) {
        applySnapshot(snapshot, true);
    }

    /**
     * 将芯片静态快照转换并应用到当前 BlockEntity 运行态。
     *
     * <p>ChipSnapshot 不携带红石输出、输入基线和频率窗口。每次应用新快照时都必须丢弃这些派生运行态，
     * 避免调整、重新固化、从物品放置或从 NBT 加载时沿用旧输出。</p>
     *
     * @param snapshot 要应用的芯片静态快照。
     * @param markChanged 是否调用 setChanged；构造和加载阶段由 Minecraft 生命周期负责，普通服务端操作需要主动标记。
     */
    private void applySnapshot(ChipSnapshot snapshot, boolean markChanged) {
        ChipBlockEntityState state = ChipBlockEntityState.fromSnapshot(snapshot);
        this.snapshot = state.snapshot();
        currentOutput = state.currentOutput();
        resetRuntimePulseState();
        inputBaselineReady = state.inputBaselineReady();
        if (markChanged) {
            setChanged();
            syncVisualBlockState();
        }
    }

    /**
     * 将 BlockEntity 中的芯片快照同步到方块状态，驱动客户端模型贴图刷新。
     *
     * <p>方块状态只缓存 burnt 和六面 FaceMode，用于资源系统选择模型；真正的芯片配置仍以 snapshot/NBT 为准。
     * 这里只在服务端普通状态变更路径执行，避免客户端自行写世界，也避免加载阶段在 level 尚未绑定时触发方块状态更新。</p>
     */
    private void syncVisualBlockState() {
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState currentState = getBlockState();
        if (!(currentState.getBlock() instanceof LogicChipBlock)) {
            return;
        }
        BlockState visualState = LogicChipBlock.visualStateForSnapshot(currentState, snapshot);
        if (visualState.equals(currentState)) {
            return;
        }
        level.setBlock(worldPosition, visualState, Block.UPDATE_CLIENTS);
    }

    /**
     * 读取指定物理面的输出信号。
     *
     * <p>只有已固化芯片且该面配置为输出时才返回运行时输出；草稿、熔毁、输入面和禁用面都固定为 0。</p>
     *
     * @param face 玩家看到的芯片物理面方向。
     * @return 该面输出红石强度，范围为 0-15。
     */
    public int outputSignal(Direction face) {
        if (snapshot.status() != ChipStatus.SEALED || snapshot.faceConfig().mode(face) != FaceMode.OUTPUT) {
            return SignalVector.MIN_SIGNAL;
        }
        return currentOutput.get(face);
    }

    /**
     * 根据当前邻居红石信号重新计算芯片输出。
     *
     * <p>该方法只在服务端调用。它按六面配置读取输入面，执行已固化芯片的逻辑图，
     * 并比较新旧输出。返回值用于方块层决定是否通知邻居，避免输出未变化时重复触发红石更新。
     * 输出值属于可重新计算的运行时派生状态，不写入芯片 NBT，因此这里不会调用 setChanged。</p>
     *
     * @param level 当前世界。
     * @return 输出信号发生变化时返回 true。
     */
    public boolean recomputeOutput(Level level) {
        if (snapshot.status() != ChipStatus.SEALED) {
            return clearOutputIfNeeded();
        }

        InputSample inputSample = readConfiguredInputs(level);
        if (shouldBurnForOverclock(inputSample, level.getGameTime())) {
            return burn(BurnReason.OVERCLOCK);
        }

        SignalVector nextOutput = computeOutput(inputSample.input());
        if (nextOutput.equals(currentOutput)) {
            return false;
        }
        currentOutput = nextOutput;
        return true;
    }

    /**
     * 在芯片配置变化后重新建立输入基线并立刻重算输出。
     *
     * <p>该入口用于固化、旋转和存档恢复这类“配置变了，但这不是一次新的输入脉冲”的场景。
     * 它不会把当前输入变化记入频率窗口，只会把当前输入当成新的基线并立即计算输出，
     * 让已固化芯片在配置变化后马上恢复对外供电。</p>
     *
     * @param level 当前世界。
     * @return 输出信号发生变化时返回 true。
     */
    public boolean refreshOutputAfterConfigurationChange(Level level) {
        if (snapshot.status() != ChipStatus.SEALED) {
            return clearOutputIfNeeded();
        }

        InputSample inputSample = readConfiguredInputs(level);
        lastInput = inputSample.input();
        lastInputNeighborBlocks = inputSample.neighborBlocks();
        inputBaselineReady = true;

        SignalVector nextOutput = computeOutput(inputSample.input());
        if (nextOutput.equals(currentOutput)) {
            return false;
        }
        currentOutput = nextOutput;
        return true;
    }

    /**
     * 执行一次芯片输出计算。
     *
     * @param input 已按六面配置读取并归一化的输入信号快照。
     * @return 新的六面输出信号；草稿、熔毁或非法图均输出全 0。
     */
    private SignalVector computeOutput(SignalVector input) {
        try {
            CompiledGraph compiledGraph = LOGIC_ENGINE.compile(snapshot.graph(), snapshot.faceConfig());
            EvaluationResult result = LOGIC_ENGINE.evaluate(compiledGraph, input, snapshot.threshold());
            return maskOutputsByFaceConfig(result.outputs());
        } catch (RuntimeException exception) {
            ChipForge.LOGGER.warn("逻辑芯片输出计算失败，已将输出降为 0。位置: {}", worldPosition, exception);
            return SignalVector.zero();
        }
    }

    /**
     * 根据输入有效激活次数判断是否需要因超频熔毁。
     *
     * <p>需求定义只统计“输入端从 0 进入有效电平”的次数。下降沿、有效电平之间的强度变化、
     * 输出面和禁用面变化都不计入超频窗口。同一次邻居更新里即使多个输入面同时激活，也只计 1 次，
     * 因为它们对应同一次外部激活事件。</p>
     *
     * @param inputSample 当前配置输入面的信号和邻居方块快照。
     * @param gameTime 当前服务端游戏时间 Tick。
     * @return 当前 20 Tick 窗口有效激活数超过芯片等级上限时返回 true。
     */
    private boolean shouldBurnForOverclock(InputSample inputSample, long gameTime) {
        SignalVector input = inputSample.input();
        if (!inputBaselineReady) {
            lastInput = input;
            lastInputNeighborBlocks = inputSample.neighborBlocks();
            inputBaselineReady = true;
            return false;
        }

        if (inputNeighborTopologyChanged(inputSample) || lastInputTopologyChangeTick == gameTime) {
            lastInput = input;
            lastInputNeighborBlocks = inputSample.neighborBlocks();
            lastInputTopologyChangeTick = gameTime;
            return false;
        }

        boolean activated = input.hasRisingActivationFrom(lastInput);
        lastInput = input;
        lastInputNeighborBlocks = inputSample.neighborBlocks();
        if (!activated) {
            return false;
        }

        pulseWindow.recordPulse(gameTime);
        return pulseWindow.exceedsLimit(snapshot.tier(), gameTime);
    }

    /**
     * 将芯片转换为指定原因的熔毁状态。
     *
     * <p>熔毁会通过 ChipSnapshot 模型清空逻辑图、面配置等可恢复数据，只保留 tier、复杂度和原因 metadata。
     * 同时清空当前输出并重置运行时频率窗口，保证熔毁芯片立即停止对外供电。</p>
     *
     * @param reason 熔毁原因。
     * @return 始终返回 true，提示方块层通知邻居和客户端刷新输出状态。
     */
    private boolean burn(BurnReason reason) {
        applySnapshot(snapshot.burnt(reason), true);
        return true;
    }

    /**
     * 在非固化状态下清空输出。
     *
     * <p>草稿和熔毁芯片不响应红石。若之前还有运行时输出，需要返回 true 让方块层通知邻居重新读取为 0。</p>
     *
     * @return 输出从非零变为零时返回 true。
     */
    private boolean clearOutputIfNeeded() {
        if (currentOutput.equals(SignalVector.zero())) {
            return false;
        }
        currentOutput = SignalVector.zero();
        resetRuntimePulseState();
        return true;
    }

    /**
     * 重置不进入 NBT 的运行时频率统计状态。
     *
     * <p>状态转换、加载和熔毁都会调用该方法。下一次固化芯片重算输出时会重新建立输入基线。</p>
     */
    private void resetRuntimePulseState() {
        pulseWindow.reset();
        lastInput = SignalVector.zero();
        lastInputNeighborBlocks = emptyInputNeighborBlocks();
        lastInputTopologyChangeTick = Long.MIN_VALUE;
        inputBaselineReady = false;
    }

    /**
     * 读取六面输入信号。
     *
     * <p>只有配置为 INPUT 的物理面会读取相邻方块信号；输出面和禁用面固定写入 0，
     * 确保它们不参与逻辑图外部输入。</p>
     *
     * @param level 当前世界。
     * @return 六面输入信号和输入面邻居方块快照。
     */
    private InputSample readConfiguredInputs(Level level) {
        EnumMap<Direction, Integer> inputs = new EnumMap<>(Direction.class);
        EnumMap<Direction, Block> neighborBlocks = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = worldPosition.relative(direction);
            boolean inputFace = snapshot.faceConfig().mode(direction) == FaceMode.INPUT;
            int signal = inputFace
                    ? level.getSignal(neighborPos, direction)
                    : SignalVector.MIN_SIGNAL;
            inputs.put(direction, signal);
            neighborBlocks.put(direction, inputFace ? level.getBlockState(neighborPos).getBlock() : Blocks.AIR);
        }
        return new InputSample(new SignalVector(inputs), neighborBlocks);
    }

    /**
     * 判断输入面相邻方块类型是否发生变化。
     *
     * <p>该判断只比较配置为 INPUT 的面。输出面和禁用面即使邻居变化，也不应该影响超频统计。
     * 方块类型变化代表玩家在搭建或拆改电路拓扑，调用方应只重建输入基线，不应记录激活次数。</p>
     *
     * @param inputSample 当前输入采样。
     * @return 任一输入面邻居方块类型变化时返回 true。
     */
    private boolean inputNeighborTopologyChanged(InputSample inputSample) {
        for (Direction direction : Direction.values()) {
            if (snapshot.faceConfig().mode(direction) != FaceMode.INPUT) {
                continue;
            }
            if (lastInputNeighborBlocks.getOrDefault(direction, Blocks.AIR) != inputSample.neighborBlocks().get(direction)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 按六面配置过滤逻辑图输出。
     *
     * <p>执行器可能返回六个方向的值，但最终只有 OUTPUT 面能对外供电。
     * 这样可以保证禁用面和输入面不会因为逻辑图错误连线而泄漏红石输出。</p>
     *
     * @param rawOutput 执行器原始输出。
     * @return 只保留输出面的信号快照。
     */
    private SignalVector maskOutputsByFaceConfig(SignalVector rawOutput) {
        EnumMap<Direction, Integer> outputs = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            int signal = snapshot.faceConfig().mode(direction) == FaceMode.OUTPUT
                    ? rawOutput.get(direction)
                    : SignalVector.MIN_SIGNAL;
            outputs.put(direction, signal);
        }
        return new SignalVector(outputs);
    }

    /**
     * 将芯片静态配置保存到方块实体 NBT。
     *
     * @param output 写入目标；1.21.11 之后 BlockEntity 使用 ValueOutput 代替直接写 CompoundTag。
     */
    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        /*
         * 芯片 schema 直接写入 BlockEntity 自定义 NBT 根部。
         * 字段名由 ChipNbtKeys 集中维护，避免 BlockEntity 层产生第二套持久化结构。
         */
        output.store(ChipNbtCodec.write(snapshot));
    }

    /**
     * 从方块实体 NBT 恢复芯片静态配置。
     *
     * @param input 读取来源；1.21.11 之后 BlockEntity 使用 ValueInput 代替直接读 CompoundTag。
     */
    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        applySnapshot(ChipNbtCodec.readOrNewDraft(input, tierFor(getBlockState())), false);
        /*
         * 物品携带 NBT 重新放置或旧区块加载时，方块状态可能仍是默认视觉属性。
         * 这里只把已读取的快照同步到模型缓存，不改变 snapshot 业务数据本身。
         */
        syncVisualBlockState();
        if (level != null && !level.isClientSide()) {
            refreshOutputAfterConfigurationChange(level);
        }
    }

    /**
     * 根据方块状态推断芯片等级。
     *
     * @param blockState 当前方块状态。
     * @return LogicChipBlock 声明的等级；异常状态下安全降级为铜基芯片。
     */
    private static ChipTier tierFor(BlockState blockState) {
        if (blockState.getBlock() instanceof LogicChipBlock logicChipBlock) {
            return logicChipBlock.tier();
        }
        return ChipTier.COPPER;
    }

    /**
     * 根据方块状态选择对应 BlockEntityType。
     *
     * @param blockState 当前方块状态。
     * @return 与芯片等级匹配的已注册 BlockEntityType。
     */
    private static BlockEntityType<?> typeFor(BlockState blockState) {
        return switch (tierFor(blockState)) {
            case COPPER -> ModBlockEntities.COPPER_LOGIC_CHIP.get();
            case IRON -> ModBlockEntities.IRON_LOGIC_CHIP.get();
            case GOLD -> ModBlockEntities.GOLD_LOGIC_CHIP.get();
        };
    }

    /**
     * 创建空的输入邻居方块类型快照。
     *
     * <p>六个方向都填充为空气，避免运行态重置后出现缺失 key。
     * 非输入面也统一使用空气占位，因为它们不参与拓扑变化判定。</p>
     *
     * @return 六个方向都指向空气方块的可变 EnumMap。
     */
    private static EnumMap<Direction, Block> emptyInputNeighborBlocks() {
        EnumMap<Direction, Block> blocks = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            blocks.put(direction, Blocks.AIR);
        }
        return blocks;
    }

    /**
     * 一次输入读取的完整采样结果。
     *
     * <p>信号向量用于逻辑图计算和脉冲判断；邻居方块类型用于区分“电路拓扑变化”和
     * “既有输入源红石电平变化”。该记录只存在于服务端运行时，不进入 NBT。</p>
     *
     * @param input 六面输入信号，非输入面固定为 0。
     * @param neighborBlocks 六面邻居方块类型，非输入面固定为空气。
     */
    private record InputSample(SignalVector input, EnumMap<Direction, Block> neighborBlocks) {
        /**
         * 校验输入采样结果。
         *
         * <p>记录类构造时只做空值检查，方向补齐由 readConfiguredInputs 统一保证。</p>
         */
        private InputSample {
            java.util.Objects.requireNonNull(input, "input");
            java.util.Objects.requireNonNull(neighborBlocks, "neighborBlocks");
        }
    }
}
