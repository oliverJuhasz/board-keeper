package io.github.oliverjuhasz.boardkeeper.games.internal;

import io.github.oliverjuhasz.boardkeeper.access.Permission;
import io.github.oliverjuhasz.boardkeeper.access.RequiresPermission;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.games.Game;
import io.github.oliverjuhasz.boardkeeper.games.Game.RecordingDefaults;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.games.internal.GameIcons.Icon;
import io.github.oliverjuhasz.boardkeeper.problems.Problem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code @Validated} has Spring check a {@code @Valid} request body on every call to this
 * controller, not only on the way in from HTTP, so that an MCP tool calling it is held to the same
 * rules (ADR 0025).
 */
@RestController
@Validated
@RequestMapping("/api/games")
@Tag(name = "Games")
class GameController {

    private final Games games;
    private final GameIcons icons;

    GameController(Games games, GameIcons icons) {
        this.games = games;
        this.icons = icons;
    }

    @GetMapping
    @Operation(summary = "List the Games in the catalogue by name", operationId = "listGames")
    List<GameResponse> list() {
        return games.all().stream().map(this::toResponse).toList();
    }

    /**
     * A browser keeps the picture for good if it is asked for by its version: another picture has
     * another version, and so another address. It then shows it without asking again, also without a
     * connection.
     */
    @GetMapping("/{id}/icon")
    @Operation(
            summary = "A Game's icon",
            description = "Only for a Game with an \"iconVersion\". Give that version, and the picture may be kept"
                    + " for good: the version changes when the picture does.",
            operationId = "getGameIcon")
    @ApiResponse(
            responseCode = "200",
            content = @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary")))
    ResponseEntity<byte[]> icon(@PathVariable UUID id, @RequestParam(required = false) String version) {
        Game game = games.find(id).orElseThrow(() -> Problem.notFound("games.notFound"));
        Icon icon = icons.of(game).orElseThrow(() -> Problem.notFound("games.noIcon"));
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(
                        icon.version().equals(version)
                                ? CacheControl.maxAge(Duration.ofDays(365)).cachePrivate().immutable()
                                : CacheControl.noCache())
                .body(icon.png());
    }

    @PostMapping
    @RequiresPermission(Permission.CREATE_GAMES)
    @Operation(
            summary = "Add a Game to the catalogue",
            description = "A Game added this way is scored by the Generic Module.",
            operationId = "createGame")
    GameResponse create(@Valid @RequestBody GameRequest body) {
        return toResponse(games.create(body.name(), body.defaults()));
    }

    @PutMapping("/{id}")
    @RequiresPermission(Permission.EDIT_GAMES)
    @Operation(
            summary = "Rename a Game and change how its Plays are recorded",
            description = "Not for a Game with a Game Module of its own.",
            operationId = "updateGame")
    GameResponse update(@PathVariable UUID id, @Valid @RequestBody GameRequest body) {
        return toResponse(games.update(id, body.name(), body.defaults()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission(Permission.REMOVE_GAMES)
    @Operation(
            summary = "Remove a Game",
            description = "Only a Game without Plays and without a Game Module of its own can be removed.",
            operationId = "removeGame")
    void remove(@PathVariable UUID id) {
        games.remove(id);
    }

    @Schema(requiredProperties = {"name", "cooperative", "recordingMode", "lowestScoreWins"})
    record GameRequest(
            @NotBlank @Size(max = Games.MAX_NAME_LENGTH) String name,
            @Schema(description = "Everyone wins or loses together, against the game") boolean cooperative,
            @NotNull RecordingMode recordingMode,
            @Schema(description = "For a competitive Play recorded in points: the lowest score wins")
                    boolean lowestScoreWins) {

        RecordingDefaults defaults() {
            return new RecordingDefaults(cooperative, recordingMode, lowestScoreWins);
        }
    }

    GameResponse toResponse(Game game) {
        return new GameResponse(
                game.id(),
                game.name(),
                game.gameModuleId(),
                games.moduleKeyOf(game).orElse(null),
                games.hasOwnModule(game),
                game.defaults().cooperative(),
                game.defaults().recordingMode(),
                game.defaults().lowestScoreWins(),
                icons.of(game).map(Icon::version).orElse(null));
    }

    @Schema(
            name = "Game",
            requiredProperties = {
                "id",
                "name",
                "gameModuleId",
                "hasOwnModule",
                "cooperative",
                "recordingMode",
                "lowestScoreWins"
            })
    record GameResponse(
            UUID id,
            @Schema(description = "The name as stored. A Game with a module of its own is shown under the name in the"
                            + " module's texts instead: \"<moduleKey>.name\".")
                    String name,
            UUID gameModuleId,
            @Schema(description = "The key of the Game Module that scores the Game, such as \"calico\". Absent when"
                            + " that module is not installed.")
                    String moduleKey,
            @Schema(description = "Whether the Game has a Game Module of its own. Such a Game cannot be edited or"
                            + " removed.")
                    boolean hasOwnModule,
            @Schema(description = "For a Game scored by the Generic Module: how its Plays are recorded by default")
                    boolean cooperative,
            RecordingMode recordingMode,
            boolean lowestScoreWins,
            @Schema(description = "Which picture the Game's icon is now, for asking for it at"
                            + " \"/api/games/{id}/icon\". Absent if the Game has none.")
                    String iconVersion) {}
}
