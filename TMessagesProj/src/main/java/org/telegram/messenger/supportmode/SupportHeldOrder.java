package org.telegram.messenger.supportmode;

import java.util.HashMap;

public final class SupportHeldOrder {

    public static final long NO_HOLE = SupportChatPeriod.NO_HOLE;

    private static final class Hold {
        final long date;
        final boolean pinned;
        final int folderId;
        int pass;

        Hold(long date, boolean pinned, int folderId) {
            this.date = date;
            this.pinned = pinned;
            this.folderId = folderId;
        }
    }

    private final HashMap<Long, Hold> holds = new HashMap<>();
    private boolean holding;
    private boolean keepsAbsentRows;
    private int pass;

    public boolean isHolding() {
        return holding;
    }

    public void setHolding(boolean value) {
        holding = value;
        if (!value) {
            holds.clear();
        }
    }

    public void setKeepsAbsentRows(boolean value) {
        keepsAbsentRows = value;
    }

    public void beginPass() {
        pass++;
    }

    public void track(long dialogId, boolean pinned, int folderId, long realDate, long holeDate) {
        if (!holding) {
            return;
        }
        final Hold hold = holds.get(dialogId);
        if (hold != null && keeps(hold, pinned, folderId, holeDate)) {
            hold.pass = pass;
            return;
        }
        if (isAboveHole(realDate, holeDate)) {
            final Hold fresh = new Hold(realDate, pinned, folderId);
            fresh.pass = pass;
            holds.put(dialogId, fresh);
        } else if (hold != null) {
            holds.remove(dialogId);
        }
    }

    public void endPass() {
        if (keepsAbsentRows) {
            return;
        }
        holds.values().removeIf(hold -> hold.pass != pass);
    }

    public long sortDate(long dialogId, long realDate) {
        if (!holding) {
            return realDate;
        }
        final Hold hold = holds.get(dialogId);
        return hold == null ? realDate : hold.date;
    }

    private static boolean keeps(Hold hold, boolean pinned, int folderId, long holeDate) {
        return hold.pinned == pinned && hold.folderId == folderId && isAboveHole(hold.date, holeDate);
    }

    private static boolean isAboveHole(long date, long holeDate) {
        return holeDate == NO_HOLE || date > holeDate;
    }
}
