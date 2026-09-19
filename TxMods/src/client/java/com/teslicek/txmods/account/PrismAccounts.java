package com.teslicek.txmods.account;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.annotations.SerializedName;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class PrismAccounts {

    public static final String FILE_NAME = "accounts.json";

    private static final Gson GSON = new Gson();

    private static final int UNDASHED_UUID_LENGTH = 32;

    private PrismAccounts() {
    }

    public static Path locate(Path configuredDirectory, Path gameDirectory) {
        if (configuredDirectory != null) {
            Path configured = configuredDirectory.resolve(FILE_NAME);

            if (Files.isRegularFile(configured))
                return configured;
        }

        Path nearby = findNearGameDir(gameDirectory);

        if (nearby != null)
            return nearby;

        for (Path root : standardRoots()) {
            Path file = root.resolve(FILE_NAME);

            if (Files.isRegularFile(file))
                return file;
        }

        throw new IllegalStateException(
            "Prism accounts.json not found (configured=" + configuredDirectory + ", gameDir=" + gameDirectory + ")"
        );
    }

    private static Path findNearGameDir(Path gameDirectory) {
        Path dir = gameDirectory.toAbsolutePath().normalize();

        for (int i = 0; i < 4; i++) {
            dir = dir.getParent();

            if (dir == null)
                return null;

            Path file = dir.resolve(FILE_NAME);

            if (Files.isRegularFile(file))
                return file;
        }

        return null;
    }

    private static List<Path> standardRoots() {
        String home = System.getProperty("user.home");
        String os   = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        List<Path> roots = new ArrayList<>(2);

        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");

            if (appData != null && !appData.isBlank())
                roots.add(Path.of(appData, "PrismLauncher"));
        }
        else if (os.contains("mac")) {
            roots.add(Path.of(home, "Library", "Application Support", "PrismLauncher"));
        }
        else {
            String xdg = System.getenv("XDG_DATA_HOME");

            if (xdg != null && !xdg.isBlank())
                roots.add(Path.of(xdg, "PrismLauncher"));

            roots.add(Path.of(home, ".local", "share", "PrismLauncher"));
        }

        return roots;
    }

    public static List<PrismAccount> read(Path file) {
        if (!Files.isRegularFile(file))
            throw new IllegalStateException("Prism accounts file not found: " + file);

        AccountsFile parsed;

        try (Reader reader = Files.newBufferedReader(file)) {
            parsed = GSON.fromJson(reader, AccountsFile.class);
        }
        catch (IOException | JsonSyntaxException error) {
            throw new IllegalStateException("Failed to read Prism accounts file: " + file, error);
        }

        if (parsed == null || parsed.accounts == null)
            throw new IllegalStateException("Prism accounts file has no accounts array: " + file);

        List<PrismAccount> accounts = new ArrayList<>(parsed.accounts.size());

        for (int index = 0; index < parsed.accounts.size(); index++) {
            accounts.add(convert(parsed.accounts.get(index), index, file));
        }

        return List.copyOf(accounts);
    }

    private static PrismAccount convert(RawAccount raw, int index, Path file) {
        String where = "Prism account #" + index + " in " + file;

        if (raw == null)
            throw new IllegalStateException(where + " is null");

        if (raw.type == null || raw.type.isBlank())
            throw new IllegalStateException(where + " has no type");

        if (raw.profile == null || raw.profile.name == null || raw.profile.name.isBlank())
            throw new IllegalStateException(where + " has no profile name");

        if (raw.profile.id == null || raw.profile.id.isBlank())
            throw new IllegalStateException(where + " has no profile id");

        if (raw.ygg == null || raw.ygg.token == null || raw.ygg.token.isBlank())
            throw new IllegalStateException(where + " (" + raw.profile.name + ") has no session token");

        return new PrismAccount(
            raw.profile.name,
            parseProfileId(raw.profile.id, where),
            raw.type,
            raw.ygg.token,
            Optional.ofNullable(raw.xrpMain == null || raw.xrpMain.extra == null ? null : raw.xrpMain.extra.xid),
            Optional.ofNullable(raw.msaClientId),
            Optional.ofNullable(raw.ygg.exp).map(Instant::ofEpochSecond)
        );
    }

    private static UUID parseProfileId(String id, String where) {
        String dashed = id.length() == UNDASHED_UUID_LENGTH
            ? id.substring(0, 8) + "-" + id.substring(8, 12) + "-" + id.substring(12, 16) + "-" + id.substring(16, 20) + "-" + id.substring(20)
            : id;

        try {
            return UUID.fromString(dashed);
        }
        catch (IllegalArgumentException error) {
            throw new IllegalStateException(where + " has an unparsable profile id: " + id, error);
        }
    }

    private static final class AccountsFile {
        private List<RawAccount> accounts;
    }

    private static final class RawAccount {
        private String     type;
        private RawProfile profile;
        private RawYgg     ygg;

        @SerializedName("msa-client-id")
        private String msaClientId;

        @SerializedName("xrp-main")
        private RawXboxToken xrpMain;
    }

    private static final class RawProfile {
        private String id;
        private String name;
    }

    private static final class RawYgg {
        private String token;
        private Long   exp;
    }

    private static final class RawXboxToken {
        private RawXboxExtra extra;
    }

    private static final class RawXboxExtra {
        private String xid;
    }
}
