package com.teslicek.txmods.serverlist;

import java.util.Hashtable;
import java.util.Optional;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerRedirectHandler;

public final class ConcurrentSrvRedirectHandler implements ServerRedirectHandler {

    private static final int    DEFAULT_PORT  = 25565;
    private static final String SRV_PREFIX    = "_minecraft._tcp.";
    private static final String[] SRV_RECORDS = {"SRV"};

    private final Hashtable<String, String> environment = new Hashtable<>();

    public ConcurrentSrvRedirectHandler() {
        this.environment.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
        this.environment.put("java.naming.provider.url", "dns:");
        this.environment.put("com.sun.jndi.dns.timeout.retries", "1");
    }

    @Override
    public Optional<ServerAddress> lookupRedirect(ServerAddress originalAddress) {
        if (originalAddress.getPort() != DEFAULT_PORT)
            return Optional.empty();

        try {
            DirContext context = new InitialDirContext(this.environment);

            try {
                Attributes attributes = context.getAttributes(SRV_PREFIX + originalAddress.getHost(), SRV_RECORDS);
                Attribute  srv        = attributes.get("srv");

                if (srv == null)
                    return Optional.empty();

                String[] arguments = srv.get().toString().split(" ", 4);

                return Optional.of(originalAddress.withHostAndPort(arguments[3], ServerAddress.parsePort(arguments[2])));
            } finally {
                context.close();
            }
        } catch (NamingException | RuntimeException exception) {
            return Optional.empty();
        }
    }
}
