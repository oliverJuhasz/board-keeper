package io.github.oliverjuhasz.boardkeeper.accounts.internal;

import io.github.oliverjuhasz.boardkeeper.problems.Problem;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Limits how often someone can guess a password on the sign-in page. Wrong passwords are counted
 * for each username at each address, and for each address over all usernames. Whoever reaches a
 * limit has to wait before trying again from that address.
 *
 * <p>Nothing is counted for a username alone: if it were, a stranger who knows a username could keep
 * its owner from signing in. Guessing from many addresses at once therefore isn't stopped here;
 * the least length of a password ({@link AccountRules#MIN_PASSWORD_LENGTH}) is what makes it hopeless.
 *
 * <p>The counts are in memory only, so they start again when Board Keeper does.
 */
@Component
class SignInLimits {

    static final int MAX_PER_USERNAME = 10;
    static final int MAX_PER_ADDRESS = 50;

    /** Both how long wrong passwords are remembered, and how long the wait is. */
    static final Duration WAIT = Duration.ofMinutes(15);

    private static final Logger log = LoggerFactory.getLogger(SignInLimits.class);

    private final InstantSource clock;
    private final Map<UsernameAtAddress, Attempts> byUsername = new HashMap<>();
    private final Map<String, Attempts> byAddress = new HashMap<>();
    private Instant nextCleanUp = Instant.MIN;

    @Autowired
    SignInLimits() {
        this(InstantSource.system());
    }

    /** With a clock of its own, for tests. */
    SignInLimits(InstantSource clock) {
        this.clock = clock;
    }

    /**
     * Call this before checking a password. It counts the attempt as a wrong password straight away,
     * so that many requests at the same moment can't slip past the limit while their passwords are
     * being checked. If the password turns out right, {@link #passwordWasRight} takes it back.
     *
     * @throws Problem if there were too many wrong passwords already
     */
    synchronized void beforeChecking(String username, String address) {
        Instant now = clock.instant();
        forgetExpired(now);
        String network = networkOf(address);
        var key = new UsernameAtAddress(normalized(username), network);
        if (countOf(byAddress.get(network), now) >= MAX_PER_ADDRESS || countOf(byUsername.get(key), now) >= MAX_PER_USERNAME) {
            throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "session.tooManyAttempts");
        }
        int forUsername = count(byUsername, key, MAX_PER_USERNAME, now);
        int forAddress = count(byAddress, network, MAX_PER_ADDRESS, now);
        if (forUsername == MAX_PER_USERNAME || forAddress == MAX_PER_ADDRESS) {
            // Without the username: people sometimes type their password in its place.
            log.warn("Too many sign-in attempts from {}: a limit is reached for {} minutes", address, WAIT.toMinutes());
        }
    }

    /** Forgets the wrong passwords for this username here, and takes this attempt off the address. */
    synchronized void passwordWasRight(String username, String address) {
        String network = networkOf(address);
        byUsername.remove(new UsernameAtAddress(normalized(username), network));
        // Only this attempt: someone with an Account of their own could otherwise start the count
        // for their address again and again, and go on guessing the passwords of others.
        byAddress.computeIfPresent(
                network,
                (key, attempts) -> attempts.count() == 1 ? null : new Attempts(attempts.count() - 1, attempts.until()));
    }

    /** Forgets everything, for tests, which all sign in from the same address. */
    synchronized void clear() {
        byUsername.clear();
        byAddress.clear();
    }

    /** Adds one, and starts the wait when that reaches the limit. */
    private static <K> int count(Map<K, Attempts> counts, K key, int max, Instant now) {
        return counts.merge(key, new Attempts(1, now.plus(WAIT)), (earlier, first) -> {
                    if (earlier.isOver(now)) {
                        return first;
                    }
                    int count = earlier.count() + 1;
                    return new Attempts(count, count >= max ? now.plus(WAIT) : earlier.until());
                })
                .count();
    }

    private static int countOf(Attempts attempts, Instant now) {
        return attempts == null || attempts.isOver(now) ? 0 : attempts.count();
    }

    /**
     * Drops what is over. Going through everything on every attempt would be a waste, so what isn't
     * asked about may stay for up to a minute longer than it counts.
     */
    private void forgetExpired(Instant now) {
        if (now.isBefore(nextCleanUp)) {
            return;
        }
        byUsername.values().removeIf(attempts -> attempts.isOver(now));
        byAddress.values().removeIf(attempts -> attempts.isOver(now));
        nextCleanUp = now.plus(Duration.ofMinutes(1));
    }

    /** Usernames ignore capitals when signing in, so they do here too. */
    private static String normalized(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    /**
     * An IPv4 address as it is, and of an IPv6 address the first half. The second half is the
     * device's own to choose, so one device has more addresses than could ever be counted.
     */
    private static String networkOf(String address) {
        try {
            InetAddress parsed = InetAddress.ofLiteral(address);
            return parsed instanceof Inet6Address
                    ? HexFormat.of().formatHex(Arrays.copyOf(parsed.getAddress(), 8))
                    : parsed.getHostAddress();
        } catch (IllegalArgumentException e) {
            // Not an address, such as the "unknown" that some proxies send.
            return address;
        }
    }

    private record UsernameAtAddress(String username, String network) {}

    /** How many wrong passwords there were, and until when they count. */
    private record Attempts(int count, Instant until) {

        boolean isOver(Instant now) {
            return !now.isBefore(until);
        }
    }
}
