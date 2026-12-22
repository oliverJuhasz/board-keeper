package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class TextPartsTests {

    @Test
    void aTextThatFitsIsOnePart() {
        assertThat(TextParts.of("Short.", 6)).containsExactly("Short.");
        assertThat(TextParts.of("", 6)).containsExactly("");
    }

    @Test
    void aPartEndsBeforeAHeadingIfItCan() {
        assertThat(TextParts.of("One one.\n\n## Two\n\nTwo.\n\nThree.", 24))
                .containsExactly("One one.\n\n## Two\n\nTwo.\n\n", "Three.");
        assertThat(TextParts.of("One one one.\n\n## Two\n\nTwo two.", 24))
                .containsExactly("One one one.\n\n", "## Two\n\nTwo two.");
    }

    @Test
    void otherwiseItEndsBetweenParagraphsThenLines() {
        assertThat(TextParts.of("One.\n\nTwo.\nTwo.\n\nThree.", 20)).containsExactly("One.\n\nTwo.\nTwo.\n\n", "Three.");
        assertThat(TextParts.of("One.\nTwo.\nThree.", 12)).containsExactly("One.\nTwo.\n", "Three.");
    }

    @Test
    void anEndlessLineIsCutWithoutBreakingACharacter() {
        List<String> parts = TextParts.of("abc🎲def", 4);

        assertThat(parts).containsExactly("abc", "🎲de", "f");
    }

    @Test
    void noPartIsTooLongAndNothingIsLost() {
        String text = "## Heading\n\nA line of text.\nAnother one.\n\n".repeat(50);

        for (int limit = 5; limit < 200; limit++) {
            List<String> parts = TextParts.of(text, limit);
            int longest = limit;
            assertThat(String.join("", parts)).isEqualTo(text);
            assertThat(parts).allSatisfy(part -> assertThat(part.length()).isBetween(0, longest));
        }
    }
}
