package com.teslicek.txversionspoof.harness;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

final class RegistryCheck {

    private static final int MAX_SHOWN = 600;

    private RegistryCheck() {
    }

    static int compare(RegistryAccess.Frozen registries, ResourceManager vanilla) {
        RegistryOps<JsonElement> ops         = registries.createSerializationContext(JsonOps.INSTANCE);
        int                      differences = 0;

        for (RegistryDataLoader.RegistryData<?> data : RegistryDataLoader.SYNCHRONIZED_REGISTRIES)
            differences += compare(registries, vanilla, ops, data);

        return differences;
    }

    private static <T> int compare(RegistryAccess.Frozen registries, ResourceManager vanilla, RegistryOps<JsonElement> ops, RegistryDataLoader.RegistryData<T> data) {
        Registry<T>       registry    = registries.lookupOrThrow(data.key());
        Codec<T>          codec       = data.elementCodec();
        FileToIdConverter files       = FileToIdConverter.registry(data.key());
        int               differences = 0;

        for (var entry : registry.entrySet()) {
            Optional<Resource> resource = vanilla.getResource(files.idToFile(entry.getKey().identifier()));

            if (resource.isEmpty())
                continue;

            T           expected = codec.parse(ops, read(resource.get())).getOrThrow();
            JsonElement wanted   = codec.encodeStart(ops, expected).getOrThrow();
            JsonElement actual   = codec.encodeStart(ops, entry.getValue()).getOrThrow();

            if (wanted.equals(actual))
                continue;

            differences ++;
            System.out.println("[harness] registry " + data.key().identifier() + " " + entry.getKey().identifier());
            diff("", wanted, actual);
        }

        return differences;
    }

    static void diff(JsonElement wanted, JsonElement actual) {
        diff("", wanted, actual);
    }

    private static JsonElement read(Resource resource) {
        try (Reader reader = resource.openAsReader()) {
            return JsonParser.parseReader(reader);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void diff(String path, JsonElement wanted, JsonElement actual) {
        if (wanted.equals(actual))
            return;

        if (wanted.isJsonObject() && actual.isJsonObject()) {
            JsonObject wantedObject = wanted.getAsJsonObject();
            JsonObject actualObject = actual.getAsJsonObject();
            Set<String> keys        = new TreeSet<>(wantedObject.keySet());

            keys.addAll(actualObject.keySet());

            for (String key : keys) {
                if (!actualObject.has(key))
                    System.out.println("[harness]   missing " + path + "/" + key + " = " + shorten(wantedObject.get(key)));
                else if (!wantedObject.has(key))
                    System.out.println("[harness]   extra   " + path + "/" + key + " = " + shorten(actualObject.get(key)));
                else
                    diff(path + "/" + key, wantedObject.get(key), actualObject.get(key));
            }

            return;
        }

        if (wanted.isJsonArray() && actual.isJsonArray() && wanted.getAsJsonArray().size() == actual.getAsJsonArray().size()) {
            for (int index = 0; index < wanted.getAsJsonArray().size(); index ++)
                diff(path + "[" + index + "]", wanted.getAsJsonArray().get(index), actual.getAsJsonArray().get(index));

            return;
        }

        System.out.println("[harness]   differs " + path + ": 26.3 " + shorten(wanted) + " | server " + shorten(actual));
    }

    private static String shorten(JsonElement json) {
        String text = json.toString();

        return text.length() <= MAX_SHOWN ? text : text.substring(0, MAX_SHOWN) + "...";
    }
}
