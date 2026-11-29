package org.telegram.ui.supportmode;

import android.view.MotionEvent;
import android.view.View;

public final class SupportTagsTouch {

    public interface Listener {
        void onPress(SupportTagsRow row, int pill, boolean longPress);
    }

    private final View view;
    private final Listener listener;
    private SupportTagsRow pressedRow;
    private int pressedPill = -1;
    private boolean longPressed;

    public SupportTagsTouch(View view, Listener listener) {
        this.view = view;
        this.listener = listener;
    }

    public boolean onTouch(MotionEvent event, float x, float y, SupportTagsRow textRow, SupportTagsRow captionRow) {
        final int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN) {
            reset();
            if (press(textRow, x, y) || press(captionRow, x, y)) {
                view.invalidate();
                return true;
            }
            return false;
        }
        if (pressedRow == null) {
            return false;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (pressedRow.pillAt(x, y) != pressedPill) {
                reset();
                view.invalidate();
                return false;
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP) {
            final SupportTagsRow row = pressedRow;
            final int pill = pressedPill;
            final boolean tap = !longPressed && row.pillAt(x, y) == pill;
            reset();
            view.invalidate();
            if (tap) {
                view.playSoundEffect(android.view.SoundEffectConstants.CLICK);
                listener.onPress(row, pill, false);
            }
            return true;
        }
        reset();
        view.invalidate();
        return false;
    }

    public boolean onLongPress() {
        if (pressedRow == null || longPressed || pressedRow.isToggle(pressedPill)) {
            return false;
        }
        longPressed = true;
        listener.onPress(pressedRow, pressedPill, true);
        return true;
    }

    public int pressedPill(SupportTagsRow row) {
        return row != null && row == pressedRow && !longPressed ? pressedPill : -1;
    }

    private boolean press(SupportTagsRow row, float x, float y) {
        if (row == null) {
            return false;
        }
        final int pill = row.pillAt(x, y);
        if (pill < 0) {
            return false;
        }
        pressedRow = row;
        pressedPill = pill;
        return true;
    }

    private void reset() {
        pressedRow = null;
        pressedPill = -1;
        longPressed = false;
    }
}
