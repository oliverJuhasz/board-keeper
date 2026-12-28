package io.github.oliverjuhasz.boardkeeper.plays.internal;

import io.github.oliverjuhasz.boardkeeper.players.Players;
import io.github.oliverjuhasz.boardkeeper.plays.Play;
import io.github.oliverjuhasz.boardkeeper.plays.PlayChanged;
import io.github.oliverjuhasz.boardkeeper.plays.PlayHistory;
import io.github.oliverjuhasz.boardkeeper.plays.Plays;
import io.github.oliverjuhasz.boardkeeper.problems.Problem;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Merges a duplicate Player into the Player who stays: every Play of the duplicate becomes a Play of
 * the other, and the duplicate is removed. The Plays keep their Results as they are, because only
 * who the Player is changes, not what was entered for them.
 *
 * <p>It belongs to the plays module and not to the players module, because the Plays are what there
 * is to move, and the players module knows nothing about them.
 */
@Service
class PlayerMerges {

    private final PlayRepository repository;
    private final Players players;
    private final ApplicationEventPublisher events;

    PlayerMerges(PlayRepository repository, Players players, ApplicationEventPublisher events) {
        this.repository = repository;
        this.players = players;
        this.events = events;
    }

    /**
     * What a merge would do.
     *
     * @param plays how many Plays the duplicate took part in
     * @param playedTogether the Plays both took part in, the newest first, which stand in the way:
     *     one person can't be two Players in a Play. At most a page of them.
     */
    record Review(int plays, List<Play> playedTogether) {}

    @Transactional(readOnly = true)
    Review review(UUID duplicateId, UUID intoId) {
        checkDifferent(duplicateId, intoId);
        if (players.find(Set.of(duplicateId, intoId)).size() != 2) {
            throw Problem.notFound("players.notFound");
        }
        return new Review(repository.countOf(duplicateId), playedTogether(duplicateId, intoId, Plays.MAX_PAGE_SIZE));
    }

    /**
     * Merges the duplicate into the other Player, all in one transaction. It can't be undone.
     *
     * @return how many Plays the duplicate took part in, which are the other Player's now
     * @throws Problem {@code players.playedTogether} when a Play has both, and {@code
     *     players.duplicateHasAccount} when an Account claims the duplicate
     */
    @Transactional
    int merge(UUID duplicateId, UUID intoId) {
        checkDifferent(duplicateId, intoId);
        // Nobody can record a Play with either of them from here on, so what is checked below
        // still holds when the Plays are moved.
        if (players.lock(Set.of(duplicateId, intoId)).size() != 2) {
            throw Problem.notFound("players.notFound");
        }
        if (!playedTogether(duplicateId, intoId, 1).isEmpty()) {
            throw Problem.conflict("players.playedTogether");
        }

        List<UUID> moved = repository.replacePlayer(duplicateId, intoId);
        try {
            players.remove(duplicateId);
        } catch (Problem refusal) {
            // The Plays have moved, so only an Account can still refer to the duplicate. An open
            // Invite doesn't stand in the way: the database removes it together with its Player.
            throw refusal.code().equals("players.inUse") ? Problem.conflict("players.duplicateHasAccount") : refusal;
        }
        moved.forEach(playId -> events.publishEvent(new PlayChanged(playId)));
        return moved.size();
    }

    private List<Play> playedTogether(UUID duplicateId, UUID intoId, int limit) {
        return repository.findPage(
                new PlayHistory.Filter(null, Set.of(duplicateId, intoId), null, null), null, limit);
    }

    private static void checkDifferent(UUID duplicateId, UUID intoId) {
        if (duplicateId.equals(intoId)) {
            throw Problem.unprocessable("players.mergedWithItself");
        }
    }
}
