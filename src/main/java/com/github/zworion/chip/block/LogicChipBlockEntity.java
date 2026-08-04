package com.github.zworion.chip.block;

import com.github.zworion.ChipForge;
import com.github.zworion.chip.codec.ChipNbtCodec;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.logic.DefaultLogicGraphEngine;
import com.github.zworion.logic.LogicGraphEngine;
import com.github.zworion.logic.compile.CompiledGraph;
import com.github.zworion.logic.eval.EvaluationResult;
import com.github.zworion.registry.ModBlockEntities;
import com.github.zworion.runtime.signal.SignalVector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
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
        this.snapshot = ChipSnapshot.newDraft(tierFor(blockState));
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
        this.snapshot = snapshot;
        if (snapshot.status() != ChipStatus.SEALED) {
            currentOutput = SignalVector.zero();
        }
        setChanged();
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
        SignalVector nextOutput = computeOutput(level);
        if (nextOutput.equals(currentOutput)) {
            return false;
        }
        currentOutput = nextOutput;
        return true;
    }

    /**
     * 执行一次芯片输出计算。
     *
     * @param level 当前世界。
     * @return 新的六面输出信号；草稿、熔毁或非法图均输出全 0。
     */
    private SignalVector computeOutput(Level level) {
        if (snapshot.status() != ChipStatus.SEALED) {
            return SignalVector.zero();
        }
        try {
            CompiledGraph compiledGraph = LOGIC_ENGINE.compile(snapshot.graph(), snapshot.faceConfig());
            EvaluationResult result = LOGIC_ENGINE.evaluate(compiledGraph, readConfiguredInputs(level), snapshot.threshold());
            return maskOutputsByFaceConfig(result.outputs());
        } catch (RuntimeException exception) {
            ChipForge.LOGGER.warn("逻辑芯片输出计算失败，已将输出降为 0。位置: {}", worldPosition, exception);
            return SignalVector.zero();
        }
    }

    /**
     * 读取六面输入信号。
     *
     * <p>只有配置为 INPUT 的物理面会读取相邻方块信号；输出面和禁用面固定写入 0，
     * 确保它们不参与逻辑图外部输入。</p>
     *
     * @param level 当前世界。
     * @return 六面输入信号快照。
     */
    private SignalVector readConfiguredInputs(Level level) {
        EnumMap<Direction, Integer> inputs = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            int signal = snapshot.faceConfig().mode(direction) == FaceMode.INPUT
                    ? level.getSignal(worldPosition.relative(direction), direction)
                    : SignalVector.MIN_SIGNAL;
            inputs.put(direction, signal);
        }
        return new SignalVector(inputs);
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
        snapshot = ChipNbtCodec.readOrNewDraft(input, tierFor(getBlockState()));
    }

    /**
     * 根据方块状态推断芯片等级。
     *
     * @param blockState 当前方块状态。
     * @return LogicChipBlock 声明的等级；异常状态下安全降级为初级芯片。
     */
    private static ChipTier tierFor(BlockState blockState) {
        if (blockState.getBlock() instanceof LogicChipBlock logicChipBlock) {
            return logicChipBlock.tier();
        }
        return ChipTier.BASIC;
    }

    /**
     * 根据方块状态选择对应 BlockEntityType。
     *
     * @param blockState 当前方块状态。
     * @return 与芯片等级匹配的已注册 BlockEntityType。
     */
    private static BlockEntityType<?> typeFor(BlockState blockState) {
        return switch (tierFor(blockState)) {
            case BASIC -> ModBlockEntities.BASIC_LOGIC_CHIP.get();
            case ADVANCED -> ModBlockEntities.ADVANCED_LOGIC_CHIP.get();
            case ELITE -> ModBlockEntities.ELITE_LOGIC_CHIP.get();
        };
    }
}
