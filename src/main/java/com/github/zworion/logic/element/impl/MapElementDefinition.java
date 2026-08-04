package com.github.zworion.logic.element.impl;

import com.github.zworion.logic.element.AbstractElementDefinition;
import com.github.zworion.logic.element.ElementEvalContext;
import com.github.zworion.logic.element.PortSpec;
import com.github.zworion.logic.model.ElementType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MAP 映射器定义。
 *
 * <p>MAP 是可配置端口元件，通过输入布尔位串查表得到一个或多个输出强度。
 * 输入信号会先使用芯片全局阈值转换为 0/1，查表结果仍然是 0-15 的红石强度。</p>
 */
public final class MapElementDefinition extends AbstractElementDefinition {
    /**
     * 输入端口数量参数名。
     */
    public static final String INPUT_COUNT = "inputCount";

    /**
     * 输出端口数量参数名。
     */
    public static final String OUTPUT_COUNT = "outputCount";

    /**
     * 映射表参数名。
     *
     * <p>格式为 {@code 位串=输出列表;位串=输出列表}，例如 {@code 10=15,0;11=0,15}。
     * 位串长度必须等于 inputCount，输出列表数量必须等于 outputCount。</p>
     */
    public static final String TABLE = "table";

    /**
     * 默认输入端口数量。
     */
    public static final int DEFAULT_INPUT_COUNT = 1;

    /**
     * 默认输出端口数量。
     */
    public static final int DEFAULT_OUTPUT_COUNT = 1;

    /**
     * MAP 允许的最小输入或输出端口数量。
     */
    public static final int MIN_PORT_COUNT = 1;

    /**
     * MAP 允许的最大输入或输出端口数量。
     */
    public static final int MAX_PORT_COUNT = 8;

    /**
     * 构造 MAP 元件定义。
     */
    public MapElementDefinition() {
        super(ElementType.MAP);
    }

    /**
     * 根据 inputCount 生成输入端口。
     *
     * @param params MAP 参数。
     * @return in0 到 inN 的必需输入端口。
     */
    @Override
    public List<PortSpec> inputPorts(Map<String, String> params) {
        int inputCount = readCount(params, INPUT_COUNT, DEFAULT_INPUT_COUNT);
        List<PortSpec> ports = new ArrayList<>();
        for (int index = 0; index < inputCount; index++) {
            ports.add(PortSpec.requiredInput(inputPort(index)));
        }
        return List.copyOf(ports);
    }

    /**
     * 根据 outputCount 生成输出端口。
     *
     * @param params MAP 参数。
     * @return out0 到 outN 的输出端口。
     */
    @Override
    public List<PortSpec> outputPorts(Map<String, String> params) {
        int outputCount = readCount(params, OUTPUT_COUNT, DEFAULT_OUTPUT_COUNT);
        List<PortSpec> ports = new ArrayList<>();
        for (int index = 0; index < outputCount; index++) {
            ports.add(PortSpec.output(outputPort(index)));
        }
        return List.copyOf(ports);
    }

    /**
     * 校验 MAP 参数。
     *
     * @param params MAP 参数。
     * @return 空列表表示合法；否则包含中文错误信息。
     */
    @Override
    public List<String> validateParams(Map<String, String> params) {
        List<String> errors = new ArrayList<>();
        Integer inputCount = validateCount(params, INPUT_COUNT, DEFAULT_INPUT_COUNT, errors);
        Integer outputCount = validateCount(params, OUTPUT_COUNT, DEFAULT_OUTPUT_COUNT, errors);
        if (inputCount != null && outputCount != null) {
            validateTable(params.getOrDefault(TABLE, ""), inputCount, outputCount, errors);
        }
        return List.copyOf(errors);
    }

    /**
     * 执行 MAP 查表。
     *
     * @param inputs 输入端口信号，使用 in0 到 inN。
     * @param params MAP 参数。
     * @param context 芯片级执行上下文。
     * @return out0 到 outN 输出端口信号；未命中表项时全部输出 0。
     */
    @Override
    public Map<String, Integer> evaluate(Map<String, Integer> inputs, Map<String, String> params, ElementEvalContext context) {
        int inputCount = readCount(params, INPUT_COUNT, DEFAULT_INPUT_COUNT);
        int outputCount = readCount(params, OUTPUT_COUNT, DEFAULT_OUTPUT_COUNT);
        String key = inputKey(inputs, inputCount, context);
        int[] outputs = parseTable(params.getOrDefault(TABLE, ""), inputCount, outputCount).getOrDefault(key, zeroOutputs(outputCount));
        Map<String, Integer> result = new LinkedHashMap<>();
        for (int index = 0; index < outputCount; index++) {
            result.put(outputPort(index), context.clampSignal(outputs[index]));
        }
        return Map.copyOf(result);
    }

