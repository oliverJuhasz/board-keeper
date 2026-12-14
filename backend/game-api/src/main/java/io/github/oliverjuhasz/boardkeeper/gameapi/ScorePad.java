package io.github.oliverjuhasz.boardkeeper.gameapi;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What is entered for a Play of a Game, described so that the core can check it and the
 * frontend can draw a form for it: the Game's score pad, with what the pad itself leaves
 * unsaid, such as how many can play and how a tie is decided.
 *
 * <p>The description holds only keys. The module's translation files hold what people read:
 *
 * <ul>
 *   <li>{@code <module>.expansion.<key>} for an Expansion;
 *   <li>{@code <module>.variant.<key>} for a Variant, and {@code <module>.variant.<key>.<option>}
 *       for each option of a choice;
 *   <li>{@code <module>.category.<key>} for a Score Category;
 *   <li>{@code <module>.victoryType.<key>} for a Victory Type;
 *   <li>{@code <module>.playerSetup.<key>} for a Player Setup choice, and
 *       {@code <module>.playerSetup.<key>.<option>} for each of its options;
 *   <li>{@code <module>.tie}, when {@code recorderDecidesTies} is set: how the Game decides a
 *       tie, for the recorder who is asked to say who won it.
 * </ul>
 *
 * @param minPlayers the fewest Players a Play can have
 * @param maxPlayers the most Players a Play can have; null when there is no limit. An Expansion
 *     can raise it for the Plays that are played with it.
 * @param variants the Variants a recorder chooses from, in the order to offer them
 * @param categories the Score Categories, in the order of the score pad. Empty for a Game without
 *     points, whose Plays are recorded with only the winner: see {@link #winnerOnly}.
 * @param tieBreakers how Players with equal totals are put in order, first one first. Empty when
 *     nothing that is entered can decide a tie.
 * @param recorderDecidesTies whether a tie for first place that is left after the
 *     {@code tieBreakers} is decided by something that is not entered. If so, the recorder is
 *     asked who won it. If not, such a tie is a shared win.
 * @param solo how a Solo Play is recorded; null for a Game that is not played alone, for which
 *     the constructors without it are shorter
 * @param expansions the Expansions a Play can be played with, in the order to offer them
 * @param victoryTypes the ways a Play can be won, in the order to offer them, the usual one
 *     first; empty for a Game that is won in one way only. A Solo Play has no Victory Type.
 * @param playerSetup the choices made for each Player, such as their Wonder, in the order to
 *     offer them; empty for a Game without Player Setup
 * @param cooperative whether the Players win or lose together, against the game. The Score
 *     Categories are then the group's, entered once for the whole Play, and a module that
 *     extends {@link CooperativeGameModule} works out the group's score from them. Make such a
 *     pad with {@link #cooperative}.
 * @param usualRecordingMode the Recording Mode a new Play starts with; the recorder can switch it,
 *     unless the pad has no Score Categories
 */
public record ScorePad(
        int minPlayers,
        Integer maxPlayers,
        List<Variant> variants,
        List<ScoreCategory> categories,
        List<TieBreaker> tieBreakers,
        boolean recorderDecidesTies,
        Solo solo,
        List<Expansion> expansions,
        List<VictoryType> victoryTypes,
        List<PlayerSetupChoice> playerSetup,
        boolean cooperative,
        RecordingMode usualRecordingMode) {

    public ScorePad {
        variants = List.copyOf(variants);
        categories = List.copyOf(categories);
        tieBreakers = List.copyOf(tieBreakers);
        expansions = List.copyOf(expansions);
        victoryTypes = List.copyOf(victoryTypes);
        playerSetup = List.copyOf(playerSetup);
        if (minPlayers < 1 || (maxPlayers != null && maxPlayers < minPlayers)) {
            throw new IllegalArgumentException("A score pad is for at least one Player, and for no more than its maximum");
        }
        if (solo != null && minPlayers != 1) {
            throw new IllegalArgumentException("A score pad with a way to record Solo Plays is for one Player or more");
        }
        boolean soloOnlyParts = variants.stream().anyMatch(Variant::soloOnly)
                || categories.stream().anyMatch(ScoreCategory::soloOnly);
        if (soloOnlyParts && solo == null) {
            throw new IllegalArgumentException("Only a score pad with a way to record Solo Plays has parts for Solo Plays only");
        }
        if (solo instanceof Solo.AgainstOpponent against && categories.stream().noneMatch(category ->
                category.key().equals(against.opponentCategory()) && category.soloOnly() && !category.countsTowardTotal())) {
            throw new IllegalArgumentException("The opponent's score '" + against.opponentCategory()
                    + "' has to be a Score Category for Solo Plays only that does not count toward the total");
        }

        // Variants and Expansions share the Setup, so their keys have to differ from each other.
        Set<String> setupKeys = new HashSet<>();
        for (Expansion expansion : expansions) {
            if (!setupKeys.add(expansion.key())) {
                throw new IllegalArgumentException("Two Expansions have the key '" + expansion.key() + "'");
            }
        }
        for (Variant variant : variants) {
            if (!setupKeys.add(variant.key())) {
                throw new IllegalArgumentException("Two Variants or Expansions have the key '" + variant.key() + "'");
            }
        }
        for (Variant variant : variants) {
            OnlyWhen onlyWhen = variant.onlyWhen();
            if (!possible(onlyWhen, variants, expansions)) {
                throw new IllegalArgumentException("The Variant '" + variant.key()
                        + "' depends on another Variant, an Expansion or a value that is not on the pad");
            }
            // One step at most, which also rules out depending on itself: what a Variant holds
            // then never hangs on a chain of others, which could go round in a circle.
            boolean onAVariantThatDepends = onlyWhen != null && variants.stream()
                    .anyMatch(other -> other.key().equals(onlyWhen.key()) && other.onlyWhen() != null);
            if (onAVariantThatDepends) {
                throw new IllegalArgumentException("The Variant '" + variant.key()
                        + "' can only depend on an Expansion, or on a Variant that is always chosen");
            }
        }
        Set<String> categoryKeys = new HashSet<>();
        for (ScoreCategory category : categories) {
            if (!categoryKeys.add(category.key())) {
                throw new IllegalArgumentException("Two Score Categories have the key '" + category.key() + "'");
            }
            if (!possible(category.onlyWhen(), variants, expansions)) {
                throw new IllegalArgumentException("The Score Category '" + category.key()
                        + "' depends on a Variant, an Expansion or a value that is not on the pad");
            }
        }
        for (TieBreaker tieBreaker : tieBreakers) {
            if (!categoryKeys.contains(tieBreaker.category())) {
                throw new IllegalArgumentException(
                        "The Tie-breaker '" + tieBreaker.category() + "' is not a Score Category of the pad");
            }
        }
        Set<String> victoryTypeKeys = new HashSet<>();
        for (VictoryType victoryType : victoryTypes) {
            if (!victoryTypeKeys.add(victoryType.key())) {
                throw new IllegalArgumentException("Two Victory Types have the key '" + victoryType.key() + "'");
            }
            if (!possible(victoryType.onlyWhen(), variants, expansions)) {
                throw new IllegalArgumentException("The Victory Type '" + victoryType.key()
                        + "' depends on a Variant, an Expansion or a value that is not on the pad");
            }
        }
        if (victoryTypes.size() == 1) {
            throw new IllegalArgumentException("A Game won in one way only has no Victory Types");
        }
        if (!victoryTypes.isEmpty() && victoryTypes.getFirst().onlyWhen() != null) {
            throw new IllegalArgumentException("The first Victory Type is the usual one, so it has to be always possible");
        }
        Set<String> expansionKeys = new HashSet<>();
        expansions.forEach(expansion -> expansionKeys.add(expansion.key()));
        Set<String> choiceKeys = new HashSet<>();
        for (PlayerSetupChoice choice : playerSetup) {
            if (!choiceKeys.add(choice.key())) {
                throw new IllegalArgumentException("Two Player Setup choices have the key '" + choice.key() + "'");
            }
            if (!expansionKeys.containsAll(choice.optionsOnlyWith().values())) {
                throw new IllegalArgumentException("The Player Setup choice '" + choice.key()
                        + "' has an option that comes with an Expansion that is not on the pad");
            }
        }
        for (Expansion expansion : expansions) {
            if (expansion.maxPlayers() != null && (maxPlayers == null || expansion.maxPlayers() <= maxPlayers)) {
                throw new IllegalArgumentException("The Expansion '" + expansion.key()
                        + "' can only raise the most Players a Play can have, to more than the pad's own maximum");
            }
        }
        if (!cooperative && categories.stream().anyMatch(ScoreCategory::afterVictoryOnly)) {
            throw new IllegalArgumentException("Only a cooperative score pad has rows that are scored after a victory only");
        }
        if (usualRecordingMode == null) {
            throw new IllegalArgumentException("A score pad says which Recording Mode a Play starts with");
        }
        if (cooperative && (solo != null || !tieBreakers.isEmpty() || recorderDecidesTies || !victoryTypes.isEmpty())) {
            throw new IllegalArgumentException(
                    "A cooperative score pad has no Solo Plays, Tie-breakers or Victory Types: the group wins or loses");
        }
        if (categories.isEmpty()) {
            // Nothing is counted, so there are no totals to tie, to play alone for, or to win on.
            if (usualRecordingMode != RecordingMode.WINNER_ONLY) {
                throw new IllegalArgumentException("A score pad without Score Categories records only the winner");
            }
            if (solo != null || recorderDecidesTies || victoryTypes.stream().anyMatch(VictoryType::onPoints)) {
                throw new IllegalArgumentException(
                        "A score pad without Score Categories has no Solo Plays, ties or Victory Types on points");
            }
        }
    }

    /**
     * The score pad of a Game without points, such as Santorini, which is won by a move on the
     * board rather than by counting anything. It has no Score Categories, so its Plays are recorded
     * with only the winner, and the recorder can't switch them to points. Without points nobody can
     * tie, so a Play has one winner.
     *
     * @param expansions the Expansions a Play can be played with, in the order to offer them
     * @param variants the Variants a recorder chooses from, in the order to offer them
     * @param playerSetup the choices made for each Player, such as their God Power, in the order to
     *     offer them
     */
    public static ScorePad winnerOnly(
            int minPlayers,
            Integer maxPlayers,
            List<Expansion> expansions,
            List<Variant> variants,
            List<PlayerSetupChoice> playerSetup) {
        return new ScorePad(
                minPlayers,
                maxPlayers,
                variants,
                List.of(),
                List.of(),
                false,
                null,
                expansions,
                List.of(),
                playerSetup,
                false,
                RecordingMode.WINNER_ONLY);
    }

    /**
     * Whether a Play can be recorded in points: whether the pad has Score Categories. A Play of a
     * Game without them is recorded with only its one winner, or only whether the group won.
     */
    public boolean hasPoints() {
        return !categories.isEmpty();
    }

    /**
     * The score pad of a Cooperative Game, which the Players win or lose together. Its Score
     * Categories are the group's, entered once for the Play, from which the module works out the
     * group's score.
     *
     * @param categories the group's rows, in the order of the score pad
     * @param usualRecordingMode how a new Play starts: with the score, or with only whether the
     *     group won
     */
    public static ScorePad cooperative(
            int minPlayers,
            Integer maxPlayers,
            List<Expansion> expansions,
            List<Variant> variants,
            List<ScoreCategory> categories,
            List<PlayerSetupChoice> playerSetup,
            RecordingMode usualRecordingMode) {
        return new ScorePad(
                minPlayers,
                maxPlayers,
                variants,
                categories,
                List.of(),
                false,
                null,
                expansions,
                List.of(),
                playerSetup,
                true,
                usualRecordingMode);
    }

    /** A competitive score pad, whose Plays start with Recording Mode "Points". */
    public ScorePad(
            int minPlayers,
            Integer maxPlayers,
            List<Variant> variants,
            List<ScoreCategory> categories,
            List<TieBreaker> tieBreakers,
            boolean recorderDecidesTies,
            Solo solo,
            List<Expansion> expansions,
            List<VictoryType> victoryTypes,
            List<PlayerSetupChoice> playerSetup) {
        this(minPlayers, maxPlayers, variants, categories, tieBreakers, recorderDecidesTies, solo, expansions,
                victoryTypes, playerSetup, false, RecordingMode.POINTS);
    }

    /** A score pad without Player Setup. */
    public ScorePad(
            int minPlayers,
            Integer maxPlayers,
            List<Variant> variants,
            List<ScoreCategory> categories,
            List<TieBreaker> tieBreakers,
            boolean recorderDecidesTies,
            Solo solo,
            List<Expansion> expansions,
            List<VictoryType> victoryTypes) {
        this(minPlayers, maxPlayers, variants, categories, tieBreakers, recorderDecidesTies, solo, expansions,
                victoryTypes, List.of());
    }

    /** A score pad for a Game that is not played alone. */
    public ScorePad(
            int minPlayers,
            Integer maxPlayers,
            List<Variant> variants,
            List<ScoreCategory> categories,
            List<TieBreaker> tieBreakers,
            boolean recorderDecidesTies) {
        this(minPlayers, maxPlayers, variants, categories, tieBreakers, recorderDecidesTies, null);
    }

    /** A score pad without Expansions, for a Game that is won in one way only. */
    public ScorePad(
            int minPlayers,
            Integer maxPlayers,
            List<Variant> variants,
            List<ScoreCategory> categories,
            List<TieBreaker> tieBreakers,
            boolean recorderDecidesTies,
            Solo solo) {
        this(minPlayers, maxPlayers, variants, categories, tieBreakers, recorderDecidesTies, solo, List.of(), List.of(),
                List.of());
    }

    /** Whether a condition names a Variant or an Expansion of the pad, with a value it can have. */
    private static boolean possible(OnlyWhen onlyWhen, List<Variant> variants, List<Expansion> expansions) {
        if (onlyWhen == null) {
            return true;
        }
        return variants.stream().anyMatch(variant ->
                        variant.key().equals(onlyWhen.key()) && variant.allows(onlyWhen.value()))
                || expansions.stream().anyMatch(expansion ->
                        expansion.key().equals(onlyWhen.key()) && Expansion.allows(onlyWhen.value()));
    }

    /** The Score Categories that are on the pad for a Play with this Setup. */
    public List<ScoreCategory> categoriesFor(Map<String, String> setup, boolean soloPlay) {
        return categories.stream()
                .filter(category -> soloPlay || !category.soloOnly())
                .filter(category -> holds(category.onlyWhen(), setup))
                .toList();
    }

    /**
     * The group's rows of a cooperative pad for a Play with this Setup, after a victory or a
     * defeat. Rows that are scored after a victory only are left out of a defeat.
     */
    public List<ScoreCategory> groupCategoriesFor(Map<String, String> setup, boolean won) {
        return categoriesFor(setup, false).stream()
                .filter(category -> won || !category.afterVictoryOnly())
                .toList();
    }

    /**
     * The most Players a Play with this Setup can have: the pad's own maximum, or more, if an
     * Expansion it is played with allows more. Null when there is no limit.
     */
    public Integer maxPlayersFor(Map<String, String> setup) {
        Integer most = maxPlayers;
        for (Expansion expansion : expansions) {
            if (expansion.maxPlayers() != null && Expansion.WITH.equals(valueOf(expansion.key(), setup))) {
                most = Math.max(most, expansion.maxPlayers());
            }
        }
        return most;
    }

    /**
     * The Variants that are chosen for a Play with this Setup: those for Solo Plays only are left
     * out of other Plays, and those that depend on the Setup are left out where it doesn't hold.
     */
    public List<Variant> variantsFor(Map<String, String> setup, boolean soloPlay) {
        return variants.stream()
                .filter(variant -> soloPlay || !variant.soloOnly())
                .filter(variant -> holds(variant.onlyWhen(), setup))
                .toList();
    }

    /** The ways a Play with this Setup can be won. */
    public List<VictoryType> victoryTypesFor(Map<String, String> setup) {
        return victoryTypes.stream()
                .filter(victoryType -> holds(victoryType.onlyWhen(), setup))
                .toList();
    }

    /** Whether a Setup meets a condition. No condition is always met. */
    public boolean holds(OnlyWhen onlyWhen, Map<String, String> setup) {
        return onlyWhen == null || onlyWhen.value().equals(valueOf(onlyWhen.key(), setup));
    }

    /**
     * What a Setup holds for a Variant or an Expansion: what was chosen, or else the Variant's
     * default. An Expansion that was not chosen was not played with. A Variant that the Setup
     * doesn't ask for, such as how Cave vs Cave's first era was played in a Play without the
     * second, holds its default, so the rows that depend on it are those of the usual game.
     */
    public String valueOf(String setupKey, Map<String, String> setup) {
        if (expansions.stream().anyMatch(expansion -> expansion.key().equals(setupKey))) {
            return setup.getOrDefault(setupKey, Expansion.WITHOUT);
        }
        Variant variant = variants.stream()
                .filter(candidate -> candidate.key().equals(setupKey))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No Variant or Expansion '" + setupKey + "' on the pad"));
        if (!holds(variant.onlyWhen(), setup)) {
            return variant.defaultValue();
        }
        return setup.getOrDefault(setupKey, variant.defaultValue());
    }
}
