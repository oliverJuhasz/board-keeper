package io.github.oliverjuhasz.boardkeeper.games.internal;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.oliverjuhasz.boardkeeper.gameapi.GameModule;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.games.Game;
import io.github.oliverjuhasz.boardkeeper.games.Game.RecordingDefaults;
import io.github.oliverjuhasz.boardkeeper.games.GameFolders;
import io.github.oliverjuhasz.boardkeeper.games.GameModules;
import io.github.oliverjuhasz.boardkeeper.games.internal.GameIcons.Icon;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** Which picture is taken as a Game's icon, and which is left out with a warning (ADR 0026). */
@ExtendWith(OutputCaptureExtension.class)
class GameIconsTests {

    private static final GameModules GAME_MODULES = new GameModules(ServiceLoader.load(GameModule.class).stream()
            .map(ServiceLoader.Provider::get)
            .toList());

    /** What every PNG picture starts with. The rest doesn't matter here: only a browser reads it. */
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3};

    @TempDir
    private Path root;

    @Test
    void theIconIsThePngPictureOfThatNameInTheGamesFolder(CapturedOutput log) throws IOException {
        write("calico/Icon.PNG", PNG);
        write("calico/cover.png", new byte[] {1});
        write("spirit-island/Rulebook.md", new byte[] {1});

        assertThat(iconOf("calico")).hasValueSatisfying(icon -> assertThat(icon.png()).isEqualTo(PNG));
        assertThat(iconOf("spirit-island")).isEmpty();
        assertThat(log).contains("Icons read from " + root + ": 1").doesNotContain("WARN");
    }

    @Test
    void anotherPictureHasAnotherVersion() throws IOException {
        write("calico/icon.png", PNG);
        String version = iconOf("calico").orElseThrow().version();
        assertThat(iconOf("calico").orElseThrow().version()).isEqualTo(version);

        write("calico/icon.png", Arrays.copyOf(PNG, PNG.length + 1));
        assertThat(iconOf("calico").orElseThrow().version()).isNotEqualTo(version);
    }

    @Test
    void aPictureThatCannotBeAnIconIsLeftOutWithAWarning(CapturedOutput log) throws IOException {
        write("calico/icon.jpg", new byte[] {1});
        write("hadara/icon.png", "<svg onload=\"alert(1)\"/>".getBytes());
        write("harmonies/icon.png", new byte[0]);
        write("santorini/icon.png", Arrays.copyOf(PNG, GameIcons.MAX_BYTES + 1));

        assertThat(iconOf("calico")).isEmpty();
        assertThat(iconOf("hadara")).isEmpty();
        assertThat(iconOf("harmonies")).isEmpty();
        assertThat(iconOf("santorini")).isEmpty();
        assertThat(log)
                .contains("icon.jpg is left out: it has to be a PNG picture named icon.png")
                .contains(Path.of("hadara", "icon.png") + " is left out: it isn't a PNG picture")
                .contains(Path.of("harmonies", "icon.png") + " is left out: it isn't a PNG picture")
                .contains(Path.of("santorini", "icon.png") + " is left out: it is larger than 1 MB");
    }

    private Optional<Icon> iconOf(String gameModuleKey) {
        UUID gameModule = GAME_MODULES.all().stream()
                .filter(module -> module.key().equals(gameModuleKey))
                .findFirst()
                .orElseThrow()
                .id();
        Game game = new Game(
                UUID.randomUUID(), "A Game", gameModule, new RecordingDefaults(false, RecordingMode.POINTS, false));
        return new GameIcons(new GameFolders(root, GAME_MODULES)).of(game);
    }

    private void write(String file, byte[] content) throws IOException {
        Path path = root.resolve(file);
        Files.createDirectories(path.getParent());
        Files.write(path, content);
    }
}
