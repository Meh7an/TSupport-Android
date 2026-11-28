package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.lines;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.parse;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.questions;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.templates;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SupportTemplatesSearchTest {

    private static SupportTemplates makeTemplates() {
        final SupportTemplatesFile main = parse(lines(
            "{QUESTION}",
            "Payment failed",
            "{KEYS}",
            "payment",
            "{VALUE}",
            "Please try another card.",
            "",
            "{QUESTION}",
            "How to pay",
            "{VALUE}",
            "Use a payment card.",
            "",
            "{QUESTION}",
            "Delete account",
            "{KEYS}",
            "del",
            "{VALUE}",
            "Go to the deletion page."
        ));
        final SupportTemplatesFile extra = parse(lines(
            "{QUESTION}",
            "How to pay",
            "{VALUE}",
            "Use a card."
        ));
        final Map<String, SupportTemplatesFile> files = new HashMap<>();
        files.put("tl_a.txt", main);
        files.put("tl_b.txt", extra);
        return new SupportTemplates(files);
    }

    @Test
    public void keyOutranksQuestionAndPrefixMatchIsNotDoubled() {
        final List<SupportTemplatesQuestion> results = makeTemplates().query("pay");
        assertEquals(
            Arrays.asList("Payment failed", "How to pay", "How to pay"),
            questions(results)
        );
    }

    @Test
    public void wordAfterInvertedQuestionMarkIsFound() {
        final SupportTemplates templates = templates("tl_a.txt", parse(lines(
            "{QUESTION}",
            "¿Cómo pagar?",
            "{VALUE}",
            "¡Usa una tarjeta!"
        )));
        final List<String> expected = Collections.singletonList("¿Cómo pagar?");
        assertEquals(expected, questions(templates.query("como")));
        assertEquals(expected, questions(templates.query("usa")));
        assertEquals(expected, questions(templates.query("¿como")));
    }

    @Test
    public void exactKeyWordScoresDouble() {
        final SupportTemplates templates = makeTemplates();
        assertEquals("Payment failed", templates.query("payment").get(0).question);
    }

    @Test
    public void tiesSortByFileNameDescending() {
        final List<SupportTemplatesQuestion> results = makeTemplates().query("how");
        assertEquals(2, results.size());
        assertEquals("Use a card.", results.get(0).value);
        assertEquals("Use a payment card.", results.get(1).value);
    }

    @Test
    public void everyWordMustMatch() {
        final SupportTemplates templates = makeTemplates();
        assertEquals(
            Arrays.asList("Payment failed", "How to pay", "How to pay"),
            questions(templates.query("pay card"))
        );
        assertTrue(templates.query("pay zebra").isEmpty());
        assertTrue(templates.query("").isEmpty());
        assertTrue(templates.query("!!!").isEmpty());
    }

    @Test
    public void resultsAreLimitedToTen() {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < 15; i++) {
            text.append("{QUESTION}\nTopic ").append(i).append("\n{VALUE}\nanswer\n");
        }
        final SupportTemplates templates = templates("tl_many.txt", parse(text.toString()));
        assertEquals(SupportTemplates.QUERY_LIMIT, templates.query("topic").size());
    }

    @Test
    public void matchExact() {
        final SupportTemplates templates = makeTemplates();
        assertEquals(7, templates.maxKeyLength);
        assertEquals("Delete account", templates.matchExact(" DEL ").question.question);
        assertNull(templates.matchExact("de"));
        assertNull(templates.matchExact(""));
        assertNull(templates.matchExact("payment!"));
    }

    @Test
    public void matchFromEndTakesTheLongestKey() {
        final SupportTemplates templates = templates("tl_k.txt", parse(lines(
            "{QUESTION}",
            "Short",
            "{KEYS}",
            "ay",
            "{VALUE}",
            "s",
            "{QUESTION}",
            "Long",
            "{KEYS}",
            "pay",
            "{VALUE}",
            "l"
        )));
        assertEquals("pay", templates.matchFromEnd("please PAY").key);
        assertEquals("ay", templates.matchFromEnd("okay").key);
        assertNull(templates.matchFromEnd("pay "));
        assertNull(templates.matchFromEnd(""));
    }
}