    /**
     * 读取并约束端口数量。
     *
     * <p>该方法用于执行路径；校验路径会通过 validateCount 输出中文错误。
     * 如果参数非法，执行路径采用默认值，避免临时编辑状态导致客户端预览崩溃。</p>
     *
     * @param params 元件参数。
     * @param key 参数名。
     * @param defaultValue 默认值。
     * @return 合法范围内的端口数量。
     */
    private static int readCount(Map<String, String> params, String key, int defaultValue) {
        try {
            int count = Integer.parseInt(params.getOrDefault(key, Integer.toString(defaultValue)));
            if (count < MIN_PORT_COUNT || count > MAX_PORT_COUNT) {
                return defaultValue;
            }
            return count;
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    /**
     * 校验端口数量参数。
     *
     * @param params 元件参数。
     * @param key 参数名。
     * @param defaultValue 默认值。
     * @param errors 错误收集列表。
     * @return 合法端口数量；非法时返回 null。
     */
    private static Integer validateCount(Map<String, String> params, String key, int defaultValue, List<String> errors) {
        String rawValue = params.getOrDefault(key, Integer.toString(defaultValue));
        try {
            int count = Integer.parseInt(rawValue);
            if (count < MIN_PORT_COUNT || count > MAX_PORT_COUNT) {
                errors.add(key + " 必须在 1-8 之间");
                return null;
            }
            return count;
        } catch (NumberFormatException exception) {
            errors.add(key + " 必须是整数");
            return null;
        }
    }

    /**
     * 校验映射表参数。
     *
     * @param rawTable 原始映射表字符串。
     * @param inputCount 输入端口数量。
     * @param outputCount 输出端口数量。
     * @param errors 错误收集列表。
     */
    private static void validateTable(String rawTable, int inputCount, int outputCount, List<String> errors) {
        if (rawTable.isBlank()) {
            return;
        }
        for (String entry : rawTable.split(";")) {
            if (entry.isBlank()) {
                continue;
            }
            String[] parts = entry.split("=", 2);
            if (parts.length != 2) {
                errors.add("MAP 映射表项缺少 '=': " + entry);
                continue;
            }
            validateInputKey(parts[0], inputCount, errors);
            validateOutputList(parts[1], outputCount, errors);
        }
    }

    /**
     * 校验映射表输入位串。
     *
     * @param key 输入位串。
     * @param inputCount 输入端口数量。
     * @param errors 错误收集列表。
     */
    private static void validateInputKey(String key, int inputCount, List<String> errors) {
        if (key.length() != inputCount) {
            errors.add("MAP 输入位串长度必须等于 inputCount: " + key);
            return;
        }
        for (int index = 0; index < key.length(); index++) {
            char bit = key.charAt(index);
            if (bit != '0' && bit != '1') {
                errors.add("MAP 输入位串只能包含 0 或 1: " + key);
                return;
            }
        }
    }

    /**
     * 校验映射表输出列表。
     *
     * @param rawOutputs 原始输出列表。
     * @param outputCount 输出端口数量。
     * @param errors 错误收集列表。
     */
    private static void validateOutputList(String rawOutputs, int outputCount, List<String> errors) {
        String[] values = rawOutputs.split(",", -1);
        if (values.length != outputCount) {
            errors.add("MAP 输出列表数量必须等于 outputCount: " + rawOutputs);
            return;
        }
        for (String value : values) {
            try {
                int signal = Integer.parseInt(value.trim());
                if (signal < 0 || signal > 15) {
                    errors.add("MAP 输出强度必须在 0-15 之间: " + value);
                }
            } catch (NumberFormatException exception) {
                errors.add("MAP 输出强度必须是整数: " + value);
            }
        }
    }

    /**
     * 解析映射表。
     *
     * @param rawTable 原始映射表字符串。
     * @param inputCount 输入端口数量。
     * @param outputCount 输出端口数量。
     * @return 输入位串到输出数组的映射。
     */
    private static Map<String, int[]> parseTable(String rawTable, int inputCount, int outputCount) {
        Map<String, int[]> table = new LinkedHashMap<>();
        if (rawTable.isBlank()) {
            return table;
        }
        for (String entry : rawTable.split(";")) {
            String[] parts = entry.split("=", 2);
            if (parts.length != 2 || parts[0].length() != inputCount) {
                continue;
            }
            int[] outputs = parseOutputs(parts[1], outputCount);
            if (outputs.length == outputCount) {
                table.put(parts[0], outputs);
            }
        }
        return table;
    }

    /**
     * 解析单个映射表输出列表。
     *
     * @param rawOutputs 原始输出列表。
     * @param outputCount 输出端口数量。
     * @return 输出强度数组；非法时返回空数组。
     */
    private static int[] parseOutputs(String rawOutputs, int outputCount) {
        String[] values = rawOutputs.split(",", -1);
        if (values.length != outputCount) {
            return new int[0];
        }
        int[] outputs = new int[outputCount];
        for (int index = 0; index < values.length; index++) {
            try {
                outputs[index] = Integer.parseInt(values[index].trim());
            } catch (NumberFormatException exception) {
                return new int[0];
            }
        }
        return outputs;
    }

    /**
     * 根据输入信号生成查表位串。
     *
     * @param inputs 输入端口信号。
     * @param inputCount 输入端口数量。
     * @param context 芯片级执行上下文。
     * @return 由 0/1 组成的输入位串。
     */
    private static String inputKey(Map<String, Integer> inputs, int inputCount, ElementEvalContext context) {
        StringBuilder builder = new StringBuilder(inputCount);
        for (int index = 0; index < inputCount; index++) {
            builder.append(context.isHigh(inputs.getOrDefault(inputPort(index), 0)) ? '1' : '0');
        }
        return builder.toString();
    }

    /**
     * 创建全 0 输出数组。
     *
     * @param outputCount 输出端口数量。
     * @return 长度为 outputCount 的全 0 数组。
     */
    private static int[] zeroOutputs(int outputCount) {
        return new int[outputCount];
    }

    /**
     * 获取 MAP 输入端口名称。
     *
     * @param index 输入端口序号。
     * @return 形如 in0、in1 的端口 ID。
     */
    private static String inputPort(int index) {
        return "in" + index;
    }

    /**
     * 获取 MAP 输出端口名称。
     *
     * @param index 输出端口序号。
     * @return 形如 out0、out1 的端口 ID。
     */
    private static String outputPort(int index) {
        return "out" + index;
    }
}
