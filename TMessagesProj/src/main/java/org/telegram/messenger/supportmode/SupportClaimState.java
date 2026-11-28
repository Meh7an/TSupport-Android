package org.telegram.messenger.supportmode;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class SupportClaimState {

    public static final long NO_EXPIRY = -1;

    public interface Port {
        void readDraft(long dialogId);

        void cancelRead();

        void saveClaim(long dialogId, String text);

        void cancelClaim();

        void release(long dialogId, Runnable done);

        void startReclaimTimer();

        void scheduleExpiry(long delaySeconds);

        void claimsChanged();
    }

    private final long ownTag;
    private final Port port;
    private final HashMap<Long, SupportClaimText.Claim> claims = new HashMap<>();
    private String normalizedName;
    private long openDialogId;
    private boolean openReady;
    private long claimedDialogId;
    private boolean reclaiming;

    public SupportClaimState(long ownTag, Port port) {
        this.ownTag = ownTag;
        this.port = port;
    }

    public SupportClaimText.Claim claim(long dialogId) {
        return claims.get(dialogId);
    }

    public long openDialogId() {
        return openDialogId;
    }

    public long claimedDialogId() {
        return claimedDialogId;
    }

    public void setName(String name, int now) {
        normalizedName = SupportClaimText.normalizedName(name);
        claimIfNotYet(now);
    }

    public void setOpenChat(long dialogId, boolean tracked, int now) {
        if (openDialogId == dialogId) {
            return;
        }
        stopClaiming(now, null);
        openDialogId = dialogId;
        openReady = false;
        if (dialogId != 0 && tracked) {
            port.readDraft(dialogId);
        }
    }

    public void onDraftRead(long dialogId, boolean read, String text, int now) {
        if (dialogId == 0 || dialogId != openDialogId) {
            return;
        }
        if (read) {
            apply(dialogId, text, now);
        }
        openReady = true;
        claimIfNotYet(now);
    }

    public void onDelivered(long dialogId, int now) {
        if (dialogId == 0 || dialogId != openDialogId) {
            return;
        }
        if (claimedDialogId == dialogId) {
            claimedDialogId = 0;
        }
        claimIfNotYet(now);
    }

    public void apply(long dialogId, String text, int now) {
        final SupportClaimText.Claim claim = SupportClaimText.bySomeone(text, now, ownTag);
        final SupportClaimText.Claim previous;
        if (claim != null) {
            previous = claims.put(dialogId, claim);
            if (claimedDialogId == dialogId) {
                claimedDialogId = 0;
            }
        } else {
            previous = claims.remove(dialogId);
            if (claimedDialogId == dialogId && !SupportClaimText.isMine(text, now, ownTag)) {
                claimedDialogId = 0;
            }
        }
        updateExpiry(now, displayChanged(previous, claim));
        if (dialogId == openDialogId) {
            claimIfNotYet(now);
        }
    }

    public void onReclaimTimer(int now) {
        if (openDialogId == 0 || claimedDialogId != openDialogId || normalizedName == null) {
            return;
        }
        port.saveClaim(openDialogId, SupportClaimText.format(now, ownTag, normalizedName));
    }

    public void onExpiryTimer(int now) {
        updateExpiry(now, false);
    }

    public void release(int now, Runnable done) {
        stopClaiming(now, done);
        openDialogId = 0;
        openReady = false;
    }

    private void claimIfNotYet(int now) {
        if (openDialogId == 0 || !openReady || claimedDialogId == openDialogId) {
            return;
        }
        if (normalizedName == null || isHeldBySomeone(openDialogId, now)) {
            return;
        }
        claimedDialogId = openDialogId;
        port.saveClaim(openDialogId, SupportClaimText.format(now, ownTag, normalizedName));
        if (!reclaiming) {
            reclaiming = true;
            port.startReclaimTimer();
        }
    }

    private void stopClaiming(int now, Runnable done) {
        port.cancelRead();
        port.cancelClaim();
        reclaiming = false;
        final long held = claimedDialogId;
        claimedDialogId = 0;
        if (held == 0 || isHeldBySomeone(held, now)) {
            if (done != null) {
                done.run();
            }
            return;
        }
        port.release(held, done);
    }

    private boolean isHeldBySomeone(long dialogId, int now) {
        final SupportClaimText.Claim claim = claims.get(dialogId);
        return claim != null && claim.till >= now;
    }

    private void updateExpiry(int now, boolean changed) {
        boolean openExpired = false;
        long nearest = NO_EXPIRY;
        final Iterator<Map.Entry<Long, SupportClaimText.Claim>> iterator =
            claims.entrySet().iterator();
        while (iterator.hasNext()) {
            final Map.Entry<Long, SupportClaimText.Claim> entry = iterator.next();
            final long expiry =
                (long) entry.getValue().till + SupportClaimText.EXPIRY_DELAY_SECONDS;
            if (expiry <= now) {
                iterator.remove();
                changed = true;
                if (entry.getKey() == openDialogId) {
                    openExpired = true;
                }
            } else if (nearest == NO_EXPIRY || expiry < nearest) {
                nearest = expiry;
            }
        }
        port.scheduleExpiry(nearest == NO_EXPIRY ? NO_EXPIRY : nearest - now);
        if (changed) {
            port.claimsChanged();
        }
        if (openExpired) {
            claimIfNotYet(now);
        }
    }

    private static boolean displayChanged(
        SupportClaimText.Claim previous,
        SupportClaimText.Claim current
    ) {
        if (previous == null || current == null) {
            return previous != current;
        }
        return !previous.name.equals(current.name);
    }
}
