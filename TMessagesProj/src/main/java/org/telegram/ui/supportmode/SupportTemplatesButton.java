package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.core.content.ContextCompat;

import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;

public final class SupportTemplatesButton extends View {

    private static final long DURATION_MS = 320;
    private static final int ICON_SIZE_DP = 24;
    private static final float HIDDEN_SCALE = 0.6f;
    private static final float TURN_DEGREES = 90;

    private final Drawable listIcon;
    private final Drawable closeIcon;
    private final AnimatedFloat closeProgress =
        new AnimatedFloat(this, 0, DURATION_MS, CubicBezierInterpolator.EASE_OUT_QUINT);
    private final AnimatedFloat shownProgress =
        new AnimatedFloat(this, 0, DURATION_MS, CubicBezierInterpolator.EASE_OUT_QUINT);

    private boolean open;
    private boolean shown;

    public SupportTemplatesButton(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        listIcon = icon(context, R.drawable.input_support_templates, resourcesProvider);
        closeIcon = icon(context, R.drawable.input_support_templates_close, resourcesProvider);
        ThemeBind.selectorBackground(
            this,
            Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, resourcesProvider)),
            null,
            ThemeBind.of(Theme.key_listSelector),
            resourcesProvider
        );
        setFocusable(true);
        updateDescription();
    }

    private static Drawable icon(
        Context context,
        int resource,
        Theme.ResourcesProvider resourcesProvider
    ) {
        final Drawable drawable = ContextCompat.getDrawable(context, resource).mutate();
        drawable.setColorFilter(new PorterDuffColorFilter(
            Theme.getColor(Theme.key_glass_defaultIcon, resourcesProvider),
            PorterDuff.Mode.SRC_IN
        ));
        return drawable;
    }

    public void setOpen(boolean open) {
        if (this.open == open) {
            return;
        }
        this.open = open;
        updateDescription();
        invalidate();
    }

    public void setShown(boolean shown) {
        if (this.shown == shown) {
            return;
        }
        this.shown = shown;
        setClickable(shown);
        setEnabled(shown);
        invalidate();
    }

    public boolean isActionable() {
        return shown && getVisibility() == VISIBLE && getAlpha() > 0;
    }

    public void follow(View source) {
        setScaleX(source.getScaleX());
        setScaleY(source.getScaleY());
        setAlpha(source.getAlpha());
        final int visibility = source.getVisibility() == VISIBLE ? VISIBLE : INVISIBLE;
        if (getVisibility() != GONE && getVisibility() != visibility) {
            setVisibility(visibility);
        }
    }

    private void updateDescription() {
        setContentDescription(getString(
            open ? R.string.SupportTemplatesClose : R.string.SupportTemplatesOpen
        ));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float visible = shownProgress.set(shown);
        if (visible <= 0) {
            return;
        }
        final float close = closeProgress.set(open);
        final float scale = grown(visible);
        draw(canvas, listIcon, (1 - close) * visible, scale * grown(1 - close), TURN_DEGREES * close);
        draw(canvas, closeIcon, close * visible, scale * grown(close), -TURN_DEGREES * (1 - close));
    }

    private static float grown(float progress) {
        return HIDDEN_SCALE + (1 - HIDDEN_SCALE) * progress;
    }

    private void draw(Canvas canvas, Drawable icon, float alpha, float scale, float degrees) {
        if (alpha <= 0) {
            return;
        }
        final int size = dp(ICON_SIZE_DP);
        final int left = (getWidth() - size) / 2;
        final int top = (getHeight() - size) / 2;
        canvas.save();
        canvas.rotate(degrees, getWidth() / 2f, getHeight() / 2f);
        canvas.scale(scale, scale, getWidth() / 2f, getHeight() / 2f);
        icon.setBounds(left, top, left + size, top + size);
        icon.setAlpha((int) (255 * alpha));
        icon.draw(canvas);
        canvas.restore();
    }
}
