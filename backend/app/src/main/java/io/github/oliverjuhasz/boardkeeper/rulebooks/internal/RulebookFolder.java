package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import io.github.oliverjuhasz.boardkeeper.gameapi.GameModule;
import io.github.oliverjuhasz.boardkeeper.games.GameModules;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.commonmark.ext.heading.anchor.IdGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads the Rulebooks from the folder that whoever runs the Installation filled (ADR 0026):
 *
 * <pre>
 * content/
 *   seven-wonders/       a Game's folder, named after the key of its Game Module
 *     Leaders.md         a Rulebook, titled "Leaders"
 *     Rulebook.md
 * </pre>
 *
 * <p>A mistake in the folder must not keep anyone from recording Plays. So what can't be used is
 * left out, with a warning in the log that names it.
 */
class RulebookFolder {

    private static final Logger log = LoggerFactory.getLogger(RulebookFolder.class);

    private static final String MARKDOWN = ".md";

    private final Path folder;
    private final GameModules gameModules;

    RulebookFolder(Path folder, GameModules gameModules) {
        this.folder = folder;
        this.gameModules = gameModules;
    }

    /** The Rulebooks in the folder, by the id of their Game's module, each Game's in the order of their titles. */
    Map<UUID, List<Rulebook>> read() {
        if (!Files.isDirectory(folder)) {
            log.info("This installation has no Rulebooks: there is no folder {}", folder);
            return Map.of();
        }
        Map<UUID, List<Rulebook>> rulebooks = new HashMap<>();
        for (Path gameFolder : in(folder)) {
            if (!Files.isDirectory(gameFolder)) {
                continue;
            }
            UUID gameModule = gameModuleOf(gameFolder);
            if (gameModule == null) {
                log.warn(
                        "The folder {} is left out: no Game Module has the key '{}'",
                        gameFolder,
                        gameFolder.getFileName());
                continue;
            }
            List<Rulebook> ofGame = rulebooksIn(gameFolder);
            if (!ofGame.isEmpty()) {
                rulebooks.put(gameModule, ofGame);
            }
        }
        log.info(
                "Rulebooks read from {}: {} (Games that have any: {})",
                folder,
                rulebooks.values().stream().mapToInt(List::size).sum(),
                rulebooks.size());
        return Map.copyOf(rulebooks);
    }

    /** The Generic Module scores many Games, so it can't say which of them a Rulebook is for. */
    private UUID gameModuleOf(Path gameFolder) {
        String key = gameFolder.getFileName().toString();
        return gameModules.all().stream()
                .filter(module -> module.key().equals(key))
                .map(GameModule::id)
                .filter(id -> !id.equals(gameModules.generic().id()))
                .findFirst()
                .orElse(null);
    }

    private static List<Rulebook> rulebooksIn(Path gameFolder) {
        IdGenerator keys = IdGenerator.builder().defaultId("rulebook").build();
        List<Rulebook> rulebooks = new ArrayList<>();
        for (Path file : in(gameFolder)) {
            String name = file.getFileName().toString();
            if (!name.toLowerCase(Locale.ROOT).endsWith(MARKDOWN) || !Files.isRegularFile(file)) {
                continue;
            }
            String text = textOf(file);
            if (text != null) {
                String title = titleOf(name);
                rulebooks.add(Rulebook.of(keys.generateId(title), title, text));
            }
        }
        return List.copyOf(rulebooks);
    }

    /** A Rulebook goes by the name of its file, without the ending. */
    static String titleOf(String fileName) {
        String name = fileName.substring(0, fileName.length() - MARKDOWN.length());
        // A Mac may write "á" in a file's name as an "a" and an accent: make it one letter again.
        return Normalizer.normalize(name, Normalizer.Form.NFC).strip();
    }

    /** The file's text, with every line ended the same way; {@code null} if it can't be used. */
    private static String textOf(Path file) {
        try {
            String text = Files.readString(file);
            // Some editors on Windows start a file with an invisible mark, and end lines with two characters.
            text = text.startsWith("\uFEFF") ? text.substring(1) : text;
            text = text.replace("\r\n", "\n");
            if (Rulebook.hasWords(text)) {
                return text;
            }
            log.warn("The Rulebook {} is left out: it is empty", file);
        } catch (IOException e) {
            // Also when the file isn't UTF-8, which every Rulebook has to be.
            log.warn("The Rulebook {} is left out: it can't be read as UTF-8 text ({})", file, e.toString());
        }
        return null;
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
