package org.telegram.messenger.supportmode;

public final class SupportDonePress {

    public enum Action {
        NONE,
        DONE,
        HOLD
    }

    private boolean pressed;

    public void down() {
        pressed = true;
    }

    public Action up() {
        return finish(Action.DONE);
    }

    public Action holdDue() {
        return finish(Action.HOLD);
    }

    public boolean cancel() {
        final boolean wasPressed = pressed;
        pressed = false;
        return wasPressed;
    }

    public boolean isPressed() {
        return pressed;
    }

    private Action finish(Action action) {
        if (!pressed) {
            return Action.NONE;
        }
        pressed = false;
        return action;
    }
}
