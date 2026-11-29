package org.telegram.ui.supportmode;

import android.graphics.Paint;

import org.telegram.messenger.supportmode.SupportController;
import org.telegram.ui.ActionBar.Theme;

public final class SupportOpenRowPaint {

    private static final float TINT_ALPHA = 0.3f;

    private Paint paint;

    public Paint pick(int account, Theme.ResourcesProvider resourcesProvider) {
        final boolean dark = resourcesProvider != null
            ? resourcesProvider.isDark()
            : Theme.isCurrentThemeDark();
        if (!dark || !SupportController.getInstance(account).isActive()) {
            return Theme.dialogs_tabletSeletedPaint;
        }
        if (paint == null) {
            paint = new Paint();
        }
        final int accent =
            Theme.getColor(Theme.key_windowBackgroundWhiteBlueText4, resourcesProvider);
        paint.setColor(Theme.multAlpha(accent, TINT_ALPHA));
        return paint;
    }
}
