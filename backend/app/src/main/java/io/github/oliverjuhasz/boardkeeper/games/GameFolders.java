package io.github.oliverjuhasz.boardkeeper.games;

import io.github.oliverjuhasz.boardkeeper.gameapi.GameModule;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The folder that whoever runs the Installation filled with what Board Keeper can't bring itself,
 * because it belongs to the Games' publishers (ADR 0026):
 *
 * <pre>
 * content/
 *   seven-wonders/       a Game's folder, named after the key of its Game Module
 *     icon.png           its Icon
 *     Leaders.md         a Rulebook
 *     Rulebook.md
 * </pre>
 *
 * <p>It is looked through once, when the application starts. A mistake in it must not keep anyone
 * from recording Plays, so what can't be used is left out, with a warning in the log that names it.
 */
@Component
public class GameFolders {

    private static final Logger log = LoggerFactory.getLogger(GameFolders.class);

    private final Path root;
    private final Map<UUID, List<Path>> filesByGameModule;

    public GameFolders(@Value("${boardkeeper.content}") Path root, GameModules gameModules) {
        this.root = root;
        this.filesByGameModule = read(root, gameModules);
    }

    /** The folder that holds the Games' folders. It need not exist. */
    public Path root() {
        return root;
    }

    /** The files in each Game's folder, by name, under the id of the Game's module. */
    public Map<UUID, List<Path>> files() {
        return filesByGameModule;
    }

    private static Map<UUID, List<Path>> read(Path root, GameModules gameModules) {
        if (!Files.isDirectory(root)) {
            log.info("There is no folder {}, so the Games have no Rulebooks and no Icons", root);
            return Map.of();
        }
        Map<UUID, List<Path>> files = new HashMap<>();
        for (Path gameFolder : in(root)) {
            if (!Files.isDirectory(gameFolder)) {
                continue;
            }
            UUID gameModule = gameModuleOf(gameFolder, gameModules);
            if (gameModule == null) {
                log.warn(
                        "The folder {} is left out: no Game Module has the key '{}'",
                        gameFolder,
                        gameFolder.getFileName());
                continue;
            }
            files.put(gameModule, in(gameFolder).stream().filter(Files::isRegularFile).toList());
        }
        if (files.isEmpty()) {
            log.info("The folder {} has no folder for any Game, so the Games have no Rulebooks and no Icons", root);
        }
        return Map.copyOf(files);
    }

    /** The Generic Module scores many Games, so it can't say which of them a folder is for. */
    private static UUID gameModuleOf(Path gameFolder, GameModules gameModules) {
        String key = gameFolder.getFileName().toString();
        return gameModules.all().stream()
                .filter(module -> module.key().equals(key))
                .map(GameModule::id)
                .filter(id -> !id.equals(gameModules.generic().id()))
                .findFirst()
                .orElse(null);
    }

    /**
     * What is in a folder, by name. Names that start with a dot or an "@" are for programs, such as
     * the {@code .git} of a folder kept in git, and the {@code @eaDir} a Synology NAS adds.
     */
    private static List<Path> in(Path folder) {
        try (Stream<Path> content = Files.list(folder)) {
            return content.filter(path -> !path.getFileName().toString().matches("[.@].*"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString(), String.CASE_INSENSITIVE_ORDER))
                    .toList();
        } catch (IOException | UncheckedIOException e) {
            // Unchecked when the disk fails halfway, because a Stream can't throw an IOException.
            log.warn("The folder {} is left out: it can't be read ({})", folder, e.toString());
            return List.of();
        }
    }
}
