package northern.captain.starquake.hud;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import northern.captain.starquake.AppSettings;
import northern.captain.starquake.Assets;
import northern.captain.starquake.audio.SoundManager;

/**
 * Full-screen overlay for dragging D-pad and fire button to custom positions.
 * Shows start room terrain + draggable control previews + SAVE/CANCEL buttons.
 * Positions persisted as cm from edges for rotation-safe layout.
 */
public class DpadSetupOverlay {
    private static final int VIEWPORT_W = 256;
    private static final int VIEWPORT_H = 168;

    // UI button dimensions in game viewport
    private static final float BTN_W = 52;
    private static final float BTN_H = 14;
    private static final float BTN_MARGIN = 4;

    private static final Color BTN_COLOR = new Color(0.15f, 0.15f, 0.25f, 0.8f);
    private static final Color BTN_BORDER = new Color(0.4f, 0.4f, 0.4f, 1f);
    private static final Color CTRL_COLOR = new Color(1, 1, 1, 0.3f);
    private static final Color CTRL_DRAG_COLOR = new Color(1, 1, 0.5f, 0.4f);
    private static final float CORNER_RADIUS_FRAC = 0.15f;

    private final SpriteBatch batch = new SpriteBatch();
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final FitViewport gameViewport = new FitViewport(VIEWPORT_W, VIEWPORT_H);
    private final ScreenViewport screenViewport = new ScreenViewport();

    private final TextureRegion terrain;
    private final TextureRegion pixel;
    private final BitmapFont font;

    // Control positions in screen pixels
    private float dpadCX, dpadCY;
    private float actionCX, actionCY;

    // Control sizes from device metrics
    private float bs, spread, circleRadius, abSize;
    private float uPerCm;
    private float scrW, scrH;

    // Drag state
    private int dragTarget = -1; // -1=none, 0=dpad, 1=action
    private int dragPointer = -1;
    private final Vector2 tmpVec = new Vector2();

    private boolean done;

    public DpadSetupOverlay(Assets assets, TextureRegion terrain) {
        this.terrain = terrain;
        this.pixel = assets.whitePixel;
        this.font = assets.font;
        int w = Gdx.graphics.getWidth();
        int h = Gdx.graphics.getHeight();
        gameViewport.update(w, h, true);
        screenViewport.update(w, h, true);
        initMetrics();
    }

    private void initMetrics() {
        scrW = Gdx.graphics.getWidth();
        scrH = Gdx.graphics.getHeight();

        // Compute sizes same as TouchControls
        float scale = Math.max(1f, Gdx.graphics.getBackBufferScale());
        uPerCm = Math.max(20f, Math.min(200f, Gdx.graphics.getPpcX())) / scale;
        float tabletMinCm = 12f;
        boolean tablet = Math.min(scrW, scrH) / uPerCm >= tabletMinCm;
        float sizeScale = tablet ? 1.44f : 1.10f;
        bs = Math.min(1.0f * sizeScale * uPerCm, scrH / 5f);
        spread = 1.1f * sizeScale * uPerCm;
        circleRadius = 1.4f * sizeScale * uPerCm;
        abSize = bs * 1.4f;

        // Initialize from saved custom positions or defaults
        AppSettings s = AppSettings.get();
        if (s != null && s.hasCustomDpadPosition()) {
            dpadCX = s.isDpadAnchorRight() ? (scrW - s.getDpadEdgeXCm() * uPerCm) : (s.getDpadEdgeXCm() * uPerCm);
            dpadCY = s.getDpadEdgeYCm() * uPerCm;
            actionCX = s.isActionAnchorRight() ? (scrW - s.getActionEdgeXCm() * uPerCm) : (s.getActionEdgeXCm() * uPerCm);
            actionCY = s.getActionEdgeYCm() * uPerCm;
        } else {
            // Default positions (same as TouchControls defaults)
            float pad = 0.4f * uPerCm;
            boolean leftHanded = s != null && !s.isDpadRight();
            if (leftHanded) {
                dpadCX = pad + circleRadius;
                actionCX = scrW - pad - bs * 0.7f;
            } else {
                dpadCX = scrW - pad - circleRadius;
                actionCX = pad + bs * 0.7f;
            }
            float defaultY = tablet ? 2.5f * uPerCm : scrH * 0.28f;
            dpadCY = defaultY;
            actionCY = defaultY;
        }
    }

