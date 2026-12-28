package io.github.oliverjuhasz.boardkeeper.plays.internal;

import io.github.oliverjuhasz.boardkeeper.access.Permission;
import io.github.oliverjuhasz.boardkeeper.access.RequiresPermission;
import io.github.oliverjuhasz.boardkeeper.games.Game;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.plays.Play;
import io.github.oliverjuhasz.boardkeeper.plays.internal.PlayController.GameReference;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Merging duplicate Players. Admin work, so it has no MCP tools (ADR 0025). */
@RestController
@RequestMapping("/api/players/{id}/merge")
@Tag(name = "Players")
class PlayerMergeController {

    private final PlayerMerges merges;
    private final Games games;

    PlayerMergeController(PlayerMerges merges, Games games) {
        this.merges = merges;
        this.games = games;
    }

    @GetMapping
    @RequiresPermission(Permission.MERGE_PLAYERS)
    @Operation(
            summary = "Review merging a Player into another",
            description = "Says how many Plays would move, and which Plays stand in the way because both took part"
                    + " in them. Nothing is changed. For Admins only.",
            operationId = "reviewPlayerMerge")
    PlayerMergeReviewResponse review(
            @Parameter(description = "The duplicate, who would be removed") @PathVariable UUID id,
            @Parameter(description = "The Player who would stay") @RequestParam UUID into) {
        PlayerMerges.Review review = merges.review(id, into);
        Map<UUID, Game> gamesById = games.find(
                review.playedTogether().stream().map(Play::gameId).collect(Collectors.toSet()));
        return new PlayerMergeReviewResponse(
                review.plays(),
                review.playedTogether().stream()
                        .map(play -> new PlayedTogetherResponse(
                                play.id(), play.playedOn(), GameReference.to(gamesById.get(play.gameId()), games)))
                        .toList());
    }

    @PostMapping
    @RequiresPermission(Permission.MERGE_PLAYERS)
    @Operation(
            summary = "Merge a Player into another",
            description = "Moves every Play of the duplicate to the Player who stays, Results unchanged, and removes"
                    + " the duplicate with any open Invite for them. It can't be undone. Refused with"
                    + " players.playedTogether when both took part in the same Play, and with"
                    + " players.duplicateHasAccount when the duplicate has an Account. For Admins only.",
            operationId = "mergePlayer")
    PlayerMergeResponse merge(
            @Parameter(description = "The duplicate, who is removed") @PathVariable UUID id,
            @Valid @RequestBody PlayerMergeRequest body) {
        return new PlayerMergeResponse(merges.merge(id, body.intoPlayerId()));
    }

    @Schema(name = "PlayerMerge", requiredProperties = "intoPlayerId")
    record PlayerMergeRequest(@NotNull @Schema(description = "The Player who stays") UUID intoPlayerId) {}

    @Schema(
            name = "PlayerMergeReview",
            requiredProperties = {"plays", "playedTogether"})
    record PlayerMergeReviewResponse(
            @Schema(description = "How many Plays the duplicate took part in") int plays,
            @Schema(description = "The Plays both took part in, the newest first and at most 100. The merge is"
                            + " refused while there are any.")
                    List<PlayedTogetherResponse> playedTogether) {}

    @Schema(
            name = "PlayedTogether",
            requiredProperties = {"playId", "playedOn", "game"})
    record PlayedTogetherResponse(UUID playId, LocalDate playedOn, GameReference game) {}

    @Schema(name = "PlayerMergeResult", requiredProperties = "plays")
    record PlayerMergeResponse(@Schema(description = "How many Plays moved") int plays) {}
}
