package com.github.zworion.registry;

import com.github.zworion.chip.block.LogicChipBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.github.zworion.ChipForge.MODID;

/**
 * 模组 BlockEntity 类型注册入口。
 *
 * <p>芯片、工坊、回收站等需要保存状态的方块都会在这里声明对应 BlockEntityType。</p>
 */
public final class ModBlockEntities {
    /**
     * ChipForge 命名空间下的 BlockEntityType 延迟注册器。
     */
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    /**
     * 初级逻辑芯片 BlockEntityType。
     *
     * <p>该类型只允许绑定初级芯片方块，便于后续调试日志、数据迁移和 GameTest 精确定位等级。</p>
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LogicChipBlockEntity>> BASIC_LOGIC_CHIP = BLOCK_ENTITY_TYPES.register(
            "basic_logic_chip",
            () -> new BlockEntityType<>(LogicChipBlockEntity::new, ModBlocks.BASIC_LOGIC_CHIP.get())
    );

    /**
     * 中级逻辑芯片 BlockEntityType。
     *
     * <p>虽然三个等级共用同一个 Java 类，但注册为独立类型可以保持存档 ID 与玩家看到的方块等级一致。</p>
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LogicChipBlockEntity>> ADVANCED_LOGIC_CHIP = BLOCK_ENTITY_TYPES.register(
            "advanced_logic_chip",
            () -> new BlockEntityType<>(LogicChipBlockEntity::new, ModBlocks.ADVANCED_LOGIC_CHIP.get())
    );

    /**
     * 高级逻辑芯片 BlockEntityType。
     *
     * <p>高级芯片拥有独立注册 ID，后续如果高级芯片需要额外服务端行为，可以在不迁移低等级类型的情况下扩展。</p>
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LogicChipBlockEntity>> ELITE_LOGIC_CHIP = BLOCK_ENTITY_TYPES.register(
            "elite_logic_chip",
            () -> new BlockEntityType<>(LogicChipBlockEntity::new, ModBlocks.ELITE_LOGIC_CHIP.get())
    );

    /**
     * 注册类不允许实例化。
     */
    private ModBlockEntities() {
    }

    /**
     * 将 BlockEntityType 注册器挂载到 NeoForge 模组事件总线。
     *
     * @param eventBus 模组事件总线，必须来自模组构造函数参数。
     */
    public static void register(IEventBus eventBus) {
        BLOCK_ENTITY_TYPES.register(eventBus);
    }
}
