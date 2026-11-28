package org.telegram.messenger.supportmode;

import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

public final class SupportEditText {

    private static final SupportHashtagStrip.Ranges<TLRPC.MessageEntity> RANGES =
        new SupportHashtagStrip.Ranges<TLRPC.MessageEntity>() {
            @Override
            public int start(TLRPC.MessageEntity entity) {
                return entity.offset;
            }

            @Override
            public int end(TLRPC.MessageEntity entity) {
                return entity.offset + entity.length;
            }

            @Override
            public TLRPC.MessageEntity shortened(TLRPC.MessageEntity entity, int end) {
                final TLRPC.MessageEntity copy = copied(entity);
                if (copy != null) {
                    copy.length = end - copy.offset;
                }
                return copy;
            }
        };

    private SupportEditText() {
    }

    public static boolean applies(int account, MessageObject message) {
        return message.messageOwner.rich_message == null
            && SupportController.getInstance(account).isActive();
    }

    public static SupportHashtagStrip.Stripped<TLRPC.MessageEntity> strip(
        CharSequence text,
        ArrayList<TLRPC.MessageEntity> entities
    ) {
        return SupportHashtagStrip.strip(text, entities, RANGES);
    }

    private static TLRPC.MessageEntity copied(TLRPC.MessageEntity entity) {
        final SerializedData output = new SerializedData();
        entity.serializeToStream(output);
        final SerializedData input = new SerializedData(output.toByteArray());
        output.cleanup();
        final TLRPC.MessageEntity copy =
            TLRPC.MessageEntity.TLdeserialize(input, input.readInt32(false), false);
        input.cleanup();
        return copy;
    }
}
