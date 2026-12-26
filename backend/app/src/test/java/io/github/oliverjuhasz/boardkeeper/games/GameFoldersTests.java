package io.github.oliverjuhasz.boardkeeper.games;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.oliverjuhasz.boardkeeper.gameapi.GameModule;
import java.io.IOException;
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

/** Which files belong to which Game, and which folders are left out with a warning (ADR 0026). */
@ExtendWith(OutputCaptureExtension.class)
class GameFoldersTests {

    private static final GameModules GAME_MODULES = new GameModules(ServiceLoader.load(GameModule.class).stream()
            .map(ServiceLoader.Provider::get)
            .toList());

    @TempDir
    private Path root;

    @Test
    void aGamesFolderIsNamedAfterItsModulesKey() throws IOException {
        write("calico/Rulebook.md");
        write("calico/icon.png");
        write("calico/pictures/cat.png");
        write("spirit-island/Rulebook.md");
        write("README.md");

        Map<UUID, List<Path>> files = files();

        assertThat(files).containsOnlyKeys(idOf("calico"), idOf("spirit-island"));
        assertThat(files.get(idOf("calico")))
                .containsExactly(root.resolve("calico/icon.png"), root.resolve("calico/Rulebook.md"));
    }

    @Test
    void theFolderNeedNotExist(CapturedOutput log) {
        assertThat(new GameFolders(root.resolve("missing"), GAME_MODULES).files()).isEmpty();
        assertThat(log).contains("no Rulebooks and no icons").doesNotContain("WARN");
    }

    @Test
    void theFolderMayHoldNothingForAnyGame(CapturedOutput log) throws IOException {
        write("Rulebook.md");

        assertThat(files()).isEmpty();
        assertThat(log).contains("has no folder for any Game").doesNotContain("WARN");
    }

    @Test
    void aFolderThatNoGameModuleKnowsIsLeftOutWithAWarning(CapturedOutput log) throws IOException {
        write("calicoo/Rulebook.md");
        write("generic/Rulebook.md");
        write("calico/Rulebook.md");

        assertThat(files()).containsOnlyKeys(idOf("calico"));
        assertThat(log).contains("no Game Module has the key 'calicoo'").contains("no Game Module has the key 'generic'");
    }

    @Test
    void whatBelongsToProgramsIsPassedOverInSilence(CapturedOutput log) throws IOException {
        write(".git/HEAD");
        write("@eaDir/thumbnail.md");
        write("calico/._Rulebook.md");
        write("calico/Rulebook.md");

        assertThat(files()).isEqualTo(Map.of(idOf("calico"), List.of(root.resolve("calico/Rulebook.md"))));
        assertThat(log).doesNotContain("WARN");
    }

    private Map<UUID, List<Path>> files() {
        return new GameFolders(root, GAME_MODULES).files();
    }

    private void write(String file) throws IOException {
        Path path = root.resolve(file);
        Files.createDirectories(path.getParent());
        Files.writeString(path, "something");
    }

    private static UUID idOf(String key) {
        return GAME_MODULES.all().stream()
                .filter(module -> module.key().equals(key))
                .findFirst()
                .orElseThrow()
                .id();
    }
}
