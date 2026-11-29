package org.telegram.messenger.supportmode;

import android.text.TextUtils;

import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

public final class SupportNote {

    public final String author;
    public final int date;
    public final String text;
    private final ArrayList<TLRPC.MessageEntity> entities;
    private final String entitiesKey;

    private SupportNote(
        String author,
        int date,
        String text,
        ArrayList<TLRPC.MessageEntity> entities
    ) {
        this.author = author;
        this.date = date;
        this.text = text;
        this.entities = SupportNoteEntities.copy(entities);
        this.entitiesKey = SupportNoteEntities.key(this.entities);
    }

    static SupportNote of(TLRPC.help_UserInfo result) {
        if (!(result instanceof TLRPC.TL_help_userInfo)) {
            return null;
        }
        final TLRPC.TL_help_userInfo info = (TLRPC.TL_help_userInfo) result;
        if (TextUtils.isEmpty(info.message)) {
            return null;
        }
        return new SupportNote(
            info.author == null ? "" : info.author, info.date, info.message, info.entities
        );
    }

    public ArrayList<TLRPC.MessageEntity> entities() {
        return SupportNoteEntities.copy(entities);
    }

    public TLRPC.TL_textWithEntities textWithEntities() {
        final TLRPC.TL_textWithEntities value = new TLRPC.TL_textWithEntities();
        value.text = text;
        value.entities = entities();
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SupportNote)) {
            return false;
        }
        final SupportNote note = (SupportNote) other;
        return date == note.date
            && author.equals(note.author)
            && text.equals(note.text)
            && entitiesKey.equals(note.entitiesKey);
    }

    @Override
    public int hashCode() {
        return (text.hashCode() * 31 + author.hashCode()) * 31 + date;
    }
}
