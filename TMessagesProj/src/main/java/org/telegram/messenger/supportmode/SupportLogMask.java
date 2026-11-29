package org.telegram.messenger.supportmode;

import org.telegram.tgnet.TLRPC;

public final class SupportLogMask {

    private static final String EDIT_REQUEST = TLRPC.TL_help_editUserInfo.class.getName();
    private static final String USER_INFO = TLRPC.TL_help_userInfo.class.getName();

    private SupportLogMask() {
    }

    public static boolean masks(String className, String fieldName) {
        if (USER_INFO.equals(className)) {
            return true;
        }
        return EDIT_REQUEST.equals(className)
            && ("message".equals(fieldName) || "entities".equals(fieldName));
    }
}
