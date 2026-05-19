package northern.captain.starquake.input;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.controllers.Controller;
import com.badlogic.gdx.controllers.ControllerAdapter;
import com.badlogic.gdx.controllers.ControllerMapping;
import com.badlogic.gdx.controllers.Controllers;

/**
 * Unified input manager — merges keyboard, game controller, and touch into
 * a single set of action flags. Event-driven: receives callbacks, sets state,
 * game logic reads state each frame.
 *
 * Call {@link #update()} at the END of each frame to clear justPressed flags.
 */
public class InputManager {

    public enum Action {
        LEFT, RIGHT, UP, DOWN, ACTION_A, ACTION_B
    }

    private static final int COUNT = Action.values().length;

    private final boolean[] pressed     = new boolean[COUNT];
    private final boolean[] justPressed = new boolean[COUNT];
    private final boolean[] touchPressed    = new boolean[COUNT];
    private final boolean[] keyboardPressed = new boolean[COUNT];
    private final boolean[] gamepadButtonPressed = new boolean[COUNT];
    private final boolean[] gamepadAxisPressed   = new boolean[COUNT];
    private boolean controllersConnected;

    // Analog direction from touch circle pad (0,0 = no input, normalized -1..1)
    private float analogX, analogY;
    private boolean analogActive;

    private final KeyboardListener keyboardListener = new KeyboardListener();
    private final GamepadListener  gamepadListener  = new GamepadListener();

    /** Returns the InputProcessor for keyboard events. Register via InputMultiplexer. */
    public InputAdapter getKeyboardListener() {
        return keyboardListener;
    }

    /** Returns the ControllerListener for gamepad events. */
    public ControllerAdapter getGamepadListener() {
        return gamepadListener;
    }

    /** Called by TouchControls when a touch zone is pressed/released. */
    public void setTouchState(Action action, boolean down) {
        setSourceState(touchPressed, action, down);
    }

    public boolean isPressed(Action action) {
        return pressed[action.ordinal()];
    }

    public boolean isJustPressed(Action action) {
        return justPressed[action.ordinal()];
    }

    /** Set analog direction from touch circle pad. Values are normalized -1..1. */
    public void setAnalog(float x, float y) {
        analogX = x;
        analogY = y;
        analogActive = (x != 0 || y != 0);
    }

    public float getAnalogX() { return analogX; }
    public float getAnalogY() { return analogY; }
    public boolean isAnalogActive() { return analogActive; }

    /** Call at end of each frame to clear one-shot flags. */
    public void update() {
        for (int i = 0; i < COUNT; i++)
            justPressed[i] = false;
    }

    // --- internal: set/clear from events ---

    private void setSourceState(boolean[] source, Action action, boolean down) {
        int i = action.ordinal();
        if (source[i] == down) return;

        boolean wasPressed = pressed[i];
        source[i] = down;
        boolean nowPressed = touchPressed[i] || keyboardPressed[i]
                || gamepadButtonPressed[i] || gamepadAxisPressed[i];
        if (nowPressed && !wasPressed) justPressed[i] = true;
        pressed[i] = nowPressed;
    }

    private void pressKeyboard(Action action) {
        setSourceState(keyboardPressed, action, true);
    }

    private void releaseKeyboard(Action action) {
        setSourceState(keyboardPressed, action, false);
    }

    private void pressGamepadButton(Action action) {
        setSourceState(gamepadButtonPressed, action, true);
    }

    private void releaseGamepadButton(Action action) {
        setSourceState(gamepadButtonPressed, action, false);
    }

    private void setGamepadAxis(Action action, boolean down) {
        setSourceState(gamepadAxisPressed, action, down);
    }

    // ---- Keyboard ----

    private class KeyboardListener extends InputAdapter {
        @Override
        public boolean keyDown(int keycode) {
            Action a = mapKey(keycode);
            if (a != null) { pressKeyboard(a); return true; }
            return false;
        }

        @Override
        public boolean keyUp(int keycode) {
            Action a = mapKey(keycode);
            if (a != null) { releaseKeyboard(a); return true; }
            return false;
        }

        private Action mapKey(int keycode) {
            switch (keycode) {
                case Input.Keys.LEFT:  return Action.LEFT;
                case Input.Keys.RIGHT: return Action.RIGHT;
                case Input.Keys.UP:    return Action.UP;
                case Input.Keys.DOWN:  return Action.DOWN;
                case Input.Keys.SPACE:
                case Input.Keys.Z:     return Action.ACTION_A;
                case Input.Keys.X:
                case Input.Keys.ESCAPE:
                case Input.Keys.BACK:  return Action.ACTION_B;
                default: return null;
            }
        }
    }

    // ---- Game Controller ----

    private class GamepadListener extends ControllerAdapter {
        private static final float DEAD_ZONE = 0.4f;

        @Override
        public boolean buttonDown(Controller controller, int buttonIndex) {
            Action a = mapButton(controller, buttonIndex);
            if (a != null) { pressGamepadButton(a); return true; }
            return false;
        }

        @Override
        public boolean buttonUp(Controller controller, int buttonIndex) {
            Action a = mapButton(controller, buttonIndex);
            if (a != null) { releaseGamepadButton(a); return true; }
            return false;
        }

        @Override
        public boolean axisMoved(Controller controller, int axisIndex, float value) {
            ControllerMapping m = controller.getMapping();
            if (axisIndex == m.axisLeftX) {
                setGamepadAxis(Action.LEFT, value < -DEAD_ZONE);
                setGamepadAxis(Action.RIGHT, value > DEAD_ZONE);
                return true;
            }
            if (axisIndex == m.axisLeftY) {
                setGamepadAxis(Action.UP, value < -DEAD_ZONE);
                setGamepadAxis(Action.DOWN, value > DEAD_ZONE);
                return true;
            }
            return false;
        }

        private Action mapButton(Controller controller, int buttonIndex) {
            ControllerMapping m = controller.getMapping();
            if (buttonIndex == m.buttonDpadLeft)  return Action.LEFT;
            if (buttonIndex == m.buttonDpadRight) return Action.RIGHT;
            if (buttonIndex == m.buttonDpadUp)    return Action.UP;
            if (buttonIndex == m.buttonDpadDown)  return Action.DOWN;
            if (buttonIndex == m.buttonA)          return Action.ACTION_A;
            if (buttonIndex == m.buttonB)          return Action.ACTION_B;
            return null;
        }
    }

    /** Register this manager's gamepad listener with all connected controllers. */
    public void connectControllers() {
        if (controllersConnected) return;
        Controllers.addListener(gamepadListener);
        controllersConnected = true;
    }

    public void disconnectControllers() {
        if (!controllersConnected) return;
        Controllers.removeListener(gamepadListener);
        controllersConnected = false;
        clearSource(gamepadButtonPressed);
        clearSource(gamepadAxisPressed);
    }

    private void clearSource(boolean[] source) {
        for (int i = 0; i < COUNT; i++) {
            if (source[i]) setSourceState(source, Action.values()[i], false);
        }
    }
}
