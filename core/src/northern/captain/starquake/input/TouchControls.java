package northern.captain.starquake.input;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import northern.captain.starquake.AppSettings;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.viewport.ScreenViewport;

/**
 * On-screen touch controls.
 *
 * Walk mode: 4 rounded rectangle buttons (D-pad cross) + 1 action button.
 * Fly mode:  circular analog pad (360° direction) + 1 action button.
 */
public class TouchControls {
    // Sized in real-world centimetres so touch targets are ergonomically equal
    // across phones and tablets regardless of pixel density.
    private static final float BUTTON_CM = 1.0f;  // tap target (~10mm), scaled per-device
    private static final float PADDING_CM = 0.4f;
    private static final float DPAD_SPREAD_CM = 1.1f;  // D-pad button center-to-center (one button size)
    private static final float CIRCLE_RADIUS_CM = 1.4f;
    private static final float PHONE_SCALE = 1.10f;  // iPhone controls: +10%
    private static final float TABLET_SCALE = 1.44f; // iPad controls:   +44% (two compounded 20% bumps)
    private static final float TABLET_MIN_SHORT_CM = 12f;  // tablet if short dim >= 12cm
    private static final float TABLET_BOTTOM_CM = 2.5f;  // D-pad center 2.5cm above bottom edge on tablets
    private static final Color BTN_COLOR = new Color(1, 1, 1, 0.18f);
    private static final Color BTN_PRESSED_COLOR = new Color(1, 1, 1, 0.28f);
    private static final Color CIRCLE_COLOR = new Color(1, 1, 1, 0.14f);
    private static final Color CIRCLE_ACTIVE_COLOR = new Color(1, 1, 1, 0.24f);
    private static final Color SHADOW_COLOR = new Color(0, 0, 0, 0.26f);
    private static final Color SHADOW_PRESSED_COLOR = new Color(0, 0, 0, 0.34f);
    private static final float SHADOW_PAD_FRAC = 0.08f;
    /** iOS renders on top of the aura effect which makes the overlay read
     *  heavier than on Android; fade controls 20% more transparent there. */
    private static final float IOS_ALPHA_FACTOR = 0.80f;

    private static final float DEAD_ZONE = 0.15f;
    private static final float CORNER_RADIUS_FRAC = 0.15f; // rounded corner as fraction of button size

    private final InputManager inputManager;
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final ScreenViewport viewport = new ScreenViewport();
    private boolean leftHanded;
    private final float alphaFactor = Gdx.app.getType() == Application.ApplicationType.iOS
            ? IOS_ALPHA_FACTOR : 1f;
    private final Color tmpColor = new Color();

    // D-pad button zones (walk mode)
    private final Rectangle zoneUp    = new Rectangle();
    private final Rectangle zoneDown  = new Rectangle();
    private final Rectangle zoneLeft  = new Rectangle();
    private final Rectangle zoneRight = new Rectangle();

    // Circle pad (fly mode)
    private float circleCenterX, circleCenterY, circleRadius;
    private float circleInnerRadius;
    private int circlePointer = -1;
    private boolean walkMode = true;

    // Tracked pointer for D-pad left/right (walk mode) — keeps tracking after leaving button
    private int dpadPointer = -1;

    // D-pad center for layout
    private float dpadCenterX, dpadCenterY;

    // Promoted from layoutZones locals for external access
    private float actionCenterX, actionCenterY;
    private float bs, spread, uPerCm;
    private float screenW, screenH;

    // Single action button (zoneA = touch area, zoneADraw = visible button)
    private final Rectangle zoneA = new Rectangle();
    private final Rectangle zoneADraw = new Rectangle();

