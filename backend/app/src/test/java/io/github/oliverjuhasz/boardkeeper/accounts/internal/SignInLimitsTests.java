package io.github.oliverjuhasz.boardkeeper.accounts.internal;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.oliverjuhasz.boardkeeper.problems.Problem;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** The counting itself, with a clock the tests move. {@link SignInTests} tests it through the API. */
class SignInLimitsTests {

    private static final String HOME = "203.0.113.7";
    private static final String ELSEWHERE = "198.51.100.20";

    private Instant now = Instant.parse("2026-12-27T20:00:00Z");
    private final SignInLimits limits = new SignInLimits(() -> now);

    @Test
    void aLimitForAUsernameLeavesOtherUsernamesAndAddressesAlone() {
        wrong(SignInLimits.MAX_PER_USERNAME, "bence", HOME);

        assertRefused("bence", HOME);
        assertAllowed("anna", HOME);
        assertAllowed("bence", ELSEWHERE);
    }

    @Test
    void theWaitIsOverAfterFifteenMinutesAndTryingMeanwhileDoesNotLengthenIt() {
        wrong(SignInLimits.MAX_PER_USERNAME, "bence", HOME);

        now = now.plus(SignInLimits.WAIT).minusSeconds(1);
        assertRefused("bence", HOME);

        now = now.plusSeconds(1);
        assertAllowed("bence", HOME);
    }

    @Test
    void theWaitStartsAtTheLastWrongPassword() {
        wrong(SignInLimits.MAX_PER_USERNAME - 1, "bence", HOME);
        now = now.plus(Duration.ofMinutes(14));
        wrong(1, "bence", HOME);

        now = now.plus(Duration.ofMinutes(14));
        assertRefused("bence", HOME);
    }

    @Test
    void wrongPasswordsAreForgottenAfterFifteenMinutes() {
        wrong(SignInLimits.MAX_PER_USERNAME - 1, "bence", HOME);
        now = now.plus(SignInLimits.WAIT);

        wrong(SignInLimits.MAX_PER_USERNAME - 1, "bence", HOME);
        assertAllowed("bence", HOME);
    }

    @Test
    void theRightPasswordStartsTheCountForItsUsernameAgain() {
        wrong(SignInLimits.MAX_PER_USERNAME - 1, "bence", HOME);
        right("bence", HOME);

        wrong(SignInLimits.MAX_PER_USERNAME - 1, "bence", HOME);
        assertAllowed("bence", HOME);
    }

    @Test
    void anAddressHasALimitOverAllUsernamesWhichSigningInDoesNotLift() {
        for (int i = 0; i < SignInLimits.MAX_PER_ADDRESS - 1; i++) {
            wrong(1, "guess" + i, HOME);
        }
        right("bence", HOME);
        wrong(1, "one-more", HOME);

        assertRefused("bence", HOME);
        assertAllowed("bence", ELSEWHERE);
    }

    @Test
    void ipv6AddressesOfOneNetworkCountAsOne() {
        for (int i = 1; i <= SignInLimits.MAX_PER_USERNAME; i++) {
            wrong(1, "bence", "2001:db8:1:2::" + i);
        }

        assertRefused("bence", "2001:db8:1:2:aaaa:bbbb:cccc:dddd");
        assertAllowed("bence", "2001:db8:1:3::1");
    }

    @Test
    void somethingThatIsNoAddressIsCountedAsItIs() {
        wrong(SignInLimits.MAX_PER_USERNAME, "bence", "unknown");

        assertRefused("bence", "unknown");
        assertAllowed("bence", HOME);
    }

    private void wrong(int times, String username, String address) {
        for (int i = 0; i < times; i++) {
            limits.beforeChecking(username, address);
        }
    }

    private void right(String username, String address) {
        limits.beforeChecking(username, address);
        limits.passwordWasRight(username, address);
    }

    private void assertAllowed(String username, String address) {
        assertThatCode(() -> limits.beforeChecking(username, address)).doesNotThrowAnyException();
    }

    private void assertRefused(String username, String address) {
        assertThatThrownBy(() -> limits.beforeChecking(username, address))
                .isInstanceOf(Problem.class)
                .hasMessage("session.tooManyAttempts");
    }
}
