package com.teslicek.txversionspoof.harness;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;

final class ListenerProxy<T> {

    private final Class<T>                      type;
    private final ConnectionProtocol            protocol;
    private final Report                        report;
    private final Map<String, Consumer<Object>> handlers = new HashMap<>();

    ListenerProxy(Class<T> type, ConnectionProtocol protocol, Report report) {
        this.type     = type;
        this.protocol = protocol;
        this.report   = report;
    }

    @SuppressWarnings("unchecked")
    <P> ListenerProxy<T> on(String method, Consumer<P> handler) {
        this.handlers.put(method, packet -> handler.accept((P) packet));

        return this;
    }

    T create() {
        InvocationHandler handler = (proxy, method, arguments) -> this.invoke(proxy, method, arguments);

        return this.type.cast(Proxy.newProxyInstance(this.type.getClassLoader(), new Class<?>[] { this.type }, handler));
    }

    @SuppressWarnings("unchecked")
    private static <L extends PacketListener> void handle(Packet<?> packet, Object listener) {
        ((Packet<L>) packet).handle((L) listener);
    }

    private Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
        String name = method.getName();

        if (arguments != null && arguments.length == 1 && arguments[0] instanceof Packet<?> packet && method.getReturnType() == void.class) {
            this.report.received(this.protocol, packet);

            if (packet instanceof BundlePacket<?> bundle)
                bundle.subPackets().forEach(child -> handle(child, proxy));

            Consumer<Object> handler = this.handlers.get(name);

            if (handler != null)
                handler.accept(packet);

            return null;
        }

        return switch (name) {
            case "protocol" -> this.protocol;
            case "flow" -> PacketFlow.CLIENTBOUND;
            case "isAcceptingMessages" -> true;
            case "onDisconnect" -> {
                this.report.disconnected(this.protocol, (DisconnectionDetails) arguments[0]);
                yield null;
            }
            case "toString" -> "Harness " + this.protocol.id() + " listener";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == arguments[0];
            default -> {
                if (!method.isDefault())
                    throw new UnsupportedOperationException("Harness listener has no implementation for " + method);

                yield InvocationHandler.invokeDefault(proxy, method, arguments);
            }
        };
    }
}
