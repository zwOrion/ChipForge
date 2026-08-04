package com.github.zworion.network.codec;

import com.github.zworion.logic.model.ElementType;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.PortRefs;
import com.github.zworion.logic.model.Wire;
import io.netty.buffer.Unpooled;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 逻辑图网络编解码测试。
 *
 * <p>保存草稿和固化 payload 都依赖该 codec 传输客户端草稿图，
 * 因此这里用包含参数、外部引脚和内部元件连线的图固定网络往返行为。</p>
 */
class LogicGraphStreamCodecTest {
    /**
     * 逻辑图网络往返后应保留 schema、元件、参数和连线引用。
     */
    @Test
    void graphRoundTripKeepsElementsParamsAndWires() {
        LogicGraph graph = sampleGraph();
        RegistryFriendlyByteBuf buffer = RegistryFriendlyByteBuf.decorator(RegistryAccess.EMPTY, ConnectionType.NEOFORGE).apply(Unpooled.buffer());

        LogicGraphStreamCodec.write(buffer, graph);
        LogicGraph decoded = LogicGraphStreamCodec.read(buffer);

        assertEquals(graph, decoded);
    }

    /**
     * 创建包含外部输入、内部元件和外部输出的测试图。
     *
     * @return 可用于网络往返断言的逻辑图。
     */
    private static LogicGraph sampleGraph() {
        Map<String, String> mapParams = new LinkedHashMap<>();
        mapParams.put("inputs", "2");
        mapParams.put("outputs", "1");
        mapParams.put("table", "0,15,15,0");

        LogicElement and = new LogicElement("and-1", ElementType.AND, 1, 2, Map.of());
        LogicElement mapper = new LogicElement("map-1", ElementType.MAP, 3, 2, mapParams);

        Wire inputToAnd = new Wire(
                "wire-1",
                PortRefs.externalPin(Direction.NORTH),
                new PortRef("and-1", "in0")
        );
        Wire andToMap = new Wire(
                "wire-2",
                new PortRef("and-1", "out0"),
                new PortRef("map-1", "in0")
        );
        Wire mapToOutput = new Wire(
                "wire-3",
                new PortRef("map-1", "out0"),
                PortRefs.externalPin(Direction.SOUTH)
        );

        return new LogicGraph(LogicGraph.CURRENT_SCHEMA_VERSION, List.of(and, mapper), List.of(inputToAnd, andToMap, mapToOutput));
    }
}
