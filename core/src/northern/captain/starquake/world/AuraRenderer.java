package northern.captain.starquake.world;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.ScreenViewport;

import northern.captain.starquake.Assets;

/** Draws mirrored, blurred room color into the side letterbox bars. */
public class AuraRenderer {
    private static final float ROOM_HEIGHT_FRAC = (float) Room.HEIGHT / (Room.HEIGHT + 24f);
    private static final float INTENSITY = 0.55f;

    private final Assets assets;
    private final ScreenViewport screenViewport = new ScreenViewport();
    private final SpriteBatch batch = new SpriteBatch();
    private final ShaderProgram shader;

    public AuraRenderer(Assets assets) {
        this.assets = assets;
        ShaderProgram.pedantic = false;
        shader = new ShaderProgram(
                Gdx.files.internal("shaders/palette.vert"),
                Gdx.files.internal("shaders/aura.frag"));
        if (!shader.isCompiled()) {
            Gdx.app.error("AuraRenderer", "Shader error:\n" + shader.getLog());
        }
    }

    public void resize(int width, int height) {
        screenViewport.update(width, height, true);
    }

    public void render(TextureRegion roomTerrain, FitViewport gameViewport) {
        render(roomTerrain, gameViewport, 1f);
    }

    public void render(TextureRegion roomTerrain, FitViewport gameViewport, float alpha) {
        int screenW = Gdx.graphics.getWidth();
        int screenH = Gdx.graphics.getHeight();
        float gameX = gameViewport.getScreenX();
        float gameY = gameViewport.getScreenY();
        float gameW = gameViewport.getScreenWidth();
        float gameH = gameViewport.getScreenHeight();
        if ((gameX <= 0 && gameX + gameW >= screenW) || alpha <= 0f) return;

        float backBufferScale = Math.max(1f, Gdx.graphics.getBackBufferScale());
        screenViewport.apply();
        batch.setProjectionMatrix(screenViewport.getCamera().combined);
        batch.setShader(shader);
        batch.begin();
        shader.setUniformf("u_screenSize", screenW * backBufferScale, screenH * backBufferScale);
        shader.setUniformf("u_gameRect",
                gameX * backBufferScale,
                gameY * backBufferScale,
                gameW * backBufferScale,
                gameH * backBufferScale);
        shader.setUniformf("u_roomHeightFrac", ROOM_HEIGHT_FRAC);
        shader.setUniformf("u_intensity", INTENSITY * alpha);
        batch.draw(roomTerrain, 0, 0, screenW, screenH);

        batch.end();
        batch.setShader(null);
    }

    public void dispose() {
        batch.dispose();
        shader.dispose();
    }
}
