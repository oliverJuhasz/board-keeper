package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import java.util.ArrayList;
import java.util.List;

/** Cuts a long Markdown text into parts, at the places where a reader would pause. */
final class TextParts {

    private TextParts() {}

    /**
     * The text in parts of at most {@code limit} characters, which joined together are the text
     * again. A part ends before a heading if it can, unless that would leave it less than half
     * full; otherwise between two paragraphs, or else between two lines. A text that fits is one
     * part.
     */
    static List<String> of(String text, int limit) {
        List<String> parts = new ArrayList<>();
        int start = 0;
        while (text.length() - start > limit) {
            int end = endOfPart(text, start, limit);
            parts.add(text.substring(start, end));
            start = end;
        }
        parts.add(text.substring(start));
        return List.copyOf(parts);
    }

    private static int endOfPart(String text, int start, int limit) {
        int furthest = start + limit;
        int heading = text.lastIndexOf("\n#", furthest - 1);
        if (heading >= start + limit / 2) {
            return heading + 1;
        }
        int paragraph = text.lastIndexOf("\n\n", furthest - 2);
        if (paragraph > start) {
            return paragraph + 2;
        }
        int line = text.lastIndexOf('\n', furthest - 1);
        if (line > start) {
            return line + 1;
        }
        // One endless line. A character outside the basic ones is two "char"s in Java: keep them together.
        return Character.isHighSurrogate(text.charAt(furthest - 1)) ? furthest - 1 : furthest;
    }
}