    public TouchControls(InputManager inputManager, boolean leftHanded) {
        this.inputManager = inputManager;
        this.leftHanded = leftHanded;
        layoutZones(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    public void setLeftHanded(boolean leftHanded) {
        this.leftHanded = leftHanded;
        layoutZones(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    public void resize(int screenWidth, int screenHeight) {
        viewport.update(screenWidth, screenHeight, true);
        layoutZones(screenWidth, screenHeight);
    }

    private void layoutZones(float w, float h) {
        screenW = w;
        screenH = h;

        // Gdx.graphics.getPpcX() reports pixels-per-cm, but on iOS the world
        // coordinates are logical points (pixels / pixelsPerPoint). Convert
        // to points-per-cm so the sizes below map to real centimetres on
        // both iOS and Android. backBufferScale is 1 on Android so the
        // calculation is cross-platform safe.
        float scale = Math.max(1f, Gdx.graphics.getBackBufferScale());
        uPerCm = Math.max(20f, Math.min(200f, Gdx.graphics.getPpcX())) / scale;
        boolean tablet = Math.min(w, h) / uPerCm >= TABLET_MIN_SHORT_CM;
        float sizeScale = tablet ? TABLET_SCALE : PHONE_SCALE;
        bs = Math.min(BUTTON_CM * sizeScale * uPerCm, h / 5f);
        float pad = PADDING_CM * uPerCm;
        spread = DPAD_SPREAD_CM * sizeScale * uPerCm;

        // Circle pad (shared center with D-pad)
        circleRadius = CIRCLE_RADIUS_CM * sizeScale * uPerCm;
        circleInnerRadius = circleRadius * DEAD_ZONE;

        // Default positions
        if (leftHanded) {
            dpadCenterX = pad + circleRadius;
            actionCenterX = w - pad - bs * 0.7f;
        } else {
            dpadCenterX = w - pad - circleRadius;
            actionCenterX = pad + bs * 0.7f;
        }
        // On tablets anchor to a fixed physical distance from the bottom edge —
        // h*0.28 would place the D-pad too high on a tall tablet screen.
        dpadCenterY = tablet ? TABLET_BOTTOM_CM * uPerCm : h * 0.28f;
        actionCenterY = dpadCenterY;

        // Apply custom positions if set
        AppSettings s = AppSettings.get();
        if (s != null && s.hasCustomDpadPosition()) {
            dpadCenterX = s.isDpadAnchorRight() ? (w - s.getDpadEdgeXCm() * uPerCm) : (s.getDpadEdgeXCm() * uPerCm);
            dpadCenterY = s.getDpadEdgeYCm() * uPerCm;
            actionCenterX = s.isActionAnchorRight() ? (w - s.getActionEdgeXCm() * uPerCm) : (s.getActionEdgeXCm() * uPerCm);
            actionCenterY = s.getActionEdgeYCm() * uPerCm;
        }

        circleCenterX = dpadCenterX;
        circleCenterY = dpadCenterY;

        // D-pad: 4 buttons in cross arrangement; spread = center-to-center
        zoneUp.set(dpadCenterX - bs / 2, dpadCenterY + spread - bs / 2, bs, bs);
        zoneDown.set(dpadCenterX - bs / 2, dpadCenterY - spread - bs / 2, bs, bs);
        zoneLeft.set(dpadCenterX - spread - bs / 2, dpadCenterY - bs / 2, bs, bs);
        zoneRight.set(dpadCenterX + spread - bs / 2, dpadCenterY - bs / 2, bs, bs);

        // Single action button — bigger
        float abSize = bs * 1.4f;
        zoneADraw.set(actionCenterX - abSize / 2, actionCenterY - abSize / 2, abSize, abSize);
        // Touch area is 2x wider and 2x taller, centered on the same point
        zoneA.set(actionCenterX - abSize, actionCenterY - abSize, abSize * 2, abSize * 2);
    }

    // ---- Public getters for DpadSetupOverlay ----
    public float getButtonSize() { return bs; }
    public float getSpread() { return spread; }
    public float getCircleRadius() { return circleRadius; }
    public float getDpadCenterX() { return dpadCenterX; }
    public float getDpadCenterY() { return dpadCenterY; }
    public float getActionCenterX() { return actionCenterX; }
    public float getActionCenterY() { return actionCenterY; }
    public float getScreenWidth() { return screenW; }
    public float getScreenHeight() { return screenH; }
    public float getUnitsPerCm() { return uPerCm; }

    public void poll() {
        boolean a = false;
        float padX = 0, padY = 0;
        boolean padActive = false;

        boolean up = false, down = false, left = false, right = false;

        // Release tracked pointers if no longer touched
        if (circlePointer >= 0 && !Gdx.input.isTouched(circlePointer)) circlePointer = -1;
        if (dpadPointer >= 0 && !Gdx.input.isTouched(dpadPointer)) dpadPointer = -1;

        for (int pointer = 0; pointer < 5; pointer++) {
            if (!Gdx.input.isTouched(pointer)) continue;
            float tx = Gdx.input.getX(pointer);
            float ty = Gdx.graphics.getHeight() - Gdx.input.getY(pointer);

            if (!walkMode) {
                // Fly mode: circle pad with pointer tracking
                if (pointer == circlePointer) {
                    // Already tracking this pointer — follow it anywhere
                    float dx = tx - circleCenterX;
                    float dy = ty - circleCenterY;
                    float dist = (float) Math.sqrt(dx * dx + dy * dy);
                    if (dist > circleInnerRadius) {
                        float normDist = Math.min(dist / circleRadius, 1f);
                        padX = (dx / dist) * normDist;
                        padY = (dy / dist) * normDist;
                    }
                    padActive = true;
                } else if (circlePointer < 0 && !padActive) {
                    // New pointer — only acquire if inside circle
                    float dx = tx - circleCenterX;
                    float dy = ty - circleCenterY;
                    float dist = (float) Math.sqrt(dx * dx + dy * dy);
                    if (dist <= circleRadius * 1.3f) {
                        circlePointer = pointer;
                        if (dist > circleInnerRadius) {
                            float normDist = Math.min(dist / circleRadius, 1f);
                            padX = (dx / dist) * normDist;
                            padY = (dy / dist) * normDist;
                        }
                        padActive = true;
                    }
                }
            } else {
                // Walk mode: track pointer for left/right
                if (pointer == dpadPointer) {
                    // Already tracking — derive direction from offset to D-pad center
                    float dx = tx - dpadCenterX;
                    float dy = ty - dpadCenterY;
                    if (Math.abs(dx) > Math.abs(dy)) {
                        if (dx < 0) left = true; else right = true;
                    } else {
                        if (dy > 0) up = true; else down = true;
                    }
                } else if (dpadPointer < 0) {
                    // New pointer — acquire if inside any D-pad button
                    boolean inDpad = zoneUp.contains(tx, ty) || zoneDown.contains(tx, ty)
                            || zoneLeft.contains(tx, ty) || zoneRight.contains(tx, ty);
                    if (inDpad) {
                        dpadPointer = pointer;
                        if (zoneUp.contains(tx, ty))    up = true;
                        if (zoneDown.contains(tx, ty))  down = true;
                        if (zoneLeft.contains(tx, ty))  left = true;
                        if (zoneRight.contains(tx, ty)) right = true;
                    }
                }
            }

            if (zoneA.contains(tx, ty)) a = true;
        }

        // Set analog (fly mode only)
        inputManager.setAnalog(padX, padY);

        // Digital directions: from D-pad in walk mode, from analog thresholds in fly mode
        if (!walkMode) {
            left = padX < -0.3f;
            right = padX > 0.3f;
            up = padY > 0.3f;
            down = padY < -0.3f;
        }

        inputManager.setTouchState(InputManager.Action.LEFT, left);
        inputManager.setTouchState(InputManager.Action.RIGHT, right);
        inputManager.setTouchState(InputManager.Action.UP, up);
        inputManager.setTouchState(InputManager.Action.DOWN, down);
        inputManager.setTouchState(InputManager.Action.ACTION_A, a);
        inputManager.setTouchState(InputManager.Action.ACTION_B, false);
    }

    public void render() {
        viewport.apply();
        shapes.setProjectionMatrix(viewport.getCamera().combined);

        Gdx.gl.glEnable(Gdx.gl.GL_BLEND);
        Gdx.gl.glBlendFunc(Gdx.gl.GL_SRC_ALPHA, Gdx.gl.GL_ONE_MINUS_SRC_ALPHA);

        shapes.begin(ShapeRenderer.ShapeType.Filled);

        if (walkMode) {
            // D-pad: 4 rounded rect buttons
            drawRoundedButton(zoneUp,    InputManager.Action.UP);
            drawRoundedButton(zoneDown,  InputManager.Action.DOWN);
            drawRoundedButton(zoneLeft,  InputManager.Action.LEFT);
            drawRoundedButton(zoneRight, InputManager.Action.RIGHT);
        } else {
            // Fly mode: circle pad
            setShapeColor(SHADOW_COLOR);
            shapes.circle(circleCenterX, circleCenterY, circleRadius * (1f + SHADOW_PAD_FRAC), 32);
            setShapeColor(circlePointer >= 0 ? CIRCLE_ACTIVE_COLOR : CIRCLE_COLOR);
            shapes.circle(circleCenterX, circleCenterY, circleRadius, 32);
            setShapeColor(0, 0, 0, 0.3f);
            shapes.circle(circleCenterX, circleCenterY, circleInnerRadius, 16);

            if (circlePointer >= 0) {
                float ax = inputManager.getAnalogX();
                float ay = inputManager.getAnalogY();
                float dotX = circleCenterX + ax * circleRadius * 0.7f;
                float dotY = circleCenterY + ay * circleRadius * 0.7f;
                setShapeColor(1, 1, 1, 0.5f);
                shapes.circle(dotX, dotY, circleRadius * 0.12f, 12);
            }
        }

        // Action button (rounded) — draw at visible size, touch area is larger
        drawRoundedButton(zoneADraw, InputManager.Action.ACTION_A);

        shapes.end();
        Gdx.gl.glDisable(Gdx.gl.GL_BLEND);
    }

    private void drawRoundedButton(Rectangle zone, InputManager.Action action) {
        float pad = Math.min(zone.width, zone.height) * SHADOW_PAD_FRAC;
        setShapeColor(inputManager.isPressed(action) ? SHADOW_PRESSED_COLOR : SHADOW_COLOR);
        drawRoundedRect(zone.x - pad, zone.y - pad, zone.width + pad * 2f, zone.height + pad * 2f);
        setShapeColor(inputManager.isPressed(action) ? BTN_PRESSED_COLOR : BTN_COLOR);
        drawRoundedRect(zone.x, zone.y, zone.width, zone.height);
    }

    /** setColor with the per-platform alpha factor applied. */
    private void setShapeColor(Color c) {
        tmpColor.set(c.r, c.g, c.b, c.a * alphaFactor);
        shapes.setColor(tmpColor);
    }

    private void setShapeColor(float r, float g, float b, float a) {
        shapes.setColor(r, g, b, a * alphaFactor);
    }

    /** Draw a filled rounded rectangle using ShapeRenderer primitives. */
    private void drawRoundedRect(float x, float y, float w, float h) {
        float r = Math.min(w, h) * CORNER_RADIUS_FRAC;
        // Main body (3 non-overlapping rects)
        shapes.rect(x + r, y, w - 2 * r, h);
        shapes.rect(x, y + r, r, h - 2 * r);
        shapes.rect(x + w - r, y + r, r, h - 2 * r);
        // 4 corner arcs (quarter circles)
        shapes.arc(x + r, y + r, r, 180, 90, 8);         // bottom-left
        shapes.arc(x + w - r, y + r, r, 270, 90, 8);     // bottom-right
        shapes.arc(x + r, y + h - r, r, 90, 90, 8);      // top-left
        shapes.arc(x + w - r, y + h - r, r, 0, 90, 8);   // top-right
    }

    public void setWalkMode(boolean walkMode) {
        this.walkMode = walkMode;
    }

    public void dispose() {
        shapes.dispose();
    }
}
