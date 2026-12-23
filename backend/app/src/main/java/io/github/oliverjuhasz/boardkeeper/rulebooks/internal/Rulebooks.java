package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import io.github.oliverjuhasz.boardkeeper.games.Game;
import io.github.oliverjuhasz.boardkeeper.games.GameModules;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.problems.Problem;
import io.github.oliverjuhasz.boardkeeper.rulebooks.internal.RulebookSearch.Passage;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * The Rulebooks of this Installation's Games. They are read once, when Spring creates this service,
 * which is before the application takes any request (ADR 0026).
 */
@Service
class Rulebooks {

    private final Games games;
    private final Map<UUID, List<Rulebook>> byGameModule;
    private final Map<UUID, RulebookSearch> searchByGameModule;

    Rulebooks(@Value("${boardkeeper.content}") String folder, GameModules gameModules, Games games) {
        this.games = games;
        this.byGameModule = new RulebookFolder(Path.of(folder), gameModules).read();
        this.searchByGameModule = byGameModule.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> new RulebookSearch(entry.getValue())));
    }

    /** Every Game that has Rulebooks, ordered by name. */
    List<Game> gamesWithRulebooks() {
        return games.all().stream()
                .filter(game -> byGameModule.containsKey(game.gameModuleId()))
                .toList();
    }

    /** The Game's Rulebooks, in the order of their titles. Most Games have none. */
    List<Rulebook> of(UUID gameId) {
        return byGameModule.getOrDefault(gameModuleOf(gameId), List.of());
    }

    Rulebook find(UUID gameId, String key) {
        return of(gameId).stream()
                .filter(rulebook -> rulebook.key().equals(key))
                .findFirst()
                .orElseThrow(() -> Problem.notFound("rulebooks.notFound"));
    }

    /** What the Game's Rulebooks say about these words: see {@link RulebookSearch#search}. */
    Map<Rulebook, List<Passage>> search(UUID gameId, String words) {
        RulebookSearch search = searchByGameModule.get(gameModuleOf(gameId));
        return search == null ? Map.of() : search.search(words);
    }

    private UUID gameModuleOf(UUID gameId) {
        Game game = games.find(gameId).orElseThrow(() -> Problem.notFound("games.notFound"));
        return game.gameModuleId();
    }
}
