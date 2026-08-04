package com.github.zworion.logic.element;

import com.github.zworion.logic.model.ElementType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 固定端口元件定义基类。
 *
 * <p>AND、OR、NOT、ADD、SUB、CMP 等元件端口数量固定，可以复用该基类生成 in0、in1、out 端口规格。</p>
 */
public abstract class FixedPortElementDefinition extends AbstractElementDefinition {
    /**
     * 固定输出端口名称。
     */
    public static final String OUT = "out";

    /**
     * 输入端口数量。
     */
    private final int inputCount;

    /**
     * 输出端口数量。
     */
    private final int outputCount;

    /**
     * 构造固定端口元件定义。
     *
     * @param type 元件类型。
     * @param inputCount 输入端口数量。
     * @param outputCount 输出端口数量。
     */
    protected FixedPortElementDefinition(ElementType type, int inputCount, int outputCount) {
        super(type);
        this.inputCount = inputCount;
        this.outputCount = outputCount;
    }

    /**
     * 获取固定输入端口规格。
     *
     * @param params 元件参数；固定端口元件不使用该参数。
     * @return in0、in1 等必需输入端口。
     */
    @Override
    public List<PortSpec> inputPorts(Map<String, String> params) {
        List<PortSpec> ports = new ArrayList<>();
        for (int index = 0; index < inputCount; index++) {
            ports.add(PortSpec.requiredInput(inputPort(index)));
        }
        return List.copyOf(ports);
    }

    /**
     * 获取固定输出端口规格。
     *
     * @param params 元件参数；固定端口元件不使用该参数。
     * @return 单输出元件返回 out，多输出元件返回 out0、out1 等。
     */
    @Override
    public List<PortSpec> outputPorts(Map<String, String> params) {
        if (outputCount == 1) {
            return List.of(PortSpec.output(OUT));
        }
        List<PortSpec> ports = new ArrayList<>();
        for (int index = 0; index < outputCount; index++) {
            ports.add(PortSpec.output(outputPort(index)));
        }
        return List.copyOf(ports);
    }

    /**
     * 获取固定输入端口名称。
     *
     * @param index 输入端口序号。
     * @return 形如 in0、in1 的端口 ID。
     */
    protected final String inputPort(int index) {
        return "in" + index;
    }

    /**
     * 获取固定输出端口名称。
     *
     * @param index 输出端口序号。
     * @return 形如 out0、out1 的端口 ID。
     */
    protected final String outputPort(int index) {
        return "out" + index;
    }
}