    public void resize(int w, int h) {
        screenViewport.update(w, h, true);
        gameViewport.update(w, h, true);
        // Re-derive pixel positions from saved cm if available, else scale proportionally
        float oldW = scrW, oldH = scrH;
        scrW = w;
        scrH = h;
        // Scale positions proportionally to new screen size
        dpadCX = dpadCX * w / oldW;
        dpadCY = dpadCY * h / oldH;
        actionCX = actionCX * w / oldW;
        actionCY = actionCY * h / oldH;
    }

    public void update(float delta) {
        // Release drag if pointer lifted
        if (dragPointer >= 0 && !Gdx.input.isTouched(dragPointer)) {
            dragTarget = -1;
            dragPointer = -1;
        }

        for (int pointer = 0; pointer < 5; pointer++) {
            if (!Gdx.input.isTouched(pointer)) continue;
            float tx = Gdx.input.getX(pointer);
            float ty = scrH - Gdx.input.getY(pointer);

            if (dragTarget >= 0 && pointer == dragPointer) {
                // Continue dragging
                if (dragTarget == 0) {
                    dpadCX = clampX(tx, circleRadius);
                    dpadCY = clampY(ty, circleRadius);
                    autoMirror(0);
                } else {
                    actionCX = clampX(tx, abSize / 2f);
                    actionCY = clampY(ty + abSize / 2f, abSize / 2f);
                    autoMirror(1);
                }
            } else if (dragTarget < 0 && Gdx.input.justTouched()) {
                // Check for button taps first (in game viewport)
                tmpVec.set(Gdx.input.getX(), Gdx.input.getY());
                gameViewport.unproject(tmpVec);
                if (hitSaveButton(tmpVec.x, tmpVec.y)) {
                    save();
                    return;
                }
                if (hitCancelButton(tmpVec.x, tmpVec.y)) {
                    done = true;
                    SoundManager.play(SoundManager.SoundType.UI_TEXT);
                    return;
                }

                // Check for drag start
                float dxD = tx - dpadCX, dyD = ty - dpadCY;
                float dxA = tx - actionCX, dyA = ty - actionCY;
                float distD = dxD * dxD + dyD * dyD;
                float distA = dxA * dxA + dyA * dyA;
                float dpadR2 = circleRadius * circleRadius * 1.5f;
                float actionR2 = abSize * abSize;
                if (distD < dpadR2 && (distD < distA || distA >= actionR2)) {
                    dragTarget = 0;
                    dragPointer = pointer;
                } else if (distA < actionR2) {
                    dragTarget = 1;
                    dragPointer = pointer;
                }
            }
        }
    }

    private float clampX(float x, float margin) {
        return Math.max(margin, Math.min(x, scrW - margin));
    }

    private float clampY(float y, float margin) {
        return Math.max(margin, Math.min(y, scrH - margin));
    }

    private void autoMirror(int dragged) {
        float midX = scrW / 2f;
        boolean dpadLeft = dpadCX < midX;
        boolean actionLeft = actionCX < midX;
        if (dpadLeft == actionLeft) {
            if (dragged == 0) {
                actionCX = scrW - actionCX;
            } else {
                dpadCX = scrW - dpadCX;
            }
        }
    }

    private boolean hitSaveButton(float vx, float vy) {
        float bx = VIEWPORT_W - BTN_W - BTN_MARGIN;
        float by = VIEWPORT_H - BTN_H - BTN_MARGIN;
        return vx >= bx && vx <= bx + BTN_W && vy >= by && vy <= by + BTN_H;
    }

    private boolean hitCancelButton(float vx, float vy) {
        float bx = BTN_MARGIN;
        float by = VIEWPORT_H - BTN_H - BTN_MARGIN;
        return vx >= bx && vx <= bx + BTN_W && vy >= by && vy <= by + BTN_H;
    }

    private void save() {
        SoundManager.play(SoundManager.SoundType.UI_TEXT);
        float midX = scrW / 2f;
        boolean dpadRight = dpadCX > midX;
        float dpadXCm = (dpadRight ? (scrW - dpadCX) : dpadCX) / uPerCm;
        float dpadYCm = dpadCY / uPerCm;
        boolean actionRight = actionCX > midX;
        float actionXCm = (actionRight ? (scrW - actionCX) : actionCX) / uPerCm;
        float actionYCm = actionCY / uPerCm;
        AppSettings.get().setCustomDpadPosition(dpadXCm, dpadYCm, dpadRight,
                actionXCm, actionYCm, actionRight);
        done = true;
    }

