package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.en.EnglishAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.BooleanClause.Occur;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.BoostQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.apache.lucene.util.QueryBuilder;

/**
 * Searches the Rulebooks of one Game for words.
 *
 * <p>Lucene keeps an index: for every word, the passages it stands in. It ranks the passages that
 * hold any of the words asked for: a rare word counts for more than a common one, and a short
 * passage for more than a long one with the word in it as often. The index is made when the
 * application starts and lives in memory, because the Rulebooks don't change until the next start.
 */
class RulebookSearch {

    /** The most passages to answer with for each Rulebook. */
    static final int PASSAGES_PER_RULEBOOK = 3;

    /** The longest passage. Few sections are longer; one that is counts as several passages. */
    static final int LONGEST_PASSAGE = 6_000;

    /** As much as is searched for. Whoever sends more has sent a text, not a question. */
    static final int LONGEST_SEARCH = 300;

    private static final String RULEBOOK = "rulebook";
    private static final String PASSAGE = "passage";
    private static final String HEADING = "heading";
    private static final String ABOVE = "above";
    private static final String TEXT = "text";

    /** A line of a list of contents: nothing but a link to a heading. Its words say nothing about the rules. */
    private static final Pattern LINE_OF_CONTENTS = Pattern.compile("(?m)^\\s*(?:[-*+]|\\d+\\.)\\s+\\[.*]\\(#.*\\)\\s*$");

    /**
     * Cuts a text into words and leaves the ending off each, so that "resigning" is found by
     * "resign". It knows English endings only. In another language the words are still found, in the
     * form they are searched for.
     */
    private static final Analyzer WORDS = new EnglishAnalyzer();

    /** A piece of a section, and the printed page it starts on. */
    record Passage(Section section, String page, String text) {}

    private final List<Rulebook> rulebooks;
    private final List<Passage> passages = new ArrayList<>();
    private final IndexSearcher index;

    RulebookSearch(List<Rulebook> rulebooks) {
        this.rulebooks = rulebooks;
        try {
            var directory = new ByteBuffersDirectory();
            try (var writer = new IndexWriter(directory, new IndexWriterConfig(WORDS))) {
                for (Rulebook rulebook : rulebooks) {
                    for (Section section : rulebook.sections()) {
                        add(writer, rulebook, section);
                    }
                }
            }
            this.index = new IndexSearcher(DirectoryReader.open(directory));
        } catch (IOException e) {
            // The index is in memory, so this is no failing disk but a mistake in this class.
            throw new UncheckedIOException(e);
        }
    }

    private void add(IndexWriter writer, Rulebook rulebook, Section section) throws IOException {
        String page = section.page();
        for (String text : TextParts.of(section.ownText(), LONGEST_PASSAGE)) {
            String rules = LINE_OF_CONTENTS.matcher(text).replaceAll("");
            if (Rulebook.hasWords(rules)) {
                Document document = new Document();
                document.add(new StringField(RULEBOOK, rulebook.key(), Field.Store.NO));
                document.add(new TextField(HEADING, section.heading(), Field.Store.NO));
                document.add(new TextField(ABOVE, String.join("\n", section.above()), Field.Store.NO));
                document.add(new TextField(TEXT, rules, Field.Store.NO));
                document.add(new StoredField(PASSAGE, passages.size()));
                writer.addDocument(document);
                passages.add(new Passage(section, page, text.strip()));
            }
            page = Rulebook.pageAfter(text, page);
        }
    }

    /**
     * The passages that match the words best, the best first, for each Rulebook that has any. Each
     * Rulebook is searched on its own, so that one that says much about something doesn't hide what
     * another says about it.
     */
    Map<Rulebook, List<Passage>> search(String words) {
        Map<Rulebook, List<Passage>> found = new LinkedHashMap<>();
        Query wanted = queryFor(words.substring(0, Math.min(words.length(), LONGEST_SEARCH)));
        if (wanted == null) {
            return found;
        }
        try {
            for (Rulebook rulebook : rulebooks) {
                Query here = new BooleanQuery.Builder()
                        .add(wanted, Occur.MUST)
                        .add(new TermQuery(new Term(RULEBOOK, rulebook.key())), Occur.FILTER)
                        .build();
                List<Passage> best = new ArrayList<>();
                for (ScoreDoc match : index.search(here, PASSAGES_PER_RULEBOOK).scoreDocs) {
                    best.add(passages.get(index.storedFields()
                            .document(match.doc)
                            .getField(PASSAGE)
                            .numericValue()
                            .intValue()));
                }
                if (!best.isEmpty()) {
                    found.put(rulebook, best);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return found;
    }

    /**
     * Any of the words, anywhere in a passage. One in its heading counts for more, and one in a
     * heading above it for less. {@code null} if there is no word to search for: the commonest, such
     * as "the", don't count.
     */
    private static Query queryFor(String words) {
        QueryBuilder query = new QueryBuilder(WORDS);
        Query text = query.createBooleanQuery(TEXT, words);
        if (text == null) {
            return null;
        }
        return new BooleanQuery.Builder()
                .add(text, Occur.SHOULD)
                .add(new BoostQuery(query.createBooleanQuery(HEADING, words), 2), Occur.SHOULD)
                .add(new BoostQuery(query.createBooleanQuery(ABOVE, words), 0.5f), Occur.SHOULD)
                .build();
    }
}
