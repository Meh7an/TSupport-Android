package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SupportClaimStateTest {

    private static final int NOW = 1762160000;
    private static final long OWN_TAG = 3735928559L;
    private static final long CHAT = 1001;
    private static final long OTHER_CHAT = 1002;
    private static final String OTHERS = "t:1762160060;u:5;n:Other";

    private static final class FakePort implements SupportClaimState.Port {
        final List<String> calls = new ArrayList<>();
        final List<Runnable> releases = new ArrayList<>();
        long expiryDelay = SupportClaimState.NO_EXPIRY;
        int changes;

        @Override
        public void readDraft(long dialogId) {
            calls.add("read " + dialogId);
        }

        @Override
        public void cancelRead() {
        }

        @Override
        public void saveClaim(long dialogId, String text) {
            calls.add("claim " + dialogId + " " + text);
        }

        @Override
        public void cancelClaim() {
        }

        @Override
        public void release(long dialogId, Runnable done) {
            calls.add("release " + dialogId);
            releases.add(done);
        }

        @Override
        public void startReclaimTimer() {
            calls.add("timer");
        }

        @Override
        public void scheduleExpiry(long delaySeconds) {
            expiryDelay = delaySeconds;
        }

        @Override
        public void claimsChanged() {
            changes++;
        }
    }

    private final FakePort port = new FakePort();
    private final SupportClaimState state = new SupportClaimState(OWN_TAG, port);

    private void openReady(long dialogId, String draft) {
        state.setOpenChat(dialogId, true, NOW);
        state.onDraftRead(dialogId, true, draft, NOW);
    }

    private static String claimText(long dialogId, int now, String name) {
        return "claim " + dialogId + " " + SupportClaimText.format(now, OWN_TAG, name);
    }

    @Test
    public void claimsAfterTheDraftIsReadAndTheNameIsKnown() {
        state.setOpenChat(CHAT, true, NOW);
        state.onDraftRead(CHAT, true, null, NOW);
        assertEquals(Arrays.asList("read " + CHAT), port.calls);

        state.setName("Agent;One", NOW);

        assertEquals(
            Arrays.asList("read " + CHAT, claimText(CHAT, NOW, "Agent_One"), "timer"),
            port.calls
        );
        assertEquals(CHAT, state.claimedDialogId());
    }

    @Test
    public void claimsAnywayWhenTheReadFails() {
        state.setName("Agent", NOW);
        state.setOpenChat(CHAT, true, NOW);
        state.onDraftRead(CHAT, false, null, NOW);

        assertEquals(CHAT, state.claimedDialogId());
    }

    @Test
    public void untrackedChatIsNeverReadNorClaimed() {
        state.setName("Agent", NOW);
        state.setOpenChat(CHAT, false, NOW);

        assertTrue(port.calls.isEmpty());
        assertEquals(0, state.claimedDialogId());
    }

    @Test
    public void doesNotTakeOverAndClaimsOnceTheOtherClaimExpires() {
        state.setName("Agent", NOW);
        openReady(CHAT, OTHERS);

        assertEquals(0, state.claimedDialogId());
        assertEquals(new SupportClaimText.Claim(NOW + 60, "Other"), state.claim(CHAT));
        assertEquals(62, port.expiryDelay);

        state.onExpiryTimer(NOW + 61);
        assertEquals(0, state.claimedDialogId());

        state.onExpiryTimer(NOW + 62);
        assertNull(state.claim(CHAT));
        assertEquals(SupportClaimState.NO_EXPIRY, port.expiryDelay);
        assertEquals(CHAT, state.claimedDialogId());
        assertEquals(claimText(CHAT, NOW + 62, "Agent"), port.calls.get(port.calls.size() - 2));
    }

    @Test
    public void expiryTimerTargetsTheNearestClaim() {
        state.apply(CHAT, "t:1762160030;u:5;n:A", NOW);
        state.apply(OTHER_CHAT, "t:1762160010;u:6;n:B", NOW);

        assertEquals(12, port.expiryDelay);

        state.onExpiryTimer(NOW + 12);

        assertNull(state.claim(OTHER_CHAT));
        assertEquals(20, port.expiryDelay);
    }

    @Test
    public void clearedClaimOfTheOpenChatIsTakenAtOnce() {
        state.setName("Agent", NOW);
        openReady(CHAT, OTHERS);

        state.apply(CHAT, null, NOW + 5);

        assertNull(state.claim(CHAT));
        assertEquals(CHAT, state.claimedDialogId());
    }

    @Test
    public void someoneElsesClaimEndsOurs() {
        state.setName("Agent", NOW);
        openReady(CHAT, null);

        state.apply(CHAT, OTHERS, NOW + 1);

        assertEquals(0, state.claimedDialogId());
    }

    @Test
    public void ourOwnClaimEchoKeepsIt() {
        state.setName("Agent", NOW);
        openReady(CHAT, null);

        state.apply(CHAT, SupportClaimText.format(NOW, OWN_TAG, "Agent"), NOW + 1);

        assertEquals(CHAT, state.claimedDialogId());
    }

    @Test
    public void reclaimResendsOnlyWhileHeld() {
        state.setName("Agent", NOW);
        openReady(CHAT, null);

        state.onReclaimTimer(NOW + 30);
        assertEquals(claimText(CHAT, NOW + 30, "Agent"), port.calls.get(port.calls.size() - 1));

        state.apply(CHAT, OTHERS, NOW + 31);
        final int count = port.calls.size();
        state.onReclaimTimer(NOW + 60);
        assertEquals(count, port.calls.size());
    }

    @Test
    public void reclaimTimerStartsOnce() {
        state.setName("Agent", NOW);
        openReady(CHAT, null);
        state.onDelivered(CHAT, NOW + 3);

        assertEquals(1, port.calls.stream().filter("timer"::equals).count());
    }

    @Test
    public void deliveredMessageClaimsAgainAtOnce() {
        state.setName("Agent", NOW);
        openReady(CHAT, null);

        state.onDelivered(CHAT, NOW + 3);

        assertEquals(claimText(CHAT, NOW + 3, "Agent"), port.calls.get(port.calls.size() - 1));
        state.onDelivered(OTHER_CHAT, NOW + 4);
        assertEquals(claimText(CHAT, NOW + 3, "Agent"), port.calls.get(port.calls.size() - 1));
    }

    @Test
    public void changingTheOpenChatReleasesTheHeldOne() {
        state.setName("Agent", NOW);
        openReady(CHAT, null);

        state.setOpenChat(OTHER_CHAT, true, NOW + 5);

        assertTrue(port.calls.contains("release " + CHAT));
        assertEquals(0, state.claimedDialogId());
        assertEquals("read " + OTHER_CHAT, port.calls.get(port.calls.size() - 1));
    }

    @Test
    public void staleDraftReadIsIgnored() {
        state.setName("Agent", NOW);
        state.setOpenChat(CHAT, true, NOW);
        state.setOpenChat(OTHER_CHAT, true, NOW);

        state.onDraftRead(CHAT, true, null, NOW);

        assertEquals(0, state.claimedDialogId());
    }

    @Test
    public void noReleaseWhenSomeoneElseHoldsTheChat() {
        state.setName("Agent", NOW);
        openReady(CHAT, null);
        state.apply(CHAT, OTHERS, NOW + 1);

        state.setOpenChat(0, false, NOW + 2);

        assertTrue(port.releases.isEmpty());
    }

    @Test
    public void releaseCanBeWaitedFor() {
        state.setName("Agent", NOW);
        openReady(CHAT, null);
        final boolean[] done = new boolean[1];

        state.release(NOW + 5, () -> done[0] = true);

        assertEquals(Arrays.asList("release " + CHAT), port.calls.subList(3, port.calls.size()));
        assertEquals(0, state.openDialogId());
        assertEquals(false, done[0]);
        port.releases.get(0).run();
        assertTrue(done[0]);
    }

    @Test
    public void releaseWithoutClaimCompletesAtOnce() {
        final boolean[] done = new boolean[1];

        state.release(NOW, () -> done[0] = true);

        assertTrue(done[0]);
        assertTrue(port.releases.isEmpty());
    }

    @Test
    public void releasedChatIsNotClaimedAgainUntilTheOpenChatChanges() {
        state.setName("Agent", NOW);
        openReady(CHAT, null);
        state.release(NOW + 1, null);
        final int count = port.calls.size();

        state.onDelivered(CHAT, NOW + 2);
        state.onReclaimTimer(NOW + 30);

        assertEquals(count, port.calls.size());
    }

    @Test
    public void chatListChangesOnlyWhenTheLineChanges() {
        state.apply(CHAT, OTHERS, NOW);
        assertEquals(1, port.changes);

        state.apply(CHAT, "t:1762160090;u:5;n:Other", NOW + 30);
        assertEquals(1, port.changes);

        state.apply(CHAT, "t:1762160090;u:5;n:Renamed", NOW + 30);
        assertEquals(2, port.changes);

        state.apply(CHAT, "", NOW + 31);
        assertEquals(3, port.changes);

        state.apply(OTHER_CHAT, "Hello", NOW + 31);
        assertEquals(3, port.changes);
    }

    @Test
    public void claimStaysVisibleUntilTillPlusTwo() {
        state.apply(CHAT, OTHERS, NOW);

        state.onExpiryTimer(NOW + 61);
        assertEquals(new SupportClaimText.Claim(NOW + 60, "Other"), state.claim(CHAT));

        state.onExpiryTimer(NOW + 62);
        assertNull(state.claim(CHAT));
    }
}
