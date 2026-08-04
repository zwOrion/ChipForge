package com.github.zworion.chip.block;

import com.github.zworion.chip.model.BurnReason;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.runtime.signal.SignalVector;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 芯片快照到 BlockEntity 初始运行态的转换测试。
 *
 * <p>这些测试不依赖真实世界和方块实体生命周期，只固定转换模型的纯领域约束：
 * 快照进入 BlockEntity 时必须丢弃旧输出、重新建立输入基线，并由芯片状态决定是否需要后续重算输出。</p>
 */
class ChipBlockEntityStateTest {
    /**
     * 草稿芯片进入 BlockEntity 时应保持静态快照，但运行态输出归零且不要求重算。
     */
    @Test
    void draftSnapshotConvertsToZeroOutputWithoutRecompute() {
        ChipSnapshot draft = ChipSnapshot.newDraft(ChipTier.BASIC);

        ChipBlockEntityState state = ChipBlockEntityState.fromSnapshot(draft);

        assertSame(draft, state.snapshot());
        assertEquals(ChipStatus.DRAFT, state.snapshot().status());
        assertZeroOutput(state.currentOutput());
        assertFalse(state.inputBaselineReady());
        assertFalse(state.requiresOutputRecompute());
    }

    /**
     * 已固化芯片进入 BlockEntity 时不保留旧输出，但应声明需要在有世界上下文后重新计算输出。
     */
    @Test
    void sealedSnapshotConvertsToZeroOutputAndRequiresRecompute() {
        ChipSnapshot sealed = ChipSnapshot.newDraft(ChipTier.ADVANCED).sealed(0);

        ChipBlockEntityState state = ChipBlockEntityState.fromSnapshot(sealed);

        assertSame(sealed, state.snapshot());
        assertEquals(ChipStatus.SEALED, state.snapshot().status());
        assertZeroOutput(state.currentOutput());
        assertFalse(state.inputBaselineReady());
        assertTrue(state.requiresOutputRecompute());
    }

    /**
     * 熔毁芯片进入 BlockEntity 时应保留 metadata 供回收读取，但运行态固定为不可响应红石。
     */
    @Test
    void burntSnapshotKeepsMetadataButDoesNotRequireRecompute() {
        ChipSnapshot burnt = ChipSnapshot.burntSnapshot(
                ChipSnapshot.newDraft(ChipTier.ELITE).chipId(),
                ChipTier.ELITE,
                12,
                BurnReason.OVERCLOCK
        );

        ChipBlockEntityState state = ChipBlockEntityState.fromSnapshot(burnt);

        assertSame(burnt, state.snapshot());
        assertEquals(ChipStatus.BURNT, state.snapshot().status());
        assertTrue(state.snapshot().burntMetadata().isPresent());
        assertEquals(ChipTier.ELITE, state.snapshot().burntMetadata().get().tier());
        assertEquals(12, state.snapshot().burntMetadata().get().complexity());
        assertEquals(BurnReason.OVERCLOCK, state.snapshot().burntMetadata().get().burnReason());
        assertZeroOutput(state.currentOutput());
        assertFalse(state.inputBaselineReady());
        assertFalse(state.requiresOutputRecompute());
    }

    /**
     * 断言六面输出全部为 0。
     *
     * @param output 待检查的运行时输出快照。
     */
    private static void assertZeroOutput(SignalVector output) {
        for (Direction direction : Direction.values()) {
            assertEquals(SignalVector.MIN_SIGNAL, output.get(direction));
        }
    }
}
