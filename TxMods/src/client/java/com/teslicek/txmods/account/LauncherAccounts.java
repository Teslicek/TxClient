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

/**
 * Reads the accounts stored by TxLauncher or Prism Launcher. Both keep an {@code accounts.json} in
 * their data folder; each account in it is recognised by its own fields.
 */
public final class LauncherAccounts {

    public static final String FILE_NAME = "accounts.json";

    /** Data folder names of the launchers, in the order they're looked for. */
    private static final List<String> LAUNCHERS = List.of("TxLauncher", "PrismLauncher");

    /** TxLauncher's data folder when it runs portable; the game inherits it from the launcher. */
    private static final String TXLAUNCHER_HOME = "LAUNCHER_HOME";

    private static final String TXLAUNCHER_MICROSOFT = "microsoft";

    private static final String TXLAUNCHER_OFFLINE = "offline";

    private static final String MICROSOFT_TYPE = "MSA";

    private static final Gson GSON = new Gson();

    private static final int UNDASHED_UUID_LENGTH = 32;

    private LauncherAccounts() {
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
            "Launcher accounts.json not found (configured=" + configuredDirectory + ", gameDir=" + gameDirectory + ")"
        );
    }

    /** Both launchers keep instances inside their data folder, so it's a few levels up. */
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
        List<Path> roots = new ArrayList<>();
        String txHome = System.getenv(TXLAUNCHER_HOME);

        if (txHome != null && !txHome.isBlank())
            roots.add(Path.of(txHome));

        for (Path dataDir : dataDirs()) {
            for (String launcher : LAUNCHERS) {
                roots.add(dataDir.resolve(launcher));
            }
        }

        return roots;
    }

    private static List<Path> dataDirs() {
        String home = System.getProperty("user.home");
        String os   = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        List<Path> dirs = new ArrayList<>(2);

        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");

            if (appData != null && !appData.isBlank())
                dirs.add(Path.of(appData));
        }
        else if (os.contains("mac")) {
            dirs.add(Path.of(home, "Library", "Application Support"));
        }
        else {
            String xdg = System.getenv("XDG_DATA_HOME");

            if (xdg != null && !xdg.isBlank())
                dirs.add(Path.of(xdg));

            dirs.add(Path.of(home, ".local", "share"));
        }

        return dirs;
    }

    public static List<LauncherAccount> read(Path file) {
        if (!Files.isRegularFile(file))
            throw new IllegalStateException("Launcher accounts file not found: " + file);

        AccountsFile parsed;

        try (Reader reader = Files.newBufferedReader(file)) {
            parsed = GSON.fromJson(reader, AccountsFile.class);
        }
        catch (IOException | JsonSyntaxException error) {
            throw new IllegalStateException("Failed to read launcher accounts file: " + file, error);
        }

        if (parsed == null || parsed.accounts == null)
            throw new IllegalStateException("Launcher accounts file has no accounts array: " + file);

        List<LauncherAccount> accounts = new ArrayList<>(parsed.accounts.size());

        for (int index = 0; index < parsed.accounts.size(); index++) {
            RawAccount raw   = parsed.accounts.get(index);
            String     where = "Account #" + index + " in " + file;

            if (raw == null)
                throw new IllegalStateException(where + " is null");

            accounts.add(raw.kind != null ? fromTxLauncher(raw, where) : fromPrism(raw, where));
        }

        return List.copyOf(accounts);
    }

    /** TxLauncher: {@code uuid}, {@code name} and a {@code kind} holding the session. */
    private static LauncherAccount fromTxLauncher(RawAccount raw, String where) {
        if (raw.name == null || raw.name.isBlank())
            throw new IllegalStateException(where + " has no name");

        if (raw.uuid == null || raw.uuid.isBlank())
            throw new IllegalStateException(where + " (" + raw.name + ") has no uuid");

        UUID id = parseProfileId(raw.uuid, where);

        return switch (raw.kind.type == null ? "" : raw.kind.type) {
            case TXLAUNCHER_MICROSOFT -> {
                if (raw.kind.accessToken == null || raw.kind.accessToken.isBlank())
                    throw new IllegalStateException(where + " (" + raw.name + ") has no session token");

                if (raw.kind.expiresAt == null)
                    throw new IllegalStateException(where + " (" + raw.name + ") has no token expiry");

                yield new LauncherAccount(
                    raw.name,
                    id,
                    MICROSOFT_TYPE,
                    raw.kind.accessToken,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.of(Instant.ofEpochSecond(raw.kind.expiresAt))
                );
            }
            // TxLauncher starts offline accounts with the token "0", as vanilla does.
            case TXLAUNCHER_OFFLINE -> new LauncherAccount(
                raw.name,
                id,
                LauncherAccount.OFFLINE_TYPE,
                "0",
                Optional.empty(),
                Optional.empty(),
                Optional.empty()
            );
            default -> throw new IllegalStateException(
                where + " (" + raw.name + ") has an unknown account type: " + raw.kind.type);
        };
    }

    /** Prism Launcher: {@code type}, {@code profile} and the session in {@code ygg}. */
    private static LauncherAccount fromPrism(RawAccount raw, String where) {
        if (raw.type == null || raw.type.isBlank())
            throw new IllegalStateException(where + " has no type");

        if (raw.profile == null || raw.profile.name == null || raw.profile.name.isBlank())
            throw new IllegalStateException(where + " has no profile name");

        if (raw.profile.id == null || raw.profile.id.isBlank())
            throw new IllegalStateException(where + " has no profile id");

        if (raw.ygg == null || raw.ygg.token == null || raw.ygg.token.isBlank())
            throw new IllegalStateException(where + " (" + raw.profile.name + ") has no session token");

        return new LauncherAccount(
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

    /** The fields of both launchers' accounts; a TxLauncher account is the one with {@code kind}. */
    private static final class RawAccount {
        private String     uuid;
        private String     name;
        private RawTxKind  kind;

        private String     type;
        private RawProfile profile;
        private RawYgg     ygg;

        @SerializedName("msa-client-id")
        private String msaClientId;

        @SerializedName("xrp-main")
        private RawXboxToken xrpMain;
    }

    private static final class RawTxKind {
        private String type;

        @SerializedName("access_token")
        private String accessToken;

        @SerializedName("expires_at")
        private Long expiresAt;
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
