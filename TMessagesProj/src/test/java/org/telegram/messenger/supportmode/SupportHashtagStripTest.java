package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.parse;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.questions;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.templates;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SupportHashtagStripTest {

    private static final char NO_BREAK_SPACE = 0x00A0;

    private static final class Span {
        final int start;
        final int end;

        Span(int start, int end) {
            this.start = start;
            this.end = end;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Span)) {
                return false;
            }
            final Span span = (Span) other;
            return start == span.start && end == span.end;
        }

        @Override
        public int hashCode() {
            return 31 * start + end;
        }

        @Override
        public String toString() {
            return start + "..<" + end;
        }
    }

    private static final SupportHashtagStrip.Ranges<Span> RANGES =
        new SupportHashtagStrip.Ranges<Span>() {
            @Override
            public int start(Span entity) {
                return entity.start;
            }

            @Override
            public int end(Span entity) {
                return entity.end;
            }

            @Override
            public Span shortened(Span entity, int end) {
                return new Span(entity.start, end);
            }
        };

    private static SupportHashtagStrip.Stripped<Span> strip(String text, Span... spans) {
        return SupportHashtagStrip.strip(text, new ArrayList<>(Arrays.asList(spans)), RANGES);
    }

    private static String stripped(String text) {
        return strip(text).text.toString();
    }

    private static Span span(int start, int end) {
        return new Span(start, end);
    }

    private static SupportTemplatesSlashQuery slash(int start, int length, String query) {
        return new SupportTemplatesSlashQuery(new SupportTextRange(start, length), query);
    }

    @Test
    public void stripsTrailingTagGroup() {
        assertEquals("Hello", stripped("Hello\n#tsf_a #TSFb more_words"));
        assertEquals("Hello ", stripped("Hello #tsf"));
        assertEquals("Hello\n", stripped("Hello\n\n#tsf"));
        assertEquals("Hello\r", stripped("Hello\r\n#tsf"));
        assertEquals("abc", stripped("abc#tsf"));
        assertEquals("", stripped("#tsf_x"));
    }

    @Test
    public void leavesTextWithoutAStrippableTag() {
        assertEquals("Hello #tsf.", stripped("Hello #tsf."));
        assertEquals("Hello #tsf привет", stripped("Hello #tsf привет"));
        assertEquals("Hello #ts", stripped("Hello #ts"));
        final String noBreak = "Hello #tsf" + NO_BREAK_SPACE + "x";
        assertEquals(noBreak, stripped(noBreak));
    }

    @Test
    public void laterTagStripsWhenAnEarlierOneIsBlocked() {
        assertEquals("a #tsf. b ", stripped("a #tsf. b #tsf_c"));
    }

    @Test
    public void entitiesShrinkToTheCut() {
        final SupportHashtagStrip.Stripped<Span> result = strip(
            "hello wo\n#tsf",
            span(0, 13), span(3, 10), span(6, 8), span(8, 9), span(10, 13)
        );
        assertEquals("hello wo", result.text.toString());
        assertEquals(Arrays.asList(span(0, 8), span(3, 8), span(6, 8)), result.entities);
    }

    @Test
    public void wholeTextRemovedDropsEntities() {
        final SupportHashtagStrip.Stripped<Span> result = strip("#tsf", span(0, 4));
        assertEquals("", result.text.toString());
        assertEquals(Collections.emptyList(), result.entities);
    }

    @Test
    public void countsUtf16Units() {
        final SupportHashtagStrip.Stripped<Span> result = strip("😀 hi\n#tsf", span(0, 8));
        assertEquals("😀 hi", result.text.toString());
        assertEquals(Collections.singletonList(span(0, 5)), result.entities);
    }

    @Test
    public void slashQueryAtTheStartOfAWord() {
        assertEquals(slash(0, 3, "hi"), SupportTemplatesSlashQuery.find("/hi", 3));
        assertEquals(slash(6, 1, ""), SupportTemplatesSlashQuery.find("Hello /", 7));
        assertEquals(slash(2, 2, "x"), SupportTemplatesSlashQuery.find("a\n/x y", 4));
        assertEquals("x", SupportTemplatesSlashQuery.find("ok,/x", 5).query);
    }

    @Test
    public void noSlashQueryAfterASpaceOrInsideAWord() {
        assertNull(SupportTemplatesSlashQuery.find("/hi there", 9));
        assertNull(SupportTemplatesSlashQuery.find("/hi ", 4));
        assertNull(SupportTemplatesSlashQuery.find("https://x", 9));
        assertNull(SupportTemplatesSlashQuery.find("a/b", 3));
        assertNull(SupportTemplatesSlashQuery.find("hello", 5));
    }

    @Test
    public void slashMatchesKeysByPrefixShortestFirst() {
        final SupportTemplates templates = templates("tl_a.txt", parse(
            "{QUESTION}\nLong\n{KEYS}\nhello\n{VALUE}\n1\n{QUESTION}\nShort\n{KEYS}\nhel\n"
                + "{VALUE}\n2\n{QUESTION}\nOther\n{KEYS}\nbye\n{VALUE}\n3\n"
                + "{QUESTION}\nNone\n{VALUE}\n4"
        ));
        final List<String> expected = Arrays.asList("Short", "Long");
        assertEquals(expected, questions(templates.slashMatches("HE")));
        assertEquals(Collections.emptyList(), questions(templates.slashMatches("x")));
        assertEquals(4, templates.slashMatches("").size());
    }
}
