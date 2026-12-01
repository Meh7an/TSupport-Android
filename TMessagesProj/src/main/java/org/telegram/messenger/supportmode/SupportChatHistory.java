package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.List;

public final class SupportChatHistory {

    public static final int LIMIT = 50;
    public static final long NO_TARGET = 0;

    private final ArrayList<Long> dialogIds = new ArrayList<>();
    private int position = -1;

    public void push(long dialogId) {
        if (position >= 0 && dialogIds.get(position) == dialogId) {
            return;
        }
        while (dialogIds.size() > position + 1) {
            dialogIds.remove(dialogIds.size() - 1);
        }
        dialogIds.remove(Long.valueOf(dialogId));
        dialogIds.add(dialogId);
        position = dialogIds.size() - 1;
        if (dialogIds.size() > LIMIT) {
            dialogIds.remove(0);
            position--;
        }
    }

    public long target(int steps) {
        final int index = position + steps;
        if (dialogIds.isEmpty() || index < 0 || index >= dialogIds.size()) {
            return NO_TARGET;
        }
        return dialogIds.get(index);
    }

    public int steps(int steps, long fromDialogId) {
        if (position >= 0 && dialogIds.get(position) == fromDialogId) {
            return steps;
        }
        return steps < 0 ? 0 : 1;
    }

    public void move(int steps) {
        if (target(steps) != NO_TARGET) {
            position += steps;
        }
    }

    public void select(int index, long dialogId) {
        if (index >= 0 && index < dialogIds.size() && dialogIds.get(index) == dialogId) {
            position = index;
        }
    }

    public int position() {
        return position;
    }

    public List<Long> dialogIds() {
        return new ArrayList<>(dialogIds);
    }
}
