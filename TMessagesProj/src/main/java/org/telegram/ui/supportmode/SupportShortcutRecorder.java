package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.DialogInterface;
import android.view.KeyEvent;

import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportKeyCombo;
import org.telegram.messenger.supportmode.SupportShortcutAction;
import org.telegram.messenger.supportmode.SupportShortcuts;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;

final class SupportShortcutRecorder {

    private final BaseFragment fragment;
    private final SupportShortcutAction action;
    private final int slot;
    private SupportKeyCombo pressed;
    private int pressedKeyCode;

    private SupportShortcutRecorder(BaseFragment fragment, SupportShortcutAction action, int slot) {
        this.fragment = fragment;
        this.action = action;
        this.slot = slot;
    }

    static void show(BaseFragment fragment, SupportShortcutAction action, int slot, boolean hasCombo) {
        final Activity activity = fragment.getParentActivity();
        if (activity == null) {
            return;
        }
        final SupportShortcutRecorder recorder = new SupportShortcutRecorder(fragment, action, slot);
        final AlertDialog.Builder builder = new AlertDialog.Builder(activity, fragment.getResourceProvider());
        builder.setTitle(SupportShortcutTexts.title(action));
        builder.setMessage(getString(R.string.SupportShortcutsPressKeys));
        builder.setNegativeButton(getString(R.string.Cancel), null);
        if (hasCombo) {
            builder.setNeutralButton(
                getString(R.string.SupportShortcutsRemoveAction),
                (dialog, which) -> recorder.assign(null)
            );
        }
        final AlertDialog dialog = builder.create();
        dialog.setOnKeyListener(recorder::onKey);
        fragment.showDialog(dialog);
        dialog.setCanceledOnTouchOutside(false);
        if (hasCombo) {
            dialog.makeRed(DialogInterface.BUTTON_NEUTRAL);
        }
    }

    private boolean onKey(DialogInterface dialog, int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            return false;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0 && pressed == null) {
            pressed = SupportKeyRouter.comboOf(event);
            pressedKeyCode = keyCode;
        } else if (event.getAction() == KeyEvent.ACTION_UP && pressed != null && keyCode == pressedKeyCode) {
            dialog.dismiss();
            recorded(pressed);
        }
        return true;
    }

    private SupportController support() {
        return SupportController.getInstance(fragment.getCurrentAccount());
    }

    private void assign(SupportKeyCombo combo) {
        final SupportController support = support();
        support.setShortcutOverrides(SupportShortcuts.assigning(support.shortcutOverrides(), combo, slot, action));
    }

    private void recorded(SupportKeyCombo combo) {
        final SupportShortcuts.Assignment assignment =
            SupportShortcuts.assignment(combo, action, support().shortcutOverrides());
        final String keys = SupportShortcutTexts.combo(combo);
        switch (assignment.kind) {
            case ASSIGNABLE:
                assign(combo);
                break;
            case NEEDS_MODIFIER:
                showMessage(formatString(R.string.SupportShortcutsNeedsModifier, keys));
                break;
            case RESERVED_BY_APP:
                showMessage(formatString(R.string.SupportShortcutsReservedByApp, keys));
                break;
            case USED_BY:
                if (assignment.usedBy != action) {
                    confirmMove(combo, keys, assignment.usedBy);
                }
                break;
        }
    }

    private void confirmMove(SupportKeyCombo combo, String keys, SupportShortcutAction other) {
        final Activity activity = fragment.getParentActivity();
        if (activity == null) {
            return;
        }
        final AlertDialog.Builder builder = new AlertDialog.Builder(activity, fragment.getResourceProvider());
        builder.setMessage(formatString(
            R.string.SupportShortcutsMoveText,
            keys,
            SupportShortcutTexts.title(other),
            SupportShortcutTexts.title(action)
        ));
        builder.setNegativeButton(getString(R.string.Cancel), null);
        builder.setPositiveButton(getString(R.string.SupportShortcutsMoveAction), (dialog, which) -> {
            final SupportController support = support();
            support.setShortcutOverrides(SupportShortcuts.assigning(
                SupportShortcuts.removing(support.shortcutOverrides(), combo, other),
                combo,
                slot,
                action
            ));
        });
        fragment.showDialog(builder.create());
    }

    private void showMessage(String text) {
        final Activity activity = fragment.getParentActivity();
        if (activity == null) {
            return;
        }
        final AlertDialog.Builder builder = new AlertDialog.Builder(activity, fragment.getResourceProvider());
        builder.setMessage(text);
        builder.setPositiveButton(getString(R.string.OK), null);
        fragment.showDialog(builder.create());
    }
}
