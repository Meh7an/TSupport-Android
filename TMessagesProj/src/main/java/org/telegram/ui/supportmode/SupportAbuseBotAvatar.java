package org.telegram.ui.supportmode;

import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;

import androidx.core.content.ContextCompat;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.supportmode.SupportAbuseBotRules;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;

public final class SupportAbuseBotAvatar {

    private static Drawable lightIcon;
    private static Drawable darkIcon;

    private SupportAbuseBotAvatar() {
    }

    public static boolean matches(int account, TLRPC.User user) {
        if (user == null || account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            return false;
        }
        return SupportAbuseBotRules.isAbuseBot(
            user.bot,
            UserObject.hasPhoto(user),
            UserObject.getPublicUsername(user)
        ) && SupportController.getInstance(account).isActive();
    }

    public static int topColor(Theme.ResourcesProvider resourcesProvider) {
        return SupportAbuseBotRules.topColor(isDark(resourcesProvider));
    }

    public static int bottomColor(Theme.ResourcesProvider resourcesProvider) {
        return SupportAbuseBotRules.bottomColor(isDark(resourcesProvider));
    }

    public static Drawable icon(Theme.ResourcesProvider resourcesProvider) {
        if (isDark(resourcesProvider)) {
            if (darkIcon == null) {
                darkIcon = tinted(SupportAbuseBotRules.iconColor(true));
            }
            return darkIcon;
        }
        if (lightIcon == null) {
            lightIcon = tinted(SupportAbuseBotRules.iconColor(false));
        }
        return lightIcon;
    }

    private static Drawable tinted(int color) {
        final Drawable drawable = ContextCompat
            .getDrawable(ApplicationLoader.applicationContext, R.drawable.msg_report)
            .mutate();
        drawable.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        return drawable;
    }

    private static boolean isDark(Theme.ResourcesProvider resourcesProvider) {
        return resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark();
    }
}
