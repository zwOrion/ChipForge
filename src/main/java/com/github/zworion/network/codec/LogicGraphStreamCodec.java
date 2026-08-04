package com.github.zworion.network.codec;

import com.github.zworion.logic.model.ElementType;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.Wire;
import net.minecraft.network.RegistryFriendlyByteBuf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 逻辑图网络编解码工具。
 *
 * <p>该 codec 只负责客户端和服务端之间传输 LogicGraph，不负责校验图是否合法。
 * 保存草稿和固化请求收到图之后，仍必须走服务端 ChipConfigurationValidator 完整校验，避免客户端伪造非法元件或连线。</p>
 */
public final class LogicGraphStreamCodec {
    /**
     * 单次网络提交允许的最大元件数量。
     *
     * <p>v0.1.0 GUI 画布规划为 8x8，64 个元件已经覆盖理论上限。这里留到 128，避免后续局部 UI 扩展立刻破坏协议。</p>
     */
    private static final int MAX_ELEMENTS = 128;

    /**
     * 单次网络提交允许的最大连线数量。
     *
     * <p>该限制用于防止恶意客户端提交过大的图导致服务端内存和校验耗时异常。</p>
     */
    private static final int MAX_WIRES = 512;

    /**
     * 单个元件允许的最大参数数量。
     *
     * <p>当前只有 MAP 元件需要较多参数；64 个参数足够表达 v0.1.0 规划范围内的映射表。</p>
     */
    private static final int MAX_PARAMS = 64;

    /**
     * 元件、连线、端口 ID 的最大网络长度。
     *
     * <p>ID 只用于图内引用，不应携带大量用户文本。超过该长度的数据会在解码阶段被拒绝。</p>
     */
    private static final int MAX_ID_LENGTH = 64;

    /**
     * 元件参数 key 的最大网络长度。
     */
    private static final int MAX_PARAM_KEY_LENGTH = 64;

    /**
     * 元件参数 value 的最大网络长度。
     *
     * <p>MAP 映射表可以用紧凑字符串表达，因此这里给到 256，兼顾功能余量和网络包边界。</p>
     */
    private static final int MAX_PARAM_VALUE_LENGTH = 256;

    /**
     * 工具类不允许实例化。
     */
    private LogicGraphStreamCodec() {
    }

    /**
     * 将逻辑图写入网络缓冲区。
     *
     * @param buffer 目标网络缓冲区。
     * @param graph 要发送的逻辑图。
     */
    public static void write(RegistryFriendlyByteBuf buffer, LogicGraph graph) {
        buffer.writeVarInt(graph.schemaVersion());
        writeElements(buffer, graph.elements());
        writeWires(buffer, graph.wires());
    }

    /**
     * 从网络缓冲区读取逻辑图。
     *
     * @param buffer 来源网络缓冲区。
     * @return 解码后的逻辑图。
     */
    public static LogicGraph read(RegistryFriendlyByteBuf buffer) {
        int schemaVersion = buffer.readVarInt();
        List<LogicElement> elements = readElements(buffer);
        List<Wire> wires = readWires(buffer);
        return new LogicGraph(schemaVersion, elements, wires);
    }

    /**
     * 写入元件列表。
     *
     * @param buffer 目标网络缓冲区。
     * @param elements 元件列表。
     */
    private static void writeElements(RegistryFriendlyByteBuf buffer, List<LogicElement> elements) {
        buffer.writeVarInt(elements.size());
        for (LogicElement element : elements) {
            buffer.writeUtf(element.id(), MAX_ID_LENGTH);
            buffer.writeEnum(element.type());
            buffer.writeVarInt(element.x());
            buffer.writeVarInt(element.y());
            writeParams(buffer, element.params());
        }
    }

    /**
     * 读取元件列表。
     *
     * @param buffer 来源网络缓冲区。
     * @return 解码后的元件列表。
     */
    private static List<LogicElement> readElements(RegistryFriendlyByteBuf buffer) {
        int size = readBoundedSize(buffer, MAX_ELEMENTS, "元素数量超过上限");
        List<LogicElement> elements = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            elements.add(new LogicElement(
                    buffer.readUtf(MAX_ID_LENGTH),
                    buffer.readEnum(ElementType.class),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    readParams(buffer)
            ));
        }
        return elements;
    }

    /**
     * 写入元件参数。
     *
     * @param buffer 目标网络缓冲区。
     * @param params 元件参数。
     */
    private static void writeParams(RegistryFriendlyByteBuf buffer, Map<String, String> params) {
        buffer.writeVarInt(params.size());
        for (Map.Entry<String, String> entry : params.entrySet()) {
            buffer.writeUtf(entry.getKey(), MAX_PARAM_KEY_LENGTH);
            buffer.writeUtf(entry.getValue(), MAX_PARAM_VALUE_LENGTH);
        }
    }

    /**
     * 读取元件参数。
     *
     * @param buffer 来源网络缓冲区。
     * @return 保留网络顺序的参数 Map。
     */
    private static Map<String, String> readParams(RegistryFriendlyByteBuf buffer) {
        int size = readBoundedSize(buffer, MAX_PARAMS, "元件参数数量超过上限");
        Map<String, String> params = new LinkedHashMap<>();
        for (int index = 0; index < size; index++) {
            params.put(buffer.readUtf(MAX_PARAM_KEY_LENGTH), buffer.readUtf(MAX_PARAM_VALUE_LENGTH));
        }
        return params;
    }

    /**
     * 写入连线列表。
     *
     * @param buffer 目标网络缓冲区。
     * @param wires 连线列表。
     */
    private static void writeWires(RegistryFriendlyByteBuf buffer, List<Wire> wires) {
        buffer.writeVarInt(wires.size());
        for (Wire wire : wires) {
            buffer.writeUtf(wire.id(), MAX_ID_LENGTH);
            writePort(buffer, wire.from());
            writePort(buffer, wire.to());
        }
    }

    /**
     * 读取连线列表。
     *
     * @param buffer 来源网络缓冲区。
     * @return 解码后的连线列表。
     */
    private static List<Wire> readWires(RegistryFriendlyByteBuf buffer) {
        int size = readBoundedSize(buffer, MAX_WIRES, "连线数量超过上限");
        List<Wire> wires = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            wires.add(new Wire(
                    buffer.readUtf(MAX_ID_LENGTH),
                    readPort(buffer),
                    readPort(buffer)
            ));
        }
        return wires;
    }

    /**
     * 写入端口引用。
     *
     * @param buffer 目标网络缓冲区。
     * @param portRef 端口引用。
     */
    private static void writePort(RegistryFriendlyByteBuf buffer, PortRef portRef) {
        buffer.writeUtf(portRef.ownerId(), MAX_ID_LENGTH);
        buffer.writeUtf(portRef.portId(), MAX_ID_LENGTH);
    }

    /**
     * 读取端口引用。
     *
     * @param buffer 来源网络缓冲区。
     * @return 解码后的端口引用。
     */
    private static PortRef readPort(RegistryFriendlyByteBuf buffer) {
        return new PortRef(buffer.readUtf(MAX_ID_LENGTH), buffer.readUtf(MAX_ID_LENGTH));
    }

    /**
     * 读取并校验列表长度。
     *
     * @param buffer 来源网络缓冲区。
     * @param max 允许的最大数量。
     * @param message 超限时抛出的错误信息。
     * @return 合法列表长度。
     */
    private static int readBoundedSize(RegistryFriendlyByteBuf buffer, int max, String message) {
        int size = buffer.readVarInt();
        if (size < 0 || size > max) {
            throw new IllegalArgumentException(message + ": " + size);
        }
        return size;
    }
}
