package org.telegram.messenger.supportmode;

import android.text.NoCopySpan;

import org.telegram.messenger.MessageObject;

public final class SupportTagsMark implements NoCopySpan {

    public final MessageObject owner;

    SupportTagsMark(MessageObject owner) {
        this.owner = owner;
    }
}
