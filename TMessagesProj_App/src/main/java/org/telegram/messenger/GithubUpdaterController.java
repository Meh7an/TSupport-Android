package org.telegram.messenger;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.regular.BuildConfig;
import org.telegram.messenger.supportmode.SupportReleaseRules;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.web.HttpGetFileTask;
import org.telegram.ui.web.HttpGetTask;

import java.io.File;
import java.util.ArrayList;

public class GithubUpdaterController {

    private static GithubUpdaterController instance;
    public static GithubUpdaterController getInstance() {
        if (instance == null) {
            instance = new GithubUpdaterController();
        }
        return instance;
    }

    public static boolean isEnabled() {
        return !TextUtils.isEmpty(BuildConfig.GITHUB_RELEASES_REPO);
    }

    public static String releasesUrl() {
        return "https://github.com/" + BuildConfig.GITHUB_RELEASES_REPO + "/releases/latest";
    }

    private static String latestReleaseApiUrl() {
        return "https://api.github.com/repos/" + BuildConfig.GITHUB_RELEASES_REPO + "/releases/latest";
    }

    private String version;
    private int versionCode;
    private String changelog;
    private String path;
    private long lastCheck;

    private String fileUrl;

    public GithubUpdaterController() {
        load();
    }

    private SharedPreferences getSharedPreferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("github_update", Activity.MODE_PRIVATE);
    }

    private void load() {
        final SharedPreferences prefs = getSharedPreferences();

        version = prefs.getString("version", null);
        versionCode = prefs.getInt("versionCode", 0);
        changelog = prefs.getString("changelog", null);
        path = prefs.getString("path", null);
        fileUrl = prefs.getString("fileUrl", null);
        lastCheck = prefs.getLong("lastCheck", 0L);

        if (getCurrentVersionCode() >= versionCode || !TextUtils.isEmpty(path) && !new File(path).exists()) {
            forgetUpdate();
            lastCheck = 0;
            save();
        }
    }

    private void save() {
        final SharedPreferences.Editor e = getSharedPreferences().edit();
        putOrRemove(e, "version", version);
        putOrRemove(e, "changelog", changelog);
        putOrRemove(e, "path", path);
        putOrRemove(e, "fileUrl", fileUrl);
        if (versionCode == 0) {
            e.remove("versionCode");
        } else {
            e.putInt("versionCode", versionCode);
        }
        if (lastCheck == 0) {
            e.remove("lastCheck");
        } else {
            e.putLong("lastCheck", lastCheck);
        }
        e.apply();
    }

    private static void putOrRemove(SharedPreferences.Editor e, String key, String value) {
        if (TextUtils.isEmpty(value)) {
            e.remove(key);
        } else {
            e.putString(key, value);
        }
    }

    private final static long CHECK_INTERVAL_PAUSED = 1000 * 60 * 60 * 24; // 1 day
    private final static long CHECK_INTERVAL = 1000 * 60 * 60 * 3; // 3 hours

    private boolean firstCheck = true;
    private boolean checkingForUpdate;
    private final Runnable scheduledUpdateCheck = () -> checkForUpdate(false, null);
    public void checkForUpdate(boolean force, Runnable whenDone) {
        if (checkingForUpdate) return;

        if (firstCheck) {
            force = true;
        }
        if (!force && System.currentTimeMillis() - lastCheck < (ApplicationLoader.mainInterfacePaused ? CHECK_INTERVAL_PAUSED : CHECK_INTERVAL)) {
            if (whenDone != null) {
                whenDone.run();
            }
            return;
        }

        final String url = latestReleaseApiUrl();
        checkingForUpdate = true;
        firstCheck = false;
        new HttpGetTask(str -> AndroidUtilities.runOnUIThread(() -> {
            checkingForUpdate = false;
            try {
                final JSONObject json = new JSONObject(str);
                final SupportReleaseRules.Release release = SupportReleaseRules.parseTag(json.getString("tag_name"));
                final String releaseFileUrl = apkUrl(json.optJSONArray("assets"));
                final String releaseChangelog = json.optString("body", null);

                final int oldVersionCode = this.versionCode;

                if (releaseFileUrl != null && SupportReleaseRules.isNewer(release, getCurrentVersion(), getCurrentVersionCode())) {
                    if (release.versionCode != versionCode) {
                        deleteDownloadedFile();
                        path = null;
                    }
                    version = release.version;
                    versionCode = release.versionCode;
                    fileUrl = releaseFileUrl;
                    changelog = releaseChangelog;
                } else {
                    deleteDownloadedFile();
                    forgetUpdate();
                }

                this.lastCheck = System.currentTimeMillis();
                save();

                if (this.versionCode != oldVersionCode) {
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appUpdateAvailable);
                }

                AndroidUtilities.cancelRunOnUIThread(this.scheduledUpdateCheck);
                AndroidUtilities.runOnUIThread(this.scheduledUpdateCheck, CHECK_INTERVAL);
                if (whenDone != null) {
                    whenDone.run();
                } else if (this.versionCode != oldVersionCode && !ApplicationLoader.mainInterfacePaused) {
                    final Context context = LaunchActivity.instance != null ? LaunchActivity.instance : ApplicationLoader.applicationContext;
                    final BetaUpdate pendingUpdate = getUpdate();
                    if (context != null && pendingUpdate != null) {
                        ApplicationLoader.applicationLoaderInstance.showCustomUpdateAppPopup(context, pendingUpdate, UserConfig.selectedAccount);
                    }
                }
            } catch (Exception e) {
                FileLog.e("Failed to check for an update at " + url, e);
                if (whenDone != null) {
                    whenDone.run();
                }
            }
        })).setHeader("Accept", "application/vnd.github+json").execute(url);
    }

    private static String apkUrl(JSONArray assets) {
        if (assets == null) {
            return null;
        }
        final ArrayList<String> names = new ArrayList<>();
        for (int i = 0; i < assets.length(); i++) {
            final JSONObject asset = assets.optJSONObject(i);
            names.add(asset == null ? null : asset.optString("name", null));
        }
        final int index = SupportReleaseRules.apkIndex(names);
        if (index < 0) {
            return null;
        }
        final String url = assets.optJSONObject(index).optString("browser_download_url", null);
        return TextUtils.isEmpty(url) ? null : url;
    }

    private void forgetUpdate() {
        version = null;
        versionCode = 0;
        path = null;
        fileUrl = null;
        changelog = null;
    }

    private void deleteDownloadedFile() {
        if (TextUtils.isEmpty(path)) return;
        try {
            new File(path).delete();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public BetaUpdate getUpdate() {
        if (version == null || versionCode == 0) {
            return null;
        }
        return new BetaUpdate(version, versionCode, changelog);
    }

    private boolean downloading;
    private float downloadingProgress;
    private HttpGetFileTask downloadingTask;
    public void downloadUpdate() {
        downloadUpdate(false);
    }
    private void downloadUpdate(boolean triedGettingFileUrl) {
        if (downloading || !TextUtils.isEmpty(path)) return;

        if (TextUtils.isEmpty(fileUrl)) {
            if (!triedGettingFileUrl) {
                checkForUpdate(true, () -> downloadUpdate(true));
            }
            return;
        }

        downloading = true;
        downloadingProgress = 0.0f;
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appUpdateLoading);

        downloadingTask = new HttpGetFileTask(
            downloadedFile -> AndroidUtilities.runOnUIThread(() -> {
                if (downloadedFile != null) {
                    deleteDownloadedFile();
                    path = downloadedFile.getAbsolutePath();
                    save();
                    downloadingProgress = 1.0f;
                }
                downloading = false;
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appUpdateAvailable);
            }),
            progress -> {
                downloadingProgress = progress;
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appUpdateLoading);
            }
        ).setOverrideExtension("apk");
        downloadingTask.execute(fileUrl);
    }
    public void cancelDownloadingUpdate() {
        if (!downloading) return;
        if (downloadingTask != null) {
            downloadingTask.cancel(false);
        }
        downloading = false;
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appUpdateAvailable);
    }

    public boolean isDownloading() {
        return downloading;
    }

    public float getDownloadingProgress() {
        return downloadingProgress;
    }

    public File getDownloadedFile() {
        if (path == null)
            return null;
        final File file = new File(path);
        if (!file.exists()) {
            path = null;
            save();
            return null;
        }
        return file;
    }

    private String getCurrentVersion() {
        try {
            return ApplicationLoader.applicationContext.getPackageManager().getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0).versionName;
        } catch (Exception e) {
            FileLog.e(e);
            return "";
        }
    }

    private int getCurrentVersionCode() {
        try {
            return ApplicationLoader.applicationContext.getPackageManager().getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0).versionCode;
        } catch (Exception e) {
            FileLog.e(e);
            return 0;
        }
    }

}
