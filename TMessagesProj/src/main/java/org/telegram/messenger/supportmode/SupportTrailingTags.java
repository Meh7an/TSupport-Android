package org.telegram.messenger.supportmode;

import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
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
        final SupportController controller = SupportController.getInstance(message.currentAccount);
        if (!controller.showsTrailingTags() || controller.holdsTags(message.getDialogId()) || message.shouldHideLinks()) {
            return null;
        }
        final String text = message.messageOwner.message;
        if (text == null || !TextUtils.equals(shown, text) || hasFormattedDate(message.messageOwner.entities)) {
            return null;
        }
        return SupportTrailingTagsRules.footer(text, entities(message.messageOwner.entities), isCaption);
    }

    public static SupportTrailingTagsRules.Footer captionFooter(MessageObject message, CharSequence caption) {
        if (!(caption instanceof Spannable)) {
            return null;
        }
        final SupportTrailingTagsRules.Footer footer = footer(message, caption, true);
        if (footer != null) {
            ((Spannable) caption).setSpan(new SupportTagsMark(message), 0, 0, Spanned.SPAN_INCLUSIVE_INCLUSIVE);
        }
        return footer;
    }

    public static MessageObject captionOwner(CharSequence text) {
        if (!(text instanceof Spanned)) {
            return null;
        }
        final SupportTagsMark[] marks = ((Spanned) text).getSpans(0, 0, SupportTagsMark.class);
        for (SupportTagsMark mark : marks) {
            if (mark.owner.caption == text && mark.owner.supportTags != null) {
                return mark.owner;
            }
        }
        return null;
    }

    public static CharSequence cut(SupportTrailingTagsRules.Footer footer, CharSequence text) {
        if (footer == null || text == null || footer.textEnd > text.length()) {
            return text;
        }
        return new SpannableStringBuilder(text, 0, footer.textEnd);
    }

    public static MessageObject taggedMessage(MessageObject selected, MessageObject.GroupedMessages group) {
        if (selected != null && selected.supportTags != null) {
            return selected;
        }
        if (group == null) {
            return null;
        }
        for (int i = 0, size = group.messages.size(); i < size; i++) {
            final MessageObject message = group.messages.get(i);
            if (message.supportTags != null) {
                return message;
            }
        }
        return null;
    }

    public static boolean relayout(MessageObject message) {
        if (message == null || message.messageOwner == null || message.isOutOwner() || hashtagCount(message.messageOwner.entities) < SupportTrailingTagsRules.MIN_HASHTAGS) {
            return false;
        }
        if (message.type == MessageObject.TYPE_TEXT) {
            message.generateLayout(null);
        }
        if (message.caption != null) {
            message.caption = null;
            message.generateCaption();
        }
        return true;
    }

    private static int hashtagCount(ArrayList<TLRPC.MessageEntity> source) {
        int count = 0;
        if (source != null) {
            for (TLRPC.MessageEntity entity : source) {
                if (entity instanceof TLRPC.TL_messageEntityHashtag) {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean hasFormattedDate(ArrayList<TLRPC.MessageEntity> source) {
        if (source != null) {
            for (TLRPC.MessageEntity entity : source) {
                if (entity instanceof TLRPC.TL_messageEntityFormattedDate) {
                    return true;
                }
            }
        }
        return false;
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
