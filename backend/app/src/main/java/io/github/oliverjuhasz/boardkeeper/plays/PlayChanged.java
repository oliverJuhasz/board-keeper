package io.github.oliverjuhasz.boardkeeper.plays;

import java.util.UUID;

/**
 * Published when a stored Play has changed: what was entered for it was edited, it got new Results
 * in a Recalculation, or one of its Players was merged into another.
 */
public record PlayChanged(UUID playId) {}
