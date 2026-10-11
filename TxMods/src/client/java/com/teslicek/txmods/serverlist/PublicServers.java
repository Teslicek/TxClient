package com.teslicek.txmods.serverlist;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;

public final class PublicServers {

    private static final String             RESOURCE = "/assets/txmods/public_servers.json";
    private static final List<PublicServer> SERVERS  = load();

    private static boolean showingAll;
    private static String  query = "";

    private PublicServers() {
    }

    public static boolean isShowingAll() {
        return showingAll;
    }

    public static void setShowingAll(boolean showAll) {
        showingAll = showAll;
    }

    public static String query() {
        return query;
    }

    public static void setQuery(String value) {
        query = value;
    }

    public static List<ServerData> createServerData() {
        List<ServerData> servers = new ArrayList<>(SERVERS.size());

        for (PublicServer server : SERVERS)
            servers.add(new ServerData(server.name(), server.address(), ServerData.Type.OTHER));

        return servers;
    }

    public static ServerList matching(List<ServerData> servers) {
        ServerList list   = new ServerList(Minecraft.getInstance());
        String     needle = query.strip().toLowerCase(Locale.ROOT);

        for (ServerData server : servers) {
            if (needle.isEmpty() || server.name.toLowerCase(Locale.ROOT).contains(needle) || server.ip.contains(needle))
                list.add(server, false);
        }

        return list;
    }

    private static List<PublicServer> load() {
        try (InputStream stream = PublicServers.class.getResourceAsStream(RESOURCE)) {
            if (stream == null)
                throw new IllegalStateException("TxMods public server list is missing: " + RESOURCE);

            JsonArray          entries = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonArray();
            List<PublicServer> servers = new ArrayList<>(entries.size());

            for (JsonElement entry : entries) {
                JsonArray pair = entry.getAsJsonArray();

                if (pair.size() != 2)
                    throw new IllegalStateException("TxMods public server entry is not [name, address]: " + entry);

                servers.add(new PublicServer(pair.get(0).getAsString(), pair.get(1).getAsString()));
            }

            return List.copyOf(servers);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to read TxMods public server list " + RESOURCE, exception);
        }
    }

    private record PublicServer(String name, String address) {
    }
}
