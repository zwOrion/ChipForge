package com.github.zworion.logic.codec;

import com.github.zworion.logic.model.ElementType;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.Wire;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 逻辑图 NBT 编解码器。
 *
 * <p>该类只负责 LogicGraph 与 CompoundTag 的结构转换，不执行图合法性校验。
 * 端口存在性、连线方向、拓扑排序和组合环路检查由 logic.validation 后续实现。</p>
 */
public final class LogicGraphNbtCodec {
    /**
     * 逻辑图 schema 字段。
     */
    private static final String SCHEMA_VERSION = "schemaVersion";

    /**
     * 元件列表字段。
     */
    private static final String ELEMENTS = "elements";

    /**
     * 连线列表字段。
     */
    private static final String WIRES = "wires";

    /**
     * 通用 ID 字段。
     */
    private static final String ID = "id";

    /**
     * 元件类型字段。
     */
    private static final String TYPE = "type";

    /**
     * 元件画布 X 坐标字段。
     */
    private static final String X = "x";

    /**
     * 元件画布 Y 坐标字段。
     */
    private static final String Y = "y";

    /**
     * 元件参数字段。
     */
    private static final String PARAMS = "params";

    /**
     * 连线起点字段。
     */
    private static final String FROM = "from";

    /**
     * 连线终点字段。
     */
    private static final String TO = "to";

    /**
     * 端口所属对象字段。
     */
    private static final String OWNER_ID = "ownerId";

    /**
     * 端口 ID 字段。
     */
    private static final String PORT_ID = "portId";

    /**
     * 工具类不允许实例化。
     */
    private LogicGraphNbtCodec() {
    }

    /**
     * 将逻辑图写入 NBT。
     *
     * @param graph 待写入逻辑图。
     * @return 包含 schema、元件列表和连线列表的 CompoundTag。
     */
    public static CompoundTag write(LogicGraph graph) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(SCHEMA_VERSION, graph.schemaVersion());
        tag.put(ELEMENTS, writeElements(graph.elements()));
        tag.put(WIRES, writeWires(graph.wires()));
        return tag;
    }

    /**
     * 从 NBT 读取逻辑图。
     *
     * @param tag 逻辑图 CompoundTag。
     * @return 解码后的逻辑图；缺失列表时按空列表处理。
     */
    public static LogicGraph read(CompoundTag tag) {
        int schemaVersion = tag.getIntOr(SCHEMA_VERSION, LogicGraph.CURRENT_SCHEMA_VERSION);
        List<LogicElement> elements = readElements(tag.getListOrEmpty(ELEMENTS));
        List<Wire> wires = readWires(tag.getListOrEmpty(WIRES));
        return new LogicGraph(schemaVersion, elements, wires);
    }

    /**
     * 写入元件列表。
     *
     * @param elements 元件列表。
     * @return NBT ListTag。
     */
    private static ListTag writeElements(List<LogicElement> elements) {
        ListTag list = new ListTag();
        for (LogicElement element : elements) {
            list.add(writeElement(element));
        }
        return list;
    }

    /**
     * 从 NBT 读取元件列表。
     *
     * @param list NBT ListTag。
     * @return 解码后的元件列表。
     */
    private static List<LogicElement> readElements(ListTag list) {
        List<LogicElement> elements = new ArrayList<>();
        for (CompoundTag elementTag : list.compoundStream().toList()) {
            elements.add(readElement(elementTag));
        }
        return elements;
    }

    /**
     * 写入单个逻辑元件。
     *
     * @param element 元件实例。
     * @return 元件 CompoundTag。
     */
    private static CompoundTag writeElement(LogicElement element) {
        CompoundTag tag = new CompoundTag();
        tag.putString(ID, element.id());
        tag.putString(TYPE, element.type().serializedName());
        tag.putInt(X, element.x());
        tag.putInt(Y, element.y());
        tag.put(PARAMS, writeParams(element.params()));
        return tag;
    }

    /**
     * 从 NBT 读取单个逻辑元件。
     *
     * @param tag 元件 CompoundTag。
     * @return 解码后的元件实例。
     */
    private static LogicElement readElement(CompoundTag tag) {
        String id = tag.getStringOr(ID, "");
        ElementType type = ElementType.fromSerializedName(tag.getStringOr(TYPE, ""))
                .orElseThrow(() -> new IllegalArgumentException("未知逻辑元件类型: " + tag.getStringOr(TYPE, "")));
        int x = tag.getIntOr(X, 0);
        int y = tag.getIntOr(Y, 0);
        Map<String, String> params = readParams(tag.getCompoundOrEmpty(PARAMS));
        return new LogicElement(id, type, x, y, params);
    }

    /**
     * 写入元件参数。
     *
     * @param params 元件参数 Map。
     * @return 参数 CompoundTag。
     */
    private static CompoundTag writeParams(Map<String, String> params) {
        CompoundTag tag = new CompoundTag();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            tag.putString(entry.getKey(), entry.getValue());
        }
        return tag;
    }

    /**
     * 从 NBT 读取元件参数。
     *
     * @param tag 参数 CompoundTag。
     * @return 按写入顺序保留的参数 Map。
     */
    private static Map<String, String> readParams(CompoundTag tag) {
        Map<String, String> params = new LinkedHashMap<>();
        for (String key : tag.keySet()) {
            params.put(key, tag.getStringOr(key, ""));
        }
        return params;
    }

    /**
     * 写入连线列表。
     *
     * @param wires 连线列表。
     * @return NBT ListTag。
     */
    private static ListTag writeWires(List<Wire> wires) {
        ListTag list = new ListTag();
        for (Wire wire : wires) {
            list.add(writeWire(wire));
        }
        return list;
    }

    /**
     * 从 NBT 读取连线列表。
     *
     * @param list NBT ListTag。
     * @return 解码后的连线列表。
     */
    private static List<Wire> readWires(ListTag list) {
        List<Wire> wires = new ArrayList<>();
        for (CompoundTag wireTag : list.compoundStream().toList()) {
            wires.add(readWire(wireTag));
        }
        return wires;
    }

    /**
     * 写入单条连线。
     *
     * @param wire 连线实例。
     * @return 连线 CompoundTag。
     */
    private static CompoundTag writeWire(Wire wire) {
        CompoundTag tag = new CompoundTag();
        tag.putString(ID, wire.id());
        tag.put(FROM, writePort(wire.from()));
        tag.put(TO, writePort(wire.to()));
        return tag;
    }

    /**
     * 从 NBT 读取单条连线。
     *
     * @param tag 连线 CompoundTag。
     * @return 解码后的连线实例。
     */
    private static Wire readWire(CompoundTag tag) {
        return new Wire(
                tag.getStringOr(ID, ""),
                readPort(tag.getCompoundOrEmpty(FROM)),
                readPort(tag.getCompoundOrEmpty(TO))
        );
    }

    /**
     * 写入端口引用。
     *
     * @param portRef 端口引用。
     * @return 端口 CompoundTag。
     */
    private static CompoundTag writePort(PortRef portRef) {
        CompoundTag tag = new CompoundTag();
        tag.putString(OWNER_ID, portRef.ownerId());
        tag.putString(PORT_ID, portRef.portId());
        return tag;
    }

    /**
     * 从 NBT 读取端口引用。
     *
     * @param tag 端口 CompoundTag。
     * @return 解码后的端口引用。
     */
    private static PortRef readPort(CompoundTag tag) {
        return new PortRef(
                tag.getStringOr(OWNER_ID, ""),
                tag.getStringOr(PORT_ID, "")
        );
    }
}
