package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.core.graphics.Insets;

import org.telegram.messenger.Utilities;
import org.telegram.messenger.supportmode.SupportListWidth;

public final class SupportListResizer {

    private static final int STRIP_WIDTH_DP = 20;

    private final View parent;
    private final int touchSlop;

    private boolean tracking;
    private boolean dragging;
    private int pointerId;
    private float downX;
    private float downY;
    private int startLeftWidth;

    public SupportListResizer(View parent) {
        this.parent = parent;
        touchSlop = ViewConfiguration.get(parent.getContext()).getScaledTouchSlop();
    }

    public boolean isTracking() {
        return tracking;
    }

    public boolean dispatch(MotionEvent event, boolean split, int leftWidth, Insets insets, Utilities.Callback<MotionEvent> children) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = false;
                pointerId = event.getPointerId(0);
                downX = event.getX();
                downY = event.getY();
                startLeftWidth = leftWidth;
                tracking = split
                    && Math.abs(downX - leftWidth) <= dp(STRIP_WIDTH_DP) / 2f
                    && SupportListWidth.isResizable(parent.getWidth(), insets.left, insets.right);
                return false;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (!dragging) {
                    tracking = false;
                }
                return dragging;
            case MotionEvent.ACTION_MOVE:
                final int index = event.findPointerIndex(pointerId);
                if (!tracking || index < 0) {
                    return dragging;
                }
                final float dx = event.getX(index) - downX;
                if (!dragging && !startDrag(dx, event.getY(index) - downY, event, children)) {
                    return false;
                }
                SupportListWidth.drag(Math.round(startLeftWidth + dx), parent.getWidth(), insets.left, insets.right);
                parent.requestLayout();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                final boolean wasDragging = dragging;
                tracking = false;
                dragging = false;
                if (wasDragging) {
                    SupportListWidth.save();
                }
                return wasDragging;
            default:
                return dragging;
        }
    }

    private boolean startDrag(float dx, float dy, MotionEvent event, Utilities.Callback<MotionEvent> children) {
        if (Math.abs(dy) > touchSlop && Math.abs(dy) >= Math.abs(dx)) {
            tracking = false;
            return false;
        }
        if (Math.abs(dx) <= touchSlop || Math.abs(dx) <= Math.abs(dy)) {
            return false;
        }
        dragging = true;
        final MotionEvent cancel = MotionEvent.obtain(event);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        children.run(cancel);
        cancel.recycle();
        return true;
    }
}
