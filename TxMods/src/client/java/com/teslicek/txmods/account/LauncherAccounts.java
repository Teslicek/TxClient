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
import java.util.Optional;
import java.util.UUID;

public final class LauncherAccounts {

    public static final String FILE_NAME = "accounts.json";

    private static final String MICROSOFT            = "microsoft";
    private static final String OFFLINE              = "offline";
    private static final String MICROSOFT_TYPE       = "MSA";
    private static final Gson   GSON                 = new Gson();
    private static final int    UNDASHED_UUID_LENGTH = 32;
    private static final int    PARENT_LEVELS        = 4;

    private LauncherAccounts() {
    }

    public static Path locate(Path gameDirectory) {
        Path directory = gameDirectory.toAbsolutePath().normalize();

        for (int level = 0; level < PARENT_LEVELS && directory.getParent() != null; level ++) {
            directory = directory.getParent();

            Path file = directory.resolve(FILE_NAME);

            if (Files.isRegularFile(file))
                return file;
        }

        throw new IllegalStateException("TxLauncher accounts.json not found within " + PARENT_LEVELS + " folders above " + gameDirectory);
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

            accounts.add(fromTxLauncher(raw, where));
        }

        return List.copyOf(accounts);
    }

    private static LauncherAccount fromTxLauncher(RawAccount raw, String where) {
        if (raw.kind == null)
            throw new IllegalStateException(where + " is not a TxLauncher account");

        if (raw.name == null || raw.name.isBlank())
            throw new IllegalStateException(where + " has no name");

        if (raw.uuid == null || raw.uuid.isBlank())
            throw new IllegalStateException(where + " (" + raw.name + ") has no uuid");

        UUID id = parseProfileId(raw.uuid, where);

        return switch (raw.kind.type == null ? "" : raw.kind.type) {
            case MICROSOFT -> {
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
            case OFFLINE -> new LauncherAccount(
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
        private String    uuid;
        private String    name;
        private RawTxKind kind;
    }

    private static final class RawTxKind {
        private String type;

        @SerializedName("access_token")
        private String accessToken;

        @SerializedName("expires_at")
        private Long expiresAt;
    }
}
