package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.commonmark.ext.heading.anchor.IdGenerator;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Document;
import org.commonmark.node.Heading;
import org.commonmark.node.Node;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.text.TextContentRenderer;

/**
 * A Rulebook: a Markdown text and the sections its headings divide it into.
 *
 * @param key what the Rulebook is asked for by, made from its title, such as {@code code-of-laws}.
 *     No two Rulebooks of a Game share one.
 * @param title what people know it by, such as "Code of Laws"
 * @param text all of it, in Markdown
 * @param sections every section, in the order they stand in the text
 */
record Rulebook(String key, String title, String text, List<Section> sections) {

    /**
     * CommonMark is the standard that says how Markdown is read. "Source spans" say where in the
     * text a heading stands, which is all that is needed here: the text itself is passed on as it is.
     */
    private static final Parser MARKDOWN =
            Parser.builder().includeSourceSpans(IncludeSourceSpans.BLOCKS).build();

    private static final TextContentRenderer WORDS = TextContentRenderer.builder().build();

    /** Marks where a printed page starts: {@code <a id="page-12"></a>}. */
    private static final Pattern PAGE = Pattern.compile("<a\\s+id=\"page-([^\"]+)\"\\s*>\\s*</a>");

    static Rulebook of(String key, String title, String text) {
        return new Rulebook(key, title, text, sectionsOf(title, text));
    }

    Optional<Section> section(String key) {
        return sections.stream().filter(section -> section.key().equals(key)).findFirst();
    }

    /** Whether there is anything to read in a piece of a Rulebook, apart from the marks of its pages. */
    static boolean hasWords(String text) {
        return !PAGE.matcher(text).replaceAll("").isBlank();
    }

    /**
     * The printed page a piece of a Rulebook ends on, which is where the next piece starts.
     *
     * @param startsOn the page the piece starts on; {@code null} if it isn't known
     */
    static String pageAfter(String text, String startsOn) {
        Map.Entry<Integer, String> last = pagesOf(text).lastEntry();
        return last == null ? startsOn : last.getValue();
    }

    private record Found(String key, int level, String heading, int start, int endOfHeading) {}

    private static List<Section> sectionsOf(String title, String text) {
        Node document = MARKDOWN.parse(text);
        IdGenerator keys = IdGenerator.builder().defaultId("section").build();
        List<Found> found = new ArrayList<>();
        document.accept(new AbstractVisitor() {
            @Override
            public void visit(Heading heading) {
                String words = WORDS.render(heading).strip();
                // Every heading takes an id, so that the numbers of repeated ones come out right...
                String key = keys.generateId(words);
                // ...but one inside a quotation or a list divides nothing.
                if (heading.getParent() instanceof Document) {
                    var first = heading.getSourceSpans().getFirst();
                    var last = heading.getSourceSpans().getLast();
                    found.add(new Found(
                            key,
                            heading.getLevel(),
                            words,
                            first.getInputIndex(),
                            last.getInputIndex() + last.getLength()));
                }
            }
        });
        // What stands before the first heading, which is everything in a text without any.
        int beforeHeadings = found.isEmpty() ? text.length() : found.getFirst().start();
        if (hasWords(text.substring(0, beforeHeadings))) {
            found.addFirst(new Found(keys.generateId(title), 1, title, 0, 0));
        }
        NavigableMap<Integer, String> pages = pagesOf(text);
        boolean titled = found.stream().filter(section -> section.level() == 1).count() == 1
                && found.getFirst().level() == 1;

        List<Section> sections = new ArrayList<>();
        List<Found> above = new ArrayList<>();
        for (int i = 0; i < found.size(); i++) {
            Found section = found.get(i);
            above.removeIf(outer -> outer.level() >= section.level());
            int next = i + 1 < found.size() ? found.get(i + 1).start() : text.length();
            int end = found.subList(i + 1, found.size()).stream()
                    .filter(later -> later.level() <= section.level())
                    .mapToInt(Found::start)
                    .findFirst()
                    .orElse(text.length());
            Map.Entry<Integer, String> page = pages.floorEntry(section.start());
            sections.add(new Section(
                    section.key(),
                    section.level(),
                    section.heading(),
                    above.stream().map(Found::heading).toList(),
                    page == null ? null : page.getValue(),
                    text.substring(section.endOfHeading(), next).strip(),
                    text.substring(section.start(), end).strip()));
            // A single heading of the first level, at the top, is the Rulebook's title.
            if (!(titled && i == 0)) {
                above.add(section);
            }
        }
        return List.copyOf(sections);
    }

    /** Where in the text each printed page starts. */
    private static NavigableMap<Integer, String> pagesOf(String text) {
        NavigableMap<Integer, String> pages = new TreeMap<>();
        Matcher marks = PAGE.matcher(text);
        while (marks.find()) {
            pages.put(marks.start(), marks.group(1));
        }
        return pages;
    }
}
