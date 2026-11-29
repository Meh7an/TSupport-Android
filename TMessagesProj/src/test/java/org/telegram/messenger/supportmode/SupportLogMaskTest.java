package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportLogMaskTest {

    private static final String EDIT_REQUEST = "org.telegram.tgnet.TLRPC$TL_help_editUserInfo";
    private static final String USER_INFO = "org.telegram.tgnet.TLRPC$TL_help_userInfo";
    private static final String GET_REQUEST = "org.telegram.tgnet.TLRPC$TL_help_getUserInfo";

    @Test
    public void savedNoteIsMaskedInTheRequest() {
        assertTrue(SupportLogMask.masks(EDIT_REQUEST, "message"));
        assertTrue(SupportLogMask.masks(EDIT_REQUEST, "entities"));
        assertFalse(SupportLogMask.masks(EDIT_REQUEST, "user_id"));
    }

    @Test
    public void fetchedNoteIsMaskedWhole() {
        assertTrue(SupportLogMask.masks(USER_INFO, "message"));
        assertTrue(SupportLogMask.masks(USER_INFO, "entities"));
        assertTrue(SupportLogMask.masks(USER_INFO, "author"));
        assertTrue(SupportLogMask.masks(USER_INFO, "date"));
    }

    @Test
    public void otherObjectsAreUntouched() {
        assertFalse(SupportLogMask.masks(GET_REQUEST, "user_id"));
        assertFalse(SupportLogMask.masks("org.telegram.tgnet.TLRPC$TL_message", "entities"));
    }
}
