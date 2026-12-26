package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import io.github.oliverjuhasz.boardkeeper.games.GameFolders;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.commonmark.ext.heading.anchor.IdGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads the Rulebooks from the Games' folders (ADR 0026): every Markdown file in one is a Rulebook of
 * that Game, titled after the file's name. One that can't be used is left out, with a warning in the
 * log that names it.
 */
class RulebookFolder {

    private static final Logger log = LoggerFactory.getLogger(RulebookFolder.class);

    private static final String MARKDOWN = ".md";

    private final GameFolders folders;

    RulebookFolder(GameFolders folders) {
        this.folders = folders;
    }

    /** The Rulebooks, by the id of their Game's module, each Game's in the order of their titles. */
    Map<UUID, List<Rulebook>> read() {
        Map<UUID, List<Rulebook>> rulebooks = new HashMap<>();
        folders.files().forEach((gameModule, files) -> {
            List<Rulebook> ofGame = rulebooksAmong(files);
            if (!ofGame.isEmpty()) {
                rulebooks.put(gameModule, ofGame);
            }
        });
        if (!folders.files().isEmpty()) {
            log.info(
                    "Rulebooks read from {}: {} (Games that have any: {})",
                    folders.root(),
                    rulebooks.values().stream().mapToInt(List::size).sum(),
                    rulebooks.size());
        }
        return Map.copyOf(rulebooks);
    }

    private static List<Rulebook> rulebooksAmong(List<Path> files) {
        IdGenerator keys = IdGenerator.builder().defaultId("rulebook").build();
        List<Rulebook> rulebooks = new ArrayList<>();
        for (Path file : files) {
            String name = file.getFileName().toString();
            if (!name.toLowerCase(Locale.ROOT).endsWith(MARKDOWN)) {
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
}
