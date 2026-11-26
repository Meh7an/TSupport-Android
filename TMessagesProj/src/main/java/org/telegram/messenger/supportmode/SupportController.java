package org.telegram.messenger.supportmode;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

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
        if (local != null) {
            local.reset();
        }
        SupportSettingsPreferences.delete(accountNum);
    }

    private final Object sync = new Object();
    private boolean decided;
    private boolean active;
    private boolean backgroundTasksStarted;
    private SupportSettingsPreferences settingsPreferences;
    private SupportSettings settings;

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
    }

    private void reset() {
        synchronized (sync) {
            decided = false;
            active = false;
            backgroundTasksStarted = false;
            if (settingsPreferences != null) {
                settingsPreferences.clear();
            }
            settingsPreferences = null;
            settings = null;
        }
        FileLog.d("SupportController account " + currentAccount + " reset");
    }
}
