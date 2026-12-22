package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import java.util.List;

/**
 * A section of a Rulebook: a heading and what stands under it.
 *
 * @param key what the section is asked for by: the id that a link inside the Rulebook uses for the
 *     heading, such as {@code end-of-turn-sequence}. A second heading of the same words gets
 *     {@code -1} after it, and so on, as on GitHub.
 * @param level how deep the heading is, from 1 to 6
 * @param heading the words of the heading
 * @param above the headings this one stands under, from the outside in, without the Rulebook's title
 * @param page the printed page the section starts on; {@code null} if the Rulebook doesn't mark its
 *     pages
 * @param ownText what stands between the heading and the next heading, of whatever level
 * @param text the whole section: its heading, its own text and every section under it
 */
record Section(
        String key, int level, String heading, List<String> above, String page, String ownText, String text) {}
