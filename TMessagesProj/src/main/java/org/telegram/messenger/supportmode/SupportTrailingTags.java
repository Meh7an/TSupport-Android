package org.telegram.messenger.supportmode;

import android.text.TextUtils;

import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.List;

public final class SupportTrailingTags {

    private SupportTrailingTags() {
    }

    public static SupportTrailingTagsRules.Footer footer(MessageObject message, CharSequence shown, boolean isCaption) {
        if (message == null || message.messageOwner == null || shown == null || message.isOutOwner()) {
            return null;
        }
        if (!SupportController.getInstance(message.currentAccount).showsTrailingTags()) {
            return null;
        }
        final String text = message.messageOwner.message;
        if (text == null || !TextUtils.equals(shown, text)) {
            return null;
        }
        return SupportTrailingTagsRules.footer(text, entities(message.messageOwner.entities), isCaption);
    }

    private static List<SupportTrailingTagsRules.Entity> entities(ArrayList<TLRPC.MessageEntity> source) {
        final List<SupportTrailingTagsRules.Entity> result = new ArrayList<>();
        if (source == null) {
            return result;
        }
        for (TLRPC.MessageEntity entity : source) {
            final SupportTrailingTagsRules.Kind kind = kind(entity);
            if (kind == null || entity.offset < 0 || entity.length <= 0) {
                continue;
            }
            result.add(new SupportTrailingTagsRules.Entity(entity.offset, entity.offset + entity.length, kind));
        }
        return result;
    }

    private static SupportTrailingTagsRules.Kind kind(TLRPC.MessageEntity entity) {
        if (entity instanceof TLRPC.TL_messageEntityHashtag) {
            return SupportTrailingTagsRules.Kind.HASHTAG;
        }
        if (entity instanceof TLRPC.TL_messageEntityBlockquote) {
            return SupportTrailingTagsRules.Kind.BLOCK_QUOTE;
        }
        if (entity instanceof TLRPC.TL_messageEntityPre) {
            return SupportTrailingTagsRules.Kind.PRE;
        }
        if (entity instanceof TLRPC.TL_messageEntityCode) {
            return SupportTrailingTagsRules.Kind.CODE;
        }
        return null;
    }
}
