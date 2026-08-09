package com.github.zworion.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import com.github.zworion.chip.item.ChipRotationToolItem;

import static com.github.zworion.ChipForge.MODID;

/**
 * 模组物品注册入口。
 *
 * <p>该类集中声明 Item 和 BlockItem。复杂交互物品后续应放在对应业务包中实现，再由这里注册。</p>
 */
public final class ModItems {
    /**
     * ChipForge 命名空间下的物品延迟注册器。
     */
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    /*
     * 1.21.11 的 Item.Properties 同样要求在 Item 构造阶段绑定物品 ResourceKey。
     * 芯片方块物品统一使用 registerSimpleBlockItem，让 NeoForge 根据注册名注入 id，
     * 避免普通 Supplier 构造 BlockItem 时出现物品 id 未设置或方块注册值尚未绑定的问题。
     */

    /**
     * 铜基逻辑芯片方块物品。
     *
     * <p>方块物品负责在背包中携带芯片方块；具体芯片 NBT 保留和复制行为会在 5.2 之后接入。</p>
     */
    public static final DeferredItem<BlockItem> COPPER_LOGIC_CHIP = ITEMS.registerSimpleBlockItem(
            "copper_logic_chip",
            ModBlocks.COPPER_LOGIC_CHIP,
            ModItems::chipItemProperties
    );

    /**
     * 铁基逻辑芯片方块物品。
     *
     * <p>当前阶段与普通方块物品一致，后续会承载已编辑芯片的组件或 NBT 数据。</p>
     */
    public static final DeferredItem<BlockItem> IRON_LOGIC_CHIP = ITEMS.registerSimpleBlockItem(
            "iron_logic_chip",
            ModBlocks.IRON_LOGIC_CHIP,
            ModItems::chipItemProperties
    );

    /**
     * 金基逻辑芯片方块物品。
     *
     * <p>金基芯片作为最高等级载体仍保持可堆叠，避免早期测试和创造模式使用成本过高。</p>
     */
    public static final DeferredItem<BlockItem> GOLD_LOGIC_CHIP = ITEMS.registerSimpleBlockItem(
            "gold_logic_chip",
            ModBlocks.GOLD_LOGIC_CHIP,
            ModItems::chipItemProperties
    );

    /**
     * 频率测试方块物品。
     *
     * <p>该物品只进入创造模式物品栏，不提供配方；物品栏模型固定使用未激活状态，避免玩家误解为持续输出。</p>
     */
    public static final DeferredItem<BlockItem> FREQUENCY_TEST_BLOCK = ITEMS.registerSimpleBlockItem(
            "frequency_test_block",
            ModBlocks.FREQUENCY_TEST_BLOCK,
            ModItems::chipItemProperties
    );

    /**
     * 测试芯片箱方块物品。
     *
     * <p>该物品只进入创造模式物品栏和指令获取路径，堆叠上限固定为 1，避免测试工具被当作普通材料批量堆叠。</p>
     */
    public static final DeferredItem<BlockItem> TEST_CHIP_BOX = ITEMS.registerSimpleBlockItem(
            "test_chip_box",
            ModBlocks.TEST_CHIP_BOX,
            () -> new Item.Properties().stacksTo(1)
    );

    /**
     * 建筑师护目镜物品。
     *
     * <p>v0.1.0 只提供基础物品框架；v0.2.0 会扩展为优化区域和框选可视化入口。</p>
     */
    public static final DeferredItem<Item> ARCHITECT_GOGGLES = ITEMS.registerItem(
            "architect_goggles",
            Item::new,
            properties -> properties.stacksTo(1)
    );

    /**
     * 芯片旋转工具。
     *
     * <p>该工具用于把芯片的六面配置围绕点击面顺时针轮转，方便玩家把同一块芯片复用到不同朝向。</p>
     */
    public static final DeferredItem<ChipRotationToolItem> CHIP_ROTATION_TOOL = ITEMS.registerItem(
            "chip_rotation_tool",
            ChipRotationToolItem::new,
            properties -> properties.stacksTo(1)
    );

    /**
     * 注册类不允许实例化。
     */
    private ModItems() {
    }

    /**
     * 将物品注册器挂载到 NeoForge 模组事件总线。
     *
     * @param eventBus 模组事件总线，必须来自模组构造函数参数。
     */
    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }

    /**
     * 创建芯片方块物品通用属性。
     *
     * @return 默认 64 堆叠上限的芯片物品属性。
     */
    private static Item.Properties chipItemProperties() {
        return new Item.Properties().stacksTo(64);
    }
}
