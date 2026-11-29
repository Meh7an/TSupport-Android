package org.telegram.messenger.supportmode;

import android.text.SpannableStringBuilder;

import org.telegram.messenger.MediaDataController;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

public final class SupportNoteContent {

    public final String text;
    private final ArrayList<TLRPC.MessageEntity> entities;
    private final String entitiesKey;

    private SupportNoteContent(String text, ArrayList<TLRPC.MessageEntity> entities) {
        this.text = text;
        this.entities = entities;
        this.entitiesKey = SupportNoteEntities.key(entities);
    }

    public static SupportNoteContent fromField(int account, CharSequence field) {
        final CharSequence[] message = new CharSequence[] {new SpannableStringBuilder(field)};
        final ArrayList<TLRPC.MessageEntity> parsed =
            MediaDataController.getInstance(account).getEntities(message, true);
        final ArrayList<TLRPC.MessageEntity> kept = new ArrayList<>();
        if (parsed != null) {
            for (TLRPC.MessageEntity entity : parsed) {
                if (!SupportNoteEntities.isDetected(entity)) {
                    kept.add(entity);
                }
            }
        }
        final SupportNoteRules.Trimmed<TLRPC.MessageEntity> trimmed = SupportNoteRules.trim(
            message[0].toString(), kept, SupportNoteEntities.RANGES
        );
        final ArrayList<TLRPC.MessageEntity> entities = new ArrayList<>(trimmed.entities);
        SupportNoteRules.sort(entities, SupportNoteEntities.RANGES);
        return new SupportNoteContent(trimmed.text, entities);
    }

    ArrayList<TLRPC.MessageEntity> entities() {
        return SupportNoteEntities.copy(entities);
    }

    public SupportNoteRules.Decision decide(SupportNoteContent original) {
        return SupportNoteRules.decide(equals(original), text);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SupportNoteContent)) {
            return false;
        }
        final SupportNoteContent content = (SupportNoteContent) other;
        return text.equals(content.text) && entitiesKey.equals(content.entitiesKey);
    }

    @Override
    public int hashCode() {
        return text.hashCode() * 31 + entitiesKey.hashCode();
    }
}
