package org.telegram.messenger.supportmode;

import android.os.SystemClock;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.support.LongSparseIntArray;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class SupportController extends BaseController {

    private static final SupportController[] instances = new SupportController[UserConfig.MAX_ACCOUNT_COUNT];

    public static SupportController getInstance(int accountNum) {
        SupportController local = instances[accountNum];
        if (local == null) {
            synchronized (SupportController.class) {
                local = instances[accountNum];
                if (local == null) {
                    local = new SupportController(accountNum);
                    instances[accountNum] = local;
                }
            }
        }
        return local;
    }

    public static void cleanup(int accountNum) {
        final SupportController local = instances[accountNum];
        final SupportTemplateFiles templates = local != null ? local.reset() : null;
        if (templates != null) {
            templates.close(true);
        } else {
            final File folder = SupportTemplateFiles.folder(accountNum);
            if (folder.exists()) {
                Utilities.globalQueue.postRunnable(
                    () -> SupportTemplatesManager.deleteFolder(folder)
                );
            }
        }
        SupportSettingsPreferences.delete(accountNum);
    }

    private final Object sync = new Object();
    private boolean decided;
    private boolean active;
    private boolean backgroundTasksStarted;
    private SupportSettingsPreferences settingsPreferences;
    private SupportSettings settings;
    private String shortcutOverridesEncoded = SupportSettings.DEFAULT_SHORTCUT_OVERRIDES;
    private List<SupportShortcuts.KeyOverride> shortcutOverrides = Collections.emptyList();
    private SupportPremiumStatus premiumStatus;
    private SupportSendReader sendReader;
    private SupportDeletedUsers deletedUsers;
    private SupportReactions reactions;
    private SupportChatListLoader chatListLoader;
    private SupportFolderChats folderChats;
    private SupportChatOrder chatOrder;
    private SupportOutgoingOnlyFilter outgoingOnlyFilter;
    private SupportChatCleanup chatCleanup;
    private SupportHiddenChatSweep hiddenChatSweep;
    private SupportClaimStore claimStore;
    private SupportClaims claims;
    private SupportTemplateFiles templateFiles;
    private SupportNotes notes;
    private SupportSearchReads searchReads;
    private SupportChatHistory chatHistory;
    private final SupportSearchResults searchResults = new SupportSearchResults();
    private volatile long resetStartedAt;
    private long doneGuardDialogId;
    private long doneGuardUntil;
    private final SupportFocusSkip focusSkip = new SupportFocusSkip();
    private final Set<Long> tagsHeldDialogs = ConcurrentHashMap.newKeySet();

    public SupportController(int accountNum) {
        super(accountNum);
    }

    public boolean isActive() {
        synchronized (sync) {
            if (!decided) {
                final TLRPC.User self = getUserConfig().getCurrentUser();
                if (self == null) {
                    return false;
                }
                active = SupportPhone.isSupportPhone(self.phone);
                decided = true;
                FileLog.d("SupportController account " + currentAccount + " decided active=" + active);
            }
            return active;
        }
    }

    public SupportSettings getSettings() {
        if (!isActive()) {
            return null;
        }
        synchronized (sync) {
            if (settings == null) {
                settingsPreferences = new SupportSettingsPreferences(currentAccount);
                settings = new SupportSettings(settingsPreferences, key -> AndroidUtilities.runOnUIThread(() -> getNotificationCenter().postNotificationName(NotificationCenter.supportSettingsDidChange, key)));
            }
            return settings;
        }
    }

    public boolean sendsAllSilently() {
        final SupportSettings local = getSettings();
        return local != null && local.isSendAllSilently();
    }

    public boolean showsTrailingTags() {
        final SupportSettings local = getSettings();
        return local != null && local.isTrailingTags();
    }

    public boolean collapsesMiddleTags() {
        final SupportSettings local = getSettings();
        return local != null && local.isCollapseMiddleTags();
    }

    public boolean allowsAutoDownload(boolean stored) {
        final SupportSettings local = getSettings();
        return SupportQuietRules.allows(stored, local != null, local != null && local.isAutomaticMediaDownload());
    }

    public boolean allowsInAppAlert(boolean stored) {
        final SupportSettings local = getSettings();
        return SupportQuietRules.allows(stored, local != null, local != null && local.isInAppNotifications());
    }

    public boolean hidesProfilePhotos() {
        final SupportSettings local = getSettings();
        return SupportQuietRules.hidesProfilePhotos(local != null, local != null && local.isHideProfilePhotos());
    }

    public void holdTags(long dialogId, boolean hold) {
        if (hold) {
            tagsHeldDialogs.add(dialogId);
        } else {
            tagsHeldDialogs.remove(dialogId);
        }
    }

    public boolean holdsTags(long dialogId) {
        return tagsHeldDialogs.contains(dialogId);
    }

    public boolean blocksScheduling() {
        return isActive();
    }

    public boolean blocksCalls() {
        return isActive();
    }

    public boolean blocksStories() {
        return isActive();
    }

    public boolean blocksPremiumOffers() {
        return isActive();
    }

    public boolean showsPremiumBadges() {
        return SupportPremiumRules.showsPremiumBadges(isActive(), getMessagesController().premiumFeaturesBlocked());
    }

    public SupportChatReads createChatReads(long dialogId, int chatMode) {
        if (!isActive()) {
            return SupportChatReads.UNRESTRICTED;
        }
        final boolean savedMessages = dialogId == getUserConfig().getClientUserId();
        return SupportChatReads.forSupportChat(chatMode == 0, savedMessages);
    }

    public void readOnSend(TLRPC.Message message, boolean deferred) {
        final SupportSendReader local = getSendReader();
        if (local != null) {
            local.read(message, deferred);
        }
    }

    public void readOnSend(long dialogId) {
        final SupportSendReader local = getSendReader();
        if (local != null) {
            local.read(dialogId);
        }
    }

    public void clearDeletedUsersReadStates(
        ArrayList<TLRPC.Dialog> dialogs,
        ArrayList<TLRPC.User> users
    ) {
        final SupportDeletedUsers local = getDeletedUsers();
        if (local != null) {
            local.clearReadStates(dialogs, users);
        }
    }

    public boolean ignoresReadUpdate(TLRPC.Update update) {
        final SupportDeletedUsers local = getDeletedUsers();
        return local != null && local.ignoresUpdate(update);
    }

    public boolean ignoresUnreadMark(long dialogId, long taskId) {
        final SupportDeletedUsers local = getDeletedUsers();
        return local != null && local.ignoresUnreadMark(dialogId, taskId);
    }

    public boolean keepsNoReadState(long dialogId) {
        final SupportDeletedUsers local = getDeletedUsers();
        return local != null && local.keepsNoReadState(dialogId);
    }

    public void keepStoredReactions(ArrayList<TLRPC.Message> messages) {
        final SupportReactions local = getReactions();
        if (local != null) {
            local.keepStored(messages);
        }
    }

    public void keepStoredReactions(TLRPC.Message message) {
        final SupportReactions local = getReactions();
        if (local != null) {
            local.keepStored(message);
        }
    }

    public void keepReactions(TLRPC.Message incoming, TLRPC.Message old) {
        final SupportReactions local = getReactions();
        if (local != null) {
            local.keepInMemory(incoming, old);
        }
    }

    public void storeSentReaction(MessageObject messageObject, TLRPC.TL_error error) {
        final SupportReactions local = getReactions();
        if (local != null && error == null) {
            local.storeSent(messageObject);
        }
    }

    public boolean holdsDialogs(int folderId) {
        final SupportChatListLoader local = getChatListLoader();
        return local != null && local.holds(folderId);
    }

    public void continueDialogLoad() {
        final SupportChatListLoader local = getChatListLoader();
        if (local != null) {
            local.continueLoading();
        }
    }

    public void setChatLoadPeriod(int period) {
        final SupportChatListLoader local = getChatListLoader();
        if (local != null) {
            local.setPeriod(period);
        }
    }

    public void loadMoreChats(int holeTimestamp) {
        final SupportChatListLoader local = getChatListLoader();
        if (local != null) {
            local.loadMore(holeTimestamp);
        }
    }

    public SupportChatPeriod.State storedChatsState() {
        final SupportChatListLoader local = getChatListLoader();
        return local == null ? SupportChatPeriod.State.ALL_LOADED : local.storedState();
    }

    public SupportChatPeriod.State chatListState(int... folderIds) {
        final SupportChatListLoader local = getChatListLoader();
        return local == null ? SupportChatPeriod.State.ALL_LOADED : local.listState(folderIds);
    }

    public SupportChatOrder prepareDialogSort(ArrayList<TLRPC.Dialog> dialogs) {
        final SupportChatOrder local = getChatOrder();
        return local == null ? null : local.prepare(dialogs);
    }

    public SupportOutgoingOnlyFilter startOutgoingOnlySort() {
        final SupportSettings local = getSettings();
        final boolean hides = local != null && local.isHideChatsWithoutIncomingMessages();
        synchronized (sync) {
            if (!hides) {
                outgoingOnlyFilter = null;
                return null;
            }
            if (outgoingOnlyFilter == null) {
                outgoingOnlyFilter = new SupportOutgoingOnlyFilter(currentAccount);
            }
            outgoingOnlyFilter.begin();
            return outgoingOnlyFilter;
        }
    }

    public boolean flipsOutgoingOnly(long dialogId) {
        final SupportOutgoingOnlyFilter local = getOutgoingOnlyFilter();
        return local != null && local.flips(dialogId);
    }

    public boolean flipsOutgoingOnly(LongSparseIntArray dialogIds) {
        final SupportOutgoingOnlyFilter local = getOutgoingOnlyFilter();
        return local != null && dialogIds != null && local.flips(dialogIds);
    }

    public void setHideChatsWithoutIncomingMessages(boolean value) {
        final SupportSettings local = getSettings();
        if (local == null) {
            return;
        }
        local.setHideChatsWithoutIncomingMessages(value);
        getMessagesController().sortDialogs(null);
        getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
    }

    public void setAutomaticMediaDownload(boolean value) {
        final SupportSettings local = getSettings();
        if (local == null) {
            return;
        }
        local.setAutomaticMediaDownload(value);
        getDownloadController().checkAutodownloadSettings();
    }

    public void setHideProfilePhotos(boolean value) {
        final SupportSettings local = getSettings();
        if (local == null) {
            return;
        }
        local.setHideProfilePhotos(value);
        getNotificationCenter().postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_AVATAR | MessagesController.UPDATE_MASK_CHAT_AVATAR);
    }

    public void setFixChatsOrder(boolean value) {
        final SupportSettings local = getSettings();
        final SupportChatOrder order = getChatOrder();
        if (local == null || order == null) {
            return;
        }
        local.setFixChatsOrder(value);
        order.onSettingChanged();
    }

    public void onUpdatesSynced() {
        final SupportChatOrder local = getChatOrder();
        if (local != null) {
            local.onUpdatesSynced();
        }
    }

    public void startBackgroundTasks() {
        if (!isActive()) {
            return;
        }
        synchronized (sync) {
            if (backgroundTasksStarted) {
                return;
            }
            backgroundTasksStarted = true;
        }
        FileLog.d("SupportController account " + currentAccount + " background tasks started");
        final SupportDeletedUsers local = getDeletedUsers();
        if (local != null) {
            local.scheduleSweep();
        }
        final SupportFolderChats chats = getFolderChats();
        if (chats != null) {
            chats.start();
        }
        startCleanup();
        SupportSuggestions.trimStored(currentAccount);
        getClaims();
        final SupportTemplateFiles templates = getTemplateFiles();
        if (templates != null) {
            templates.reload(null);
        }
    }

    public SupportTemplateFiles getTemplateFiles() {
        if (!isActive()) {
            return null;
        }
        synchronized (sync) {
            if (templateFiles == null) {
                templateFiles = new SupportTemplateFiles(currentAccount);
            }
            return templateFiles;
        }
    }

    public SupportNotes getNotes() {
        if (!isActive()) {
            return null;
        }
        synchronized (sync) {
            if (notes == null) {
                notes = new SupportNotes(currentAccount);
            }
            return notes;
        }
    }

    public SupportNote noteOf(long userId) {
        final SupportNotes local = getNotes();
        return local == null ? null : local.get(userId);
    }

    public void refreshNoteBesideFullUser(TLRPC.User user) {
        if (user == null || user.id == getUserConfig().getClientUserId()) {
            return;
        }
        final SupportNotes local = getNotes();
        if (local != null) {
            local.refresh(user, null);
        }
    }

    public void storePtsTotalLimit(TLRPC.TL_jsonObject appConfig) {
        SupportPtsTotalLimitConfig.store(currentAccount, appConfig);
    }

    public void applyPtsTotalLimit(TLRPC.TL_updates_getDifference request) {
        if (!isActive()) {
            return;
        }
        final int configured = SupportPtsTotalLimitConfig.configuredLimit(currentAccount);
        final int limit = SupportPtsTotalLimit.forSupport(configured);
        if (limit == SupportPtsTotalLimit.NO_LIMIT) {
            request.flags &= ~1;
            request.pts_total_limit = 0;
        } else {
            request.flags |= 1;
            request.pts_total_limit = limit;
        }
        FileLog.d("SupportController account " + currentAccount + " pts_total_limit " + limit);
    }

    public boolean isPremium(TLRPC.User self) {
        final SupportPremiumStatus local = getPremiumStatus();
        return local == null ? self.premium : local.isPremium(self.premium);
    }

    public boolean isRichTextUnlocked() {
        return getUserConfig().isPremium() || isActive();
    }

    public void onPremiumPromo(TLRPC.TL_help_premiumPromo promo) {
        final SupportPremiumStatus local = getPremiumStatus();
        if (local == null || promo == null || !local.update(promo.status_text)) {
            return;
        }
        FileLog.d("SupportController account " + currentAccount + " premium from status "
            + local.isFromStatus());
        final TLRPC.User self = getUserConfig().getCurrentUser();
        if (self != null && self.premium) {
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            getMessagesController().updatePremium(getUserConfig().isPremium());
            getNotificationCenter().postNotificationName(
                NotificationCenter.currentUserPremiumStatusChanged
            );
            NotificationCenter.getGlobalInstance().postNotificationName(
                NotificationCenter.premiumStatusChangedGlobal
            );
            getMediaDataController().loadReactions(false, null);
            getMessagesController().getStoriesController().invalidateStoryLimit();
        });
    }

    public void onDialogsResetStarted() {
        final SupportChatOrder local = getChatOrder();
        if (local != null) {
            stopCleanup();
            resetStartedAt = SystemClock.elapsedRealtime();
            local.onResetStarted();
        }
    }

    public void logResetDelete(int dialogCount, long durationMs) {
        if (isActive()) {
            FileLog.d("SupportController account " + currentAccount + " reset deleted "
                + dialogCount + " dialogs in " + durationMs + " ms");
        }
    }

    public boolean keepsDraftsOnReset() {
        return isActive();
    }

    public boolean keepsDraftLocal(long threadId) {
        return SupportDraftRules.keepsLocal(isActive(), threadId);
    }

    public boolean keepsMainDraftsLocal() {
        return keepsDraftLocal(SupportDraftRules.MAIN_THREAD);
    }

    public boolean hidesDeleteAllCloudDrafts() {
        return isActive();
    }

    public TLRPC.DraftMessage sortDraft(long dialogId) {
        if (keepsMainDraftsLocal()) {
            return null;
        }
        return getMediaDataController().getDraft(dialogId, SupportDraftRules.MAIN_THREAD);
    }

    public boolean takesReceivedDraft(
        long dialogId,
        long threadId,
        TLRPC.DraftMessage draft,
        SupportDraftRules.Source source
    ) {
        final SupportDraftRules.Received received =
            SupportDraftRules.received(isActive(), threadId, source);
        if (received == SupportDraftRules.Received.ROUTE) {
            routeReceivedDraft(dialogId, draft, source);
        }
        return received != SupportDraftRules.Received.STORE;
    }

    public void onDialogsReset() {
        if (!isActive()) {
            return;
        }
        final long startedAt = resetStartedAt;
        final long durationMs = startedAt == 0 ? -1 : SystemClock.elapsedRealtime() - startedAt;
        resetStartedAt = 0;
        FileLog.d("SupportController account " + currentAccount + " reset done in "
            + durationMs + " ms");
        final SupportFolderChats chats = getFolderChats();
        if (chats != null) {
            chats.restart();
        }
        final SupportChatOrder order = getChatOrder();
        if (order != null) {
            order.onReset();
        }
    }

    public int updateOpenChat(int token, long dialogId) {
        if (token == 0 && dialogId == 0) {
            return 0;
        }
        final SupportClaims local = getClaims();
        return local == null ? 0 : local.update(token, dialogId);
    }

    public SupportClaimText.Claim claimOf(long dialogId) {
        final SupportClaims local = getClaims();
        return local == null ? null : local.claim(dialogId);
    }

    public void releaseClaimOnLogout() {
        final SupportClaims local;
        synchronized (sync) {
            local = claims;
        }
        if (local != null) {
            local.releaseOnLogout();
        }
    }

    public void releaseClaim(Runnable done) {
        final SupportClaims local;
        synchronized (sync) {
            local = claims;
        }
        if (local == null) {
            done.run();
        } else {
            local.release(done);
        }
    }

    public boolean switchesAfterSend() {
        final SupportSettings local = getSettings();
        return local != null && local.getSwitchBehavior() != SupportSettings.SwitchBehavior.NONE;
    }

    public void guardDone(long dialogId) {
        doneGuardDialogId = dialogId;
        doneGuardUntil = SystemClock.elapsedRealtime() + SupportDoneRules.SWITCH_GUARD_MS;
    }

    public boolean ignoresDone(long dialogId) {
        return dialogId == doneGuardDialogId
            && SupportDoneRules.isGuarded(SystemClock.elapsedRealtime(), doneGuardUntil);
    }

    public boolean hidesKeyboardOnSwitch() {
        final SupportSettings local = getSettings();
        return local != null && SupportKeyboardRules.hidesOnSwitch(
            local.isHideKeyboardOnSwitch(),
            AndroidUtilities.usingHardwareInput
        );
    }

    public void skipComposerFocus(long dialogId) {
        focusSkip.skip(dialogId, SystemClock.elapsedRealtime());
    }

    public boolean takeComposerFocusSkip(long dialogId) {
        return focusSkip.take(dialogId, SystemClock.elapsedRealtime());
    }

    public boolean swipesToNextChat() {
        final SupportSettings local = getSettings();
        return local != null && local.isSwipeToNextChat();
    }

    public long swipeTarget(long dialogId, int filterId) {
        final SupportSettings local = getSettings();
        if (local == null) {
            return SupportChatWalk.NO_TARGET;
        }
        final boolean downward = SupportSwipeRules.isDownward(local.getSwitchBehavior());
        return unreadChat(dialogId, filterId, searchResults.chats(), downward);
    }

    public long switchTarget(long dialogId, int filterId) {
        final SupportSettings local = getSettings();
        if (local == null) {
            return SupportChatWalk.NO_TARGET;
        }
        switch (local.getSwitchBehavior()) {
            case NEXT:
                return unreadChat(dialogId, filterId, searchResults.chats(), true);
            case PREVIOUS:
                return unreadChat(dialogId, filterId, searchResults.chats(), false);
            default:
                return SupportChatWalk.NO_TARGET;
        }
    }

    public void setSearchResults(SupportSearchResults.Source source, boolean shown) {
        if (!isActive()) {
            return;
        }
        if (shown) {
            searchResults.set(source);
        } else {
            searchResults.clear(source);
        }
    }

    public boolean showsAllSearchResults() {
        final SupportSettings local = getSettings();
        return local == null || local.isAllSearchResults();
    }

    public void setAllSearchResults(boolean value) {
        final SupportSettings local = getSettings();
        if (local != null) {
            local.setAllSearchResults(value);
        }
    }

    public long searchRowChat(MessageObject message) {
        final long dialogId = message.getDialogId();
        if (dialogId >= 0 || DialogObject.isEncryptedDialog(dialogId)) {
            return dialogId;
        }
        final TLRPC.Chat chat = getMessagesController().getChat(-dialogId);
        final long migratedTo = chat != null && chat.migrated_to != null
            ? chat.migrated_to.channel_id
            : 0;
        return SupportSearchRules.rowChat(dialogId, migratedTo);
    }

    public void groupHashtagResults(
        boolean myMessages,
        ArrayList<MessageObject> results,
        ArrayList<MessageObject> loaded
    ) {
        if (!myMessages || showsAllSearchResults()) {
            return;
        }
        final ArrayList<MessageObject> kept = SupportSearchRules.onePerChat(
            results, this::searchRowChat, message -> false, new HashSet<>()
        );
        if (kept.size() == results.size()) {
            return;
        }
        final Set<MessageObject> keptSet = Collections.newSetFromMap(new IdentityHashMap<>());
        keptSet.addAll(kept);
        results.clear();
        results.addAll(kept);
        loaded.retainAll(keptSet);
    }

    public SupportSearchReads getSearchReads() {
        if (!isActive()) {
            return null;
        }
        synchronized (sync) {
            if (searchReads == null) {
                searchReads = new SupportSearchReads(currentAccount);
            }
            return searchReads;
        }
    }

    public long unreadChat(long dialogId, int filterId, long[] searchResults, boolean downward) {
        return walk(dialogId, filterId, searchResults, downward, false);
    }

    public long listNeighbour(long dialogId, int filterId, boolean downward) {
        return walk(dialogId, filterId, searchResults.chats(), downward, true);
    }

    private long walk(
        long dialogId,
        int filterId,
        long[] searchResults,
        boolean downward,
        boolean anyChat
    ) {
        final SupportChatListLoader loader = getChatListLoader();
        final SupportChatOrder order = getChatOrder();
        if (loader == null || order == null) {
            return SupportChatWalk.NO_TARGET;
        }
        final SupportOutgoingOnlyFilter hiding = getOutgoingOnlyFilter();
        final boolean hidden = hiding != null && hiding.isHidden(dialogId);
        final long target = new SupportChatSwitch(
            currentAccount, loader, order, dialogId, hidden, getSearchReads(), anyChat
        ).target(filterId, searchResults, downward);
        FileLog.d("SupportController account " + currentAccount + (anyChat ? " neighbour " : " unread ")
            + (downward ? "next" : "previous") + " in filter " + filterId
            + (searchResults == null ? "" : " search " + searchResults.length) + ": "
            + (target == SupportChatWalk.NO_TARGET ? "none" : "found"));
        return target;
    }

    public SupportChatHistory getChatHistory() {
        if (!isActive()) {
            return null;
        }
        synchronized (sync) {
            if (chatHistory == null) {
                chatHistory = new SupportChatHistory();
            }
            return chatHistory;
        }
    }

    public List<SupportShortcuts.KeyOverride> shortcutOverrides() {
        final SupportSettings local = getSettings();
        if (local == null) {
            return Collections.emptyList();
        }
        final String encoded = local.getShortcutOverrides();
        synchronized (sync) {
            if (!encoded.equals(shortcutOverridesEncoded)) {
                shortcutOverrides = SupportShortcutCodec.decode(encoded);
                shortcutOverridesEncoded = encoded;
            }
            return shortcutOverrides;
        }
    }

    public void setShortcutOverrides(List<SupportShortcuts.KeyOverride> overrides) {
        final SupportSettings local = getSettings();
        if (local != null) {
            local.setShortcutOverrides(SupportShortcutCodec.encode(overrides));
        }
    }

    private void routeReceivedDraft(
        long dialogId,
        TLRPC.DraftMessage draft,
        SupportDraftRules.Source source
    ) {
        final SupportClaims local = getClaims();
        if (local != null) {
            local.onReceivedDraft(dialogId, draft);
        }
    }

    private SupportClaimStore getClaimStore() {
        if (getSettings() == null) {
            return null;
        }
        synchronized (sync) {
            if (claimStore == null && settingsPreferences != null) {
                claimStore = new SupportClaimStore(settingsPreferences, Utilities.random);
            }
            return claimStore;
        }
    }

    private SupportClaims getClaims() {
        final SupportClaimStore store = getClaimStore();
        if (store == null) {
            return null;
        }
        synchronized (sync) {
            if (claims == null) {
                claims = new SupportClaims(currentAccount, store);
                FileLog.d("SupportController account " + currentAccount + " claims started");
            }
            return claims;
        }
    }

    private SupportSendReader getSendReader() {
        if (!isActive()) {
            return null;
        }
        synchronized (sync) {
            if (sendReader == null) {
                sendReader = new SupportSendReader(currentAccount);
            }
            return sendReader;
        }
    }

    private SupportPremiumStatus getPremiumStatus() {
        if (getSettings() == null) {
            return null;
        }
        synchronized (sync) {
            if (premiumStatus == null && settingsPreferences != null) {
                premiumStatus = new SupportPremiumStatus(settingsPreferences);
            }
            return premiumStatus;
        }
    }

    private SupportReactions getReactions() {
        if (!isActive()) {
            return null;
        }
        synchronized (sync) {
            if (reactions == null) {
                reactions = new SupportReactions(currentAccount);
            }
            return reactions;
        }
    }

    private SupportDeletedUsers getDeletedUsers() {
        if (!isActive()) {
            return null;
        }
        synchronized (sync) {
            if (deletedUsers == null) {
                deletedUsers = new SupportDeletedUsers(currentAccount);
            }
            return deletedUsers;
        }
    }

    private SupportChatListLoader getChatListLoader() {
        final SupportSettings local = getSettings();
        if (local == null) {
            return null;
        }
        synchronized (sync) {
            if (chatListLoader == null) {
                chatListLoader = new SupportChatListLoader(currentAccount, local);
            }
            return chatListLoader;
        }
    }

    private SupportOutgoingOnlyFilter getOutgoingOnlyFilter() {
        synchronized (sync) {
            return outgoingOnlyFilter;
        }
    }

    private SupportFolderChats getFolderChats() {
        if (!isActive()) {
            return null;
        }
        synchronized (sync) {
            if (folderChats == null) {
                folderChats = new SupportFolderChats(currentAccount);
            }
            return folderChats;
        }
    }

    private SupportChatOrder getChatOrder() {
        final SupportSettings local = getSettings();
        final SupportChatListLoader loader = getChatListLoader();
        if (local == null || loader == null) {
            return null;
        }
        synchronized (sync) {
            if (chatOrder == null) {
                chatOrder = new SupportChatOrder(currentAccount, local, loader);
            }
            return chatOrder;
        }
    }

    private void startCleanup() {
        final SupportChatListLoader loader = getChatListLoader();
        final SupportChatOrder order = getChatOrder();
        if (loader == null || order == null) {
            return;
        }
        final SupportChatRemoval removal = new SupportChatRemoval(currentAccount);
        final SupportChatCleanup cleanup =
            new SupportChatCleanup(currentAccount, loader, order, removal);
        final SupportHiddenChatSweep sweep = new SupportHiddenChatSweep(currentAccount, removal);
        synchronized (sync) {
            chatCleanup = cleanup;
            hiddenChatSweep = sweep;
        }
        cleanup.start();
        sweep.start();
    }

    private void stopCleanup() {
        synchronized (sync) {
            if (chatCleanup != null) {
                chatCleanup.stop();
            }
            if (hiddenChatSweep != null) {
                hiddenChatSweep.stop();
            }
        }
    }

    private SupportTemplateFiles reset() {
        stopCleanup();
        final SupportTemplateFiles templates;
        synchronized (sync) {
            templates = templateFiles;
            templateFiles = null;
            if (folderChats != null) {
                folderChats.stop();
            }
            if (claims != null) {
                claims.stop();
            }
            if (notes != null) {
                notes.clear();
            }
            decided = false;
            active = false;
            backgroundTasksStarted = false;
            if (settingsPreferences != null) {
                settingsPreferences.clear();
            }
            settingsPreferences = null;
            settings = null;
            premiumStatus = null;
            sendReader = null;
            deletedUsers = null;
            reactions = null;
            chatListLoader = null;
            folderChats = null;
            chatOrder = null;
            outgoingOnlyFilter = null;
            chatCleanup = null;
            hiddenChatSweep = null;
            claimStore = null;
            claims = null;
            notes = null;
            searchReads = null;
            chatHistory = null;
            resetStartedAt = 0;
        }
        searchResults.reset();
        focusSkip.clear();
        FileLog.d("SupportController account " + currentAccount + " reset");
        return templates;
    }
}
