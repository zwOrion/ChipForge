package com.github.zworion.logic.model;

/**
 * 逻辑图中的有向连线。
 *
 * <p>连线必须从输出端口指向输入端口。一个输出端可以扇出到多个输入端，
 * 但一个输入端最多只能被一条连线驱动。</p>
 *
 * @param id 图内唯一连线 ID。
 * @param from 连线起点端口。
 * @param to 连线终点端口。
 */
public record Wire(
        String id,
        PortRef from,
        PortRef to
) {
}
