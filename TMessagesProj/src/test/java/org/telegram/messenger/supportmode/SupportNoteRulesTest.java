package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SupportNoteRulesTest {

    private static final class Span {
        final int start;
        final int end;
        final String type;

        Span(int start, int end, String type) {
            this.start = start;
            this.end = end;
            this.type = type;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Span)) {
                return false;
            }
            final Span span = (Span) other;
            return start == span.start && end == span.end && type.equals(span.type);
        }

        @Override
        public int hashCode() {
            return (start * 31 + end) * 31 + type.hashCode();
        }

        @Override
        public String toString() {
            return type + "[" + start + ", " + end + ")";
        }
    }

    private static final SupportNoteRules.Ranges<Span> RANGES =
        new SupportNoteRules.Ranges<Span>() {
            @Override
            public int start(Span entity) {
                return entity.start;
            }

            @Override
            public int end(Span entity) {
                return entity.end;
            }

            @Override
            public String type(Span entity) {
                return entity.type;
            }

            @Override
            public Span withRange(Span entity, int start, int end) {
                return new Span(start, end, entity.type);
            }
        };

    private static String repeat(String unit, int count) {
        return String.join("", Collections.nCopies(count, unit));
    }

    @Test
    public void trimShiftsEntities() {
        final List<Span> entities = Arrays.asList(
            new Span(0, 4, "bold"),
            new Span(3, 5, "italic"),
            new Span(6, 10, "code"),
            new Span(0, 2, "url")
        );
        final SupportNoteRules.Trimmed<Span> trimmed =
            SupportNoteRules.trim(" \n ab cd\n ", entities, RANGES);
        assertEquals("ab cd", trimmed.text);
        assertEquals(Arrays.asList(
            new Span(0, 1, "bold"),
            new Span(0, 2, "italic"),
            new Span(3, 5, "code")
        ), trimmed.entities);
    }

    @Test
    public void trimCountsUtf16() {
        final SupportNoteRules.Trimmed<Span> trimmed = SupportNoteRules.trim(
            " 😀a ", Collections.singletonList(new Span(3, 4, "bold")), RANGES
        );
        assertEquals("😀a", trimmed.text);
        assertEquals(Collections.singletonList(new Span(2, 3, "bold")), trimmed.entities);
    }

    @Test
    public void trimLeavesOnlyWhitespaceEmpty() {
        final SupportNoteRules.Trimmed<Span> trimmed = SupportNoteRules.trim(
            " \n ", Collections.singletonList(new Span(0, 3, "bold")), RANGES
        );
        assertEquals("", trimmed.text);
        assertTrue(trimmed.entities.isEmpty());
    }

    @Test
    public void trimUsesTheFoundationWhitespaceSet() {
        final String text = "  \u0085　a​ \t";
        final SupportNoteRules.Trimmed<Span> trimmed =
            SupportNoteRules.trim(text, new ArrayList<>(), RANGES);
        assertEquals("a​", trimmed.text);
        assertFalse(SupportNoteRules.isWhitespace('\u001C'));
        assertFalse(SupportNoteRules.isWhitespace('﻿'));
        assertFalse(SupportNoteRules.isWhitespace('\uD83D'));
    }

    @Test
    public void sortOrdersByStartEndThenType() {
        final List<Span> entities = new ArrayList<>(Arrays.asList(
            new Span(3, 6, "italic"),
            new Span(0, 6, "bold"),
            new Span(3, 6, "bold"),
            new Span(0, 3, "bold")
        ));
        SupportNoteRules.sort(entities, RANGES);
        assertEquals(Arrays.asList(
            new Span(0, 3, "bold"),
            new Span(0, 6, "bold"),
            new Span(3, 6, "bold"),
            new Span(3, 6, "italic")
        ), entities);
    }

    @Test
    public void unchangedTextCloses() {
        assertEquals(SupportNoteRules.Decision.CLOSE, SupportNoteRules.decide(true, "made-up"));
        assertEquals(SupportNoteRules.Decision.CLOSE, SupportNoteRules.decide(true, ""));
    }

    @Test
    public void changedTextSaves() {
        assertEquals(SupportNoteRules.Decision.SAVE, SupportNoteRules.decide(false, "made-up"));
    }

    @Test
    public void emptyingAsksFirst() {
        assertEquals(SupportNoteRules.Decision.CONFIRM_DELETE, SupportNoteRules.decide(false, ""));
    }

    @Test
    public void limitCountsUtf16() {
        final String fits = repeat("a", SupportNoteRules.MAX_LENGTH);
        assertEquals(SupportNoteRules.Decision.SAVE, SupportNoteRules.decide(false, fits));
        final int count = SupportNoteRules.MAX_LENGTH / 2 + 1;
        final String emoji = repeat("😀", count);
        assertTrue(emoji.codePointCount(0, emoji.length()) < SupportNoteRules.MAX_LENGTH);
        assertEquals(SupportNoteRules.Decision.TOO_LONG, SupportNoteRules.decide(false, emoji));
    }

    @Test
    public void titleWarnsOnlyForAnotherUserWithANote() {
        assertTrue(SupportNoteRules.showsTitleWarning(true, true, false, false));
        assertFalse(SupportNoteRules.showsTitleWarning(false, true, false, false));
        assertFalse(SupportNoteRules.showsTitleWarning(true, true, true, false));
        assertFalse(SupportNoteRules.showsTitleWarning(true, false, false, false));
        assertFalse(SupportNoteRules.showsTitleWarning(true, true, false, true));
    }
}
