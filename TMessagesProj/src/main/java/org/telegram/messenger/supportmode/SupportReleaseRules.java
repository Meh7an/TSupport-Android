package org.telegram.messenger.supportmode;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SupportReleaseRules {

    private static final Pattern TAG = Pattern.compile("v?(\\d+(?:\\.\\d+)*)-(\\d+)");

    private SupportReleaseRules() {
    }

    public static final class Release {

        public final String version;
        public final int versionCode;

        Release(String version, int versionCode) {
            this.version = version;
            this.versionCode = versionCode;
        }
    }

    public static Release parseTag(String tag) {
        if (tag == null) {
            return null;
        }
        final Matcher matcher = TAG.matcher(tag.trim());
        if (!matcher.matches()) {
            return null;
        }
        try {
            final int versionCode = Integer.parseInt(matcher.group(2));
            return versionCode > 0 ? new Release(matcher.group(1), versionCode) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static int apkIndex(List<String> assetNames) {
        for (int i = 0; i < assetNames.size(); i++) {
            final String name = assetNames.get(i);
            if (name != null && name.toLowerCase(Locale.ROOT).endsWith(".apk")) {
                return i;
            }
        }
        return -1;
    }

    public static boolean isNewer(Release release, String installedVersion, int installedVersionCode) {
        return release != null
            && release.versionCode > installedVersionCode
            && compareVersions(release.version, installedVersion) >= 0;
    }

    static int compareVersions(String a, String b) {
        final String[] left = a == null ? new String[0] : a.split("\\.");
        final String[] right = b == null ? new String[0] : b.split("\\.");
        for (int i = 0; i < Math.max(left.length, right.length); i++) {
            final int difference = Integer.compare(part(left, i), part(right, i));
            if (difference != 0) {
                return difference;
            }
        }
        return 0;
    }

    private static int part(String[] parts, int index) {
        if (index >= parts.length) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[index]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