    public void render() {
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        // Pass 1: game viewport — terrain + text + buttons
        gameViewport.apply();
        batch.setProjectionMatrix(gameViewport.getCamera().combined);
        batch.begin();

        if (terrain != null) {
            batch.setColor(0.5f, 0.5f, 0.5f, 1f); // dim terrain
            batch.draw(terrain, 0, 0, 256, 144);
            batch.setColor(Color.WHITE);
        }

        // SAVE button (top-right)
        drawUIButton(VIEWPORT_W - BTN_W - BTN_MARGIN, VIEWPORT_H - BTN_H - BTN_MARGIN, "SAVE", Color.GREEN);
        // CANCEL button (top-left)
        drawUIButton(BTN_MARGIN, VIEWPORT_H - BTN_H - BTN_MARGIN, "CANCEL", Color.WHITE);

        // Instruction text (below buttons)
        font.setColor(Color.WHITE);
        drawCenteredText("DRAG CONTROLS", VIEWPORT_H - BTN_H - BTN_MARGIN - 8);
        font.setColor(Color.YELLOW);
        drawCenteredText("TAP SAVE WHEN DONE", VIEWPORT_H - BTN_H - BTN_MARGIN - 18);
        font.setColor(Color.WHITE);

        batch.end();

        // Pass 2: screen viewport — control previews
        screenViewport.apply();
        shapes.setProjectionMatrix(screenViewport.getCamera().combined);

        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);

        // D-pad preview (4 buttons in cross)
        Color dpadColor = dragTarget == 0 ? CTRL_DRAG_COLOR : CTRL_COLOR;
        drawControlButton(shapes, dpadCX - bs / 2, dpadCY + spread - bs / 2, bs, bs, dpadColor);
        drawControlButton(shapes, dpadCX - bs / 2, dpadCY - spread - bs / 2, bs, bs, dpadColor);
        drawControlButton(shapes, dpadCX - spread - bs / 2, dpadCY - bs / 2, bs, bs, dpadColor);
        drawControlButton(shapes, dpadCX + spread - bs / 2, dpadCY - bs / 2, bs, bs, dpadColor);

        // Action button preview
        Color actionColor = dragTarget == 1 ? CTRL_DRAG_COLOR : CTRL_COLOR;
        drawControlButton(shapes, actionCX - abSize / 2, actionCY - abSize / 2, abSize, abSize, actionColor);

        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    private void drawCenteredText(String text, float y) {
        float textW = text.length() * 8;
        font.draw(batch, text, (VIEWPORT_W - textW) / 2f, y);
    }

    private void drawUIButton(float x, float y, String label, Color textColor) {
        batch.setColor(BTN_COLOR);
        batch.draw(pixel, x, y, BTN_W, BTN_H);
        // Border
        batch.setColor(BTN_BORDER);
        batch.draw(pixel, x, y, BTN_W, 1);
        batch.draw(pixel, x, y + BTN_H - 1, BTN_W, 1);
        batch.draw(pixel, x, y, 1, BTN_H);
        batch.draw(pixel, x + BTN_W - 1, y, 1, BTN_H);
        // Label
        font.setColor(textColor);
        float textW = label.length() * 8;
        font.draw(batch, label, x + (BTN_W - textW) / 2f, y + BTN_H - 3);
        font.setColor(Color.WHITE);
        batch.setColor(Color.WHITE);
    }

    private void drawControlButton(ShapeRenderer shapes, float x, float y, float w, float h, Color color) {
        shapes.setColor(color);
        float r = Math.min(w, h) * CORNER_RADIUS_FRAC;
        shapes.rect(x + r, y, w - 2 * r, h);
        shapes.rect(x, y + r, r, h - 2 * r);
        shapes.rect(x + w - r, y + r, r, h - 2 * r);
        shapes.arc(x + r, y + r, r, 180, 90, 8);
        shapes.arc(x + w - r, y + r, r, 270, 90, 8);
        shapes.arc(x + r, y + h - r, r, 90, 90, 8);
        shapes.arc(x + w - r, y + h - r, r, 0, 90, 8);
    }

    public boolean isDone() {
        return done;
    }

    public void dispose() {
        batch.dispose();
        shapes.dispose();
    }
}
