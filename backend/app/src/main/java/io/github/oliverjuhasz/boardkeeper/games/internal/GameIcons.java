package io.github.oliverjuhasz.boardkeeper.games.internal;

import io.github.oliverjuhasz.boardkeeper.games.Game;
import io.github.oliverjuhasz.boardkeeper.games.GameFolders;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The Games' icons: the {@code icon.png} in each Game's folder (ADR 0026). They are read once, when
 * the application starts, and kept in memory.
 */
@Component
class GameIcons {

    private static final Logger log = LoggerFactory.getLogger(GameIcons.class);

    private static final String FILE_NAME = "icon.png";

    /** Far more than an icon needs. The start page loads one for every Game, also on a phone. */
    static final int MAX_BYTES = 1024 * 1024;

    /** Every PNG picture starts with these eight bytes. */
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private final Map<UUID, Icon> byGameModule;

    GameIcons(GameFolders folders) {
        Map<UUID, Icon> icons = new HashMap<>();
        folders.files().forEach((gameModule, files) -> iconAmong(files).ifPresent(icon -> icons.put(gameModule, icon)));
        this.byGameModule = Map.copyOf(icons);
        if (!folders.files().isEmpty()) {
            log.info("Icons read from {}: {}", folders.root(), byGameModule.size());
        }
    }

    Optional<Icon> of(Game game) {
        return Optional.ofNullable(byGameModule.get(game.gameModuleId()));
    }

    private static Optional<Icon> iconAmong(List<Path> files) {
        Optional<Icon> icon = Optional.empty();
        for (Path file : files) {
            String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
            if (name.equals(FILE_NAME)) {
                icon = read(file);
            } else if (name.matches("icon\\.(jpe?g|webp|gif|svg|avif|bmp|ico)")) {
                log.warn("The icon {} is left out: it has to be a PNG picture named {}", file, FILE_NAME);
            }
        }
        return icon;
    }

    private static Optional<Icon> read(Path file) {
        try {
            if (Files.size(file) > MAX_BYTES) {
                log.warn("The icon {} is left out: it is larger than 1 MB", file);
                return Optional.empty();
            }
            byte[] png = Files.readAllBytes(file);
            if (!Arrays.equals(png, 0, Math.min(png.length, PNG_SIGNATURE.length), PNG_SIGNATURE, 0, PNG_SIGNATURE.length)) {
                // Often a picture of another kind that was only given a new name.
                log.warn("The icon {} is left out: it isn't a PNG picture", file);
                return Optional.empty();
            }
            return Optional.of(new Icon(png, versionOf(png)));
        } catch (IOException e) {
            log.warn("The icon {} is left out: it can't be read ({})", file, e.toString());
            return Optional.empty();
        }
    }

    /** Made from the picture, so it changes when the picture does, and only then. */
    private static String versionOf(byte[] png) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(png);
            return HexFormat.of().formatHex(hash, 0, 6);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }

    /** A picture, and a version that tells it from any other this Game had. */
    record Icon(byte[] png, String version) {}
}
