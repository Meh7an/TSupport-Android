package org.telegram.messenger.supportmode;

import org.telegram.messenger.Utilities;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.List;

final class SupportNoteEntities {

    static final SupportNoteRules.Ranges<TLRPC.MessageEntity> RANGES =
        new SupportNoteRules.Ranges<TLRPC.MessageEntity>() {
            @Override
            public int start(TLRPC.MessageEntity entity) {
                return entity.offset;
            }

            @Override
            public int end(TLRPC.MessageEntity entity) {
                return entity.offset + entity.length;
            }

            @Override
            public String type(TLRPC.MessageEntity entity) {
                return key(entity);
            }

            @Override
            public TLRPC.MessageEntity withRange(TLRPC.MessageEntity entity, int start, int end) {
                entity.offset = start;
                entity.length = end - start;
                return entity;
            }
        };

    private SupportNoteEntities() {
    }

    static boolean isDetected(TLRPC.MessageEntity entity) {
        return entity instanceof TLRPC.TL_messageEntityUrl
            || entity instanceof TLRPC.TL_messageEntityTonAddress;
    }

    static ArrayList<TLRPC.MessageEntity> copy(List<TLRPC.MessageEntity> entities) {
        final ArrayList<TLRPC.MessageEntity> copies = new ArrayList<>();
        if (entities == null) {
            return copies;
        }
        for (TLRPC.MessageEntity entity : entities) {
            final SerializedData data = new SerializedData(bytes(entity));
            final TLRPC.MessageEntity copy =
                TLRPC.MessageEntity.TLdeserialize(data, data.readInt32(false), false);
            data.cleanup();
            if (copy != null) {
                copies.add(copy);
            }
        }
        return copies;
    }

    static String key(List<TLRPC.MessageEntity> entities) {
        final StringBuilder key = new StringBuilder();
        if (entities == null) {
            return "";
        }
        for (TLRPC.MessageEntity entity : entities) {
            key.append(key(entity)).append(';');
        }
        return key.toString();
    }

    private static String key(TLRPC.MessageEntity entity) {
        return Utilities.bytesToHex(bytes(entity));
    }

    private static byte[] bytes(TLRPC.MessageEntity entity) {
        final SerializedData data = new SerializedData();
        entity.serializeToStream(data);
        final byte[] bytes = data.toByteArray();
        data.cleanup();
        return bytes;
    }
}
