package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.messenger.supportmode.SupportDraftRules.Received;
import org.telegram.messenger.supportmode.SupportDraftRules.Source;

public class SupportDraftRulesTest {

    private static final long TOPIC = 42;
    private static final long SAVED_PEER = 777000;

    @Test
    public void supportKeepsMainThreadLocal() {
        assertTrue(SupportDraftRules.keepsLocal(true, SupportDraftRules.MAIN_THREAD));
    }

    @Test
    public void supportSyncsOtherThreads() {
        assertFalse(SupportDraftRules.keepsLocal(true, TOPIC));
        assertFalse(SupportDraftRules.keepsLocal(true, SAVED_PEER));
        assertFalse(SupportDraftRules.keepsLocal(true, -SAVED_PEER));
    }

    @Test
    public void ordinaryAccountSyncsEveryThread() {
        assertFalse(SupportDraftRules.keepsLocal(false, SupportDraftRules.MAIN_THREAD));
        assertFalse(SupportDraftRules.keepsLocal(false, TOPIC));
    }

    @Test
    public void ordinaryAccountStoresEveryReceivedDraft() {
        for (Source source : Source.values()) {
            assertEquals(Received.STORE,
                SupportDraftRules.received(false, SupportDraftRules.MAIN_THREAD, source));
            assertEquals(Received.STORE, SupportDraftRules.received(false, TOPIC, source));
        }
    }

    @Test
    public void supportStoresReceivedTopicDrafts() {
        for (Source source : Source.values()) {
            assertEquals(Received.STORE, SupportDraftRules.received(true, TOPIC, source));
        }
    }

    @Test
    public void supportRoutesMainThreadUpdatesAndChatListDrafts() {
        assertEquals(Received.ROUTE,
            SupportDraftRules.received(true, SupportDraftRules.MAIN_THREAD, Source.UPDATE));
        assertEquals(Received.ROUTE,
            SupportDraftRules.received(true, SupportDraftRules.MAIN_THREAD, Source.CHAT_LIST));
    }

    @Test
    public void supportDropsMainThreadResetDrafts() {
        assertEquals(Received.DROP,
            SupportDraftRules.received(true, SupportDraftRules.MAIN_THREAD, Source.RESET));
    }
}
