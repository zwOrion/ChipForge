package com.github.zworion.logic.model;

/**
 * 逻辑端口方向。
 *
 * <p>校验连线时必须保证输出端只能连接到输入端，不能出现输入连输入或输出连输出。</p>
 */
public enum PortDirection {
    /**
     * 输入端口。
     */
    INPUT,

    /**
     * 输出端口。
     */
    OUTPUT
}
