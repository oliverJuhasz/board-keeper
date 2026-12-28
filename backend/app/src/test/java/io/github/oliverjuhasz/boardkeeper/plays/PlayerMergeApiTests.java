package io.github.oliverjuhasz.boardkeeper.plays;

import static io.github.oliverjuhasz.boardkeeper.jooq.Tables.PLAY;
import static io.github.oliverjuhasz.boardkeeper.jooq.Tables.PLAY_RESULT;
import static io.github.oliverjuhasz.boardkeeper.plays.PlayRequests.idOf;
import static io.github.oliverjuhasz.boardkeeper.plays.PlayRequests.pointsPlay;
import static io.github.oliverjuhasz.boardkeeper.plays.PlayRequests.scored;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.oliverjuhasz.boardkeeper.TestBrowser;
import io.github.oliverjuhasz.boardkeeper.TestDatabase;
import io.github.oliverjuhasz.boardkeeper.TestcontainersConfiguration;
import io.github.oliverjuhasz.boardkeeper.accounts.internal.TestAccounts;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.games.Game.RecordingDefaults;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.players.Player;
import io.github.oliverjuhasz.boardkeeper.players.Players;
import java.time.Duration;
import java.util.UUID;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Merging a duplicate Player into the Player who stays: here Dorka, who is Dora entered twice. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PlayerMergeApiTests {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private TestDatabase database;

    @Autowired
    private TestAccounts accounts;

    @Autowired
    private Games games;

    @Autowired
    private Players players;

    @Autowired
    private DSLContext dsl;

    private TestBrowser admin;
    private TestBrowser member;
    private UUID anna;
    private UUID bence;
    private UUID dora;
    private UUID dorka;
    private UUID azul;

    @BeforeEach
    void startWithADuplicate() {
        database.empty();
        anna = accounts.playerOf(accounts.admin("anna"));
        bence = accounts.playerOf(accounts.member("bence"));
        admin = accounts.signedIn(mvc, "anna");
        member = accounts.signedIn(mvc, "bence");
        dora = players.create("Dora").id();
        dorka = players.create("Dorka").id();
        azul = games.create("Azul", new RecordingDefaults(false, RecordingMode.POINTS, false)).id();
    }

    @Test
    void theDuplicatesPlaysMoveWithTheirResultsAsTheyWere() {
        String play = recorded("2026-03-01", scored(anna, 50), scored(dorka, 40));
        // A total the Game Module would not work out today: a merge is no Recalculation.
        dsl.update(PLAY_RESULT).set(PLAY_RESULT.TOTAL, 41).where(PLAY_RESULT.PLAYER_ID.eq(dorka)).execute();

        assertThat(merge(admin, dorka, dora)).hasStatusOk().bodyJson().isStrictlyEqualTo("{\"plays\": 1}");

        assertThat(admin.get("/api/plays/" + play))
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"results": [{"player": {"name": "Player of anna"}, "total": 50, "placing": 1},
                                     {"player": {"id": "%s", "name": "Dora"}, "scores": {"total": 40},
                                      "total": 41, "placing": 2, "won": false}]}
                        """.formatted(dora));
        assertThat(players.all()).extracting(Player::name).contains("Dora").doesNotContain("Dorka");
    }

    @Test
    void theStatisticsFollow() {
        recorded("2026-03-01", scored(anna, 50), scored(dorka, 60));
        recorded("2026-03-08", scored(anna, 50), scored(dora, 40));
        merge(admin, dorka, dora);

        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(admin.get("/api/stats/players/" + dora))
                        .bodyJson()
                        .isLenientlyEqualTo("{\"plays\": 2, \"againstOthers\": {\"plays\": 2, \"wins\": 1}}"));
    }

    @Test
    void aPlayTheDuplicateRecordedIsTheOthersToo() {
        String play = recorded("2026-03-01", scored(anna, 50), scored(bence, 40));
        // An Import can name a Player without an Account as the recorder.
        dsl.update(PLAY).set(PLAY.RECORDED_BY, dorka).execute();

        assertThat(merge(admin, dorka, dora)).bodyJson().isStrictlyEqualTo("{\"plays\": 0}");

        assertThat(admin.get("/api/plays/" + play)).bodyJson().extractingPath("$.recordedBy.name").isEqualTo("Dora");
    }

    @Test
    void theReviewCountsThePlaysAndChangesNothing() {
        recorded("2026-03-01", scored(anna, 50), scored(dorka, 40));
        recorded("2026-03-08", scored(anna, 50), scored(dorka, 40));

        assertThat(review(admin, dorka, dora))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("{\"plays\": 2, \"playedTogether\": []}");
        assertThat(players.find(dorka)).isPresent();
    }

    @Test
    void playersOfTheSamePlayCannotBeMerged() {
        recorded("2026-03-01", scored(anna, 50), scored(dorka, 40));
        String together = recorded("2026-03-08", scored(dora, 50), scored(dorka, 40));

        assertThat(review(admin, dorka, dora))
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"plays": 2, "playedTogether":
                          [{"playId": "%s", "playedOn": "2026-03-08", "game": {"name": "Azul"}}]}
                        """.formatted(together));
        assertRefused(merge(admin, dorka, dora), 409, "players.playedTogether");
        assertThat(playsOf(dorka)).isEqualTo(2);
        assertThat(playsOf(dora)).isEqualTo(1);
    }

    @Test
    void aPlayerWithAnAccountCanOnlyBeTheOneWhoStays() {
        recorded("2026-03-01", scored(anna, 50), scored(bence, 40));

        assertRefused(merge(admin, bence, dora), 409, "players.duplicateHasAccount");
        assertThat(playsOf(bence)).as("the Plays stay where they were").isEqualTo(1);

        assertThat(merge(admin, dora, bence)).hasStatusOk();
        assertThat(players.find(dora)).isEmpty();
    }

    @Test
    void anOpenInviteForTheDuplicateGoesWithThem() {
        assertThat(admin.post("/api/invites", "{\"playerId\": \"%s\"}".formatted(dorka))).hasStatusOk();

        assertThat(merge(admin, dorka, dora)).hasStatusOk();

        assertThat(admin.get("/api/invites")).bodyJson().isStrictlyEqualTo("[]");
    }

    @Test
    void mergingIsForAdminsOnly() {
        assertThat(review(member, dorka, dora)).hasStatus(403);
        assertThat(merge(member, dorka, dora)).hasStatus(403);
        assertThat(players.find(dorka)).isPresent();
    }

    @Test
    void bothPlayersHaveToExistAndDiffer() {
        assertRefused(merge(admin, dorka, dorka), 422, "players.mergedWithItself");
        assertRefused(merge(admin, dorka, UUID.randomUUID()), 404, "players.notFound");
        assertRefused(review(admin, UUID.randomUUID(), dora), 404, "players.notFound");
        assertThat(admin.post("/api/players/" + dorka + "/merge", "{}")).hasStatus(400);
        assertThat(players.find(dorka)).isPresent();
    }

    private String recorded(String playedOn, String... entries) {
        return idOf(admin.post("/api/plays", pointsPlay(azul, playedOn, entries)));
    }

    private int playsOf(UUID player) {
        return dsl.fetchCount(PLAY_RESULT, PLAY_RESULT.PLAYER_ID.eq(player));
    }

    private static MvcTestResult review(TestBrowser browser, UUID duplicate, UUID into) {
        return browser.get("/api/players/" + duplicate + "/merge?into=" + into);
    }

    private static MvcTestResult merge(TestBrowser browser, UUID duplicate, UUID into) {
        return browser.post("/api/players/" + duplicate + "/merge", "{\"intoPlayerId\": \"%s\"}".formatted(into));
    }

    private static void assertRefused(MvcTestResult result, int status, String code) {
        assertThat(result).hasStatus(status).bodyJson().isLenientlyEqualTo("{\"code\": \"%s\"}".formatted(code));
    }
}
