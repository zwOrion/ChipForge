package com.github.zworion.testchip.model;

import com.github.zworion.chip.model.ChipSnapshot;

import java.util.Objects;

/**
 * 一个可从测试芯片箱无限取出的预置芯片定义。
 *
 * <p>定义对象保存稳定 ID、展示文本、分类和完整芯片快照。服务端发放时只接受这里登记过的 ID，
 * 避免客户端伪造任意 NBT；同一个定义必须始终返回完全一致的快照，确保取出的测试芯片可以堆叠。</p>
 *
 * @param id 服务端协议和 GUI 使用的稳定预设 ID。
 * @param category 所属筛选分类。
 * @param displayName 写入芯片 NBT 的稳定中文名称。
 * @param nameKey 显示名称语言键。
 * @param descriptionKey 悬停说明语言键。
 * @param snapshot 写入芯片物品 BlockEntity 数据的固化快照。
 */
public record TestChipDefinition(
        String id,
        TestChipCategory category,
        String displayName,
        String nameKey,
        String descriptionKey,
        ChipSnapshot snapshot
) {
    /**
     * 校验并归一化测试芯片定义。
     */
    public TestChipDefinition {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("测试芯片定义 ID 不能为空");
        }
        Objects.requireNonNull(category, "category");
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("测试芯片中文名称不能为空");
        }
        if (nameKey == null || nameKey.isBlank()) {
            throw new IllegalArgumentException("测试芯片名称语言键不能为空");
        }
        if (descriptionKey == null || descriptionKey.isBlank()) {
            throw new IllegalArgumentException("测试芯片说明语言键不能为空");
        }
        Objects.requireNonNull(snapshot, "snapshot");
    }
}
