package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.oliverjuhasz.boardkeeper.gameapi.GameModule;
import io.github.oliverjuhasz.boardkeeper.games.GameModules;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** What is taken from the folder with the Rulebooks, and what is left out with a warning (ADR 0026). */
@ExtendWith(OutputCaptureExtension.class)
class RulebookFolderTests {

    private static final GameModules GAME_MODULES = new GameModules(ServiceLoader.load(GameModule.class).stream()
            .map(ServiceLoader.Provider::get)
            .toList());

    @TempDir
    private Path folder;

    @Test
    void everyMarkdownFileInAGamesFolderIsARulebook() throws IOException {
        write("calico/Rulebook.md", "# Rules");
        write("calico/cats and Buttons.MD", "# Cats");
        write("calico/icon.png", "no Rulebook");
        write("calico/pictures/cat.md", "no Rulebook either");
        write("spirit-island/Rulebook.md", "# Island");
        write("README.md", "about this folder");

        Map<UUID, List<Rulebook>> rulebooks = read();

        assertThat(rulebooks).containsOnlyKeys(idOf("calico"), idOf("spirit-island"));
        assertThat(rulebooks.get(idOf("calico")))
                .extracting(Rulebook::key, Rulebook::title)
                .containsExactly(
                        tuple("cats-and-buttons", "cats and Buttons"),
                        tuple("rulebook", "Rulebook"));
    }

    @Test
    void titlesThatMakeTheSameKeyStillGetOneEach() throws IOException {
        write("calico/Solo.md", "# One");
        write("calico/Solo!.md", "# Two");

        assertThat(read().get(idOf("calico"))).extracting(Rulebook::key).containsExactlyInAnyOrder("solo", "solo-1");
    }

    @Test
    void withoutTheFolderThereAreNoRulebooks(CapturedOutput log) {
        assertThat(new RulebookFolder(folder.resolve("missing"), GAME_MODULES).read()).isEmpty();
        assertThat(log).contains("has no Rulebooks").doesNotContain("WARN");
    }

    @Test
    void aFolderThatNoGameModuleKnowsIsLeftOutWithAWarning(CapturedOutput log) throws IOException {
        write("calicoo/Rulebook.md", "# Rules");
        write("generic/Rulebook.md", "# Rules");
        write("calico/Rulebook.md", "# Rules");

        assertThat(read()).containsOnlyKeys(idOf("calico"));
        assertThat(log).contains("no Game Module has the key 'calicoo'").contains("no Game Module has the key 'generic'");
    }

    @Test
    void whatBelongsToProgramsIsPassedOverInSilence(CapturedOutput log) throws IOException {
        write(".git/HEAD", "ref: refs/heads/main");
        write("@eaDir/thumbnail.md", "of a NAS");
        write("calico/._Rulebook.md", "of a Mac");
        write("calico/Rulebook.md", "# Rules");

        assertThat(read().get(idOf("calico"))).extracting(Rulebook::title).containsExactly("Rulebook");
        assertThat(log).doesNotContain("WARN");
    }

    @Test
    void aFileThatCannotBeUsedIsLeftOutWithAWarning(CapturedOutput log) throws IOException {
        write("calico/Empty.md", " \n<a id=\"page-1\"></a>\n");
        Files.write(folder.resolve("calico/Latin.md"), "Játékszabály".getBytes(StandardCharsets.ISO_8859_1));
        write("calico/Rulebook.md", "# Rules");

        assertThat(read().get(idOf("calico"))).extracting(Rulebook::title).containsExactly("Rulebook");
        assertThat(log).contains("Empty.md is left out: it is empty").contains("Latin.md is left out: it can't be read");
    }

    @Test
    void aFileWrittenOnWindowsReadsTheSame() throws IOException {
        write("calico/Rulebook.md", "\uFEFF# Rules\r\n\r\n## Vége\r\n\r\nVége.\r\n");

        Rulebook rulebook = read().get(idOf("calico")).getFirst();

        assertThat(rulebook.text()).startsWith("# Rules\n");
        assertThat(rulebook.section("vége").orElseThrow().text()).isEqualTo("## Vége\n\nVége.");
    }

    /** Without a file, because Java writes such a name only where the system's language settings are UTF-8. */
    @Test
    void aNameWrittenOnAMacReadsTheSame() {
        assertThat(RulebookFolder.titleOf("Szaba\u0301lyok.md")).isEqualTo("Szabályok");
    }

    private Map<UUID, List<Rulebook>> read() {
        return new RulebookFolder(folder, GAME_MODULES).read();
    }

    private void write(String file, String text) throws IOException {
        Path path = folder.resolve(file);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text);
    }

    private static UUID idOf(String key) {
        return GAME_MODULES.all().stream()
                .filter(module -> module.key().equals(key))
                .findFirst()
                .orElseThrow()
                .id();
    }
}
