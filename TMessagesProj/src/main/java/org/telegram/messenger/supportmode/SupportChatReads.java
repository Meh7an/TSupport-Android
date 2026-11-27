package org.telegram.messenger.supportmode;

public final class SupportChatReads {

    public static final SupportChatReads UNRESTRICTED = new SupportChatReads(false, false);

    private final boolean readsOnSendOnly;
    private final boolean opensAtEnd;
    private int jumpedMessageId;

    private SupportChatReads(boolean readsOnSendOnly, boolean opensAtEnd) {
        this.readsOnSendOnly = readsOnSendOnly;
        this.opensAtEnd = opensAtEnd;
    }

    public static SupportChatReads forSupportChat(boolean defaultMode, boolean savedMessages) {
        return new SupportChatReads(true, defaultMode && !savedMessages);
    }

    public boolean allowsViewRead() {
        return !readsOnSendOnly;
    }

    public boolean allowsConsume(int messageId) {
        return !readsOnSendOnly || messageId != 0 && messageId == jumpedMessageId;
    }

    public boolean opensAtEnd() {
        return opensAtEnd;
    }

    public void markJumped(int messageId) {
        if (readsOnSendOnly) {
            jumpedMessageId = messageId;
        }
    }
}
