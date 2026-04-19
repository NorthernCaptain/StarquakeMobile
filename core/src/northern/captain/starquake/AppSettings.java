package northern.captain.starquake;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/**
 * Persistent app-level settings. Survives across games (never cleared by SaveManager).
 * Initialize once after libGDX is ready: AppSettings.init().
 */
public class AppSettings {
    private static AppSettings instance;

    private final Preferences prefs;

    private boolean musicEnabled;
    private boolean soundEnabled;
    private boolean dpadRight;

    // Custom D-pad/action button positions (cm from edges)
    private boolean customDpadPos;
    private float dpadEdgeXCm, dpadEdgeYCm;
    private boolean dpadAnchorRight;
    private float actionEdgeXCm, actionEdgeYCm;
    private boolean actionAnchorRight;

    public static void init() {
        instance = new AppSettings();
    }

    public static AppSettings get() {
        return instance;
    }

    private AppSettings() {
        prefs = Gdx.app.getPreferences("app_settings");
        musicEnabled = prefs.getBoolean("music", true);
        soundEnabled = prefs.getBoolean("sound", true);
        dpadRight = prefs.getBoolean("dpad_right", true);
        customDpadPos = prefs.getBoolean("custom_dpad_pos", false);
        dpadEdgeXCm = prefs.getFloat("dpad_edge_x_cm", 0);
        dpadEdgeYCm = prefs.getFloat("dpad_edge_y_cm", 0);
        dpadAnchorRight = prefs.getBoolean("dpad_anchor_right", true);
        actionEdgeXCm = prefs.getFloat("action_edge_x_cm", 0);
        actionEdgeYCm = prefs.getFloat("action_edge_y_cm", 0);
        actionAnchorRight = prefs.getBoolean("action_anchor_right", false);
    }

    public boolean isMusicEnabled() { return musicEnabled; }
    public boolean isSoundEnabled() { return soundEnabled; }
    public boolean isDpadRight() { return dpadRight; }

    public boolean hasCustomDpadPosition() { return customDpadPos; }
    public float getDpadEdgeXCm() { return dpadEdgeXCm; }
    public float getDpadEdgeYCm() { return dpadEdgeYCm; }
    public boolean isDpadAnchorRight() { return dpadAnchorRight; }
    public float getActionEdgeXCm() { return actionEdgeXCm; }
    public float getActionEdgeYCm() { return actionEdgeYCm; }
    public boolean isActionAnchorRight() { return actionAnchorRight; }

    public void setMusicEnabled(boolean enabled) {
        musicEnabled = enabled;
        prefs.putBoolean("music", enabled);
        prefs.flush();
    }

    public void setSoundEnabled(boolean enabled) {
        soundEnabled = enabled;
        prefs.putBoolean("sound", enabled);
        prefs.flush();
    }

    public void setDpadRight(boolean right) {
        dpadRight = right;
        prefs.putBoolean("dpad_right", right);
        prefs.flush();
    }

    public void setCustomDpadPosition(float dpadXCm, float dpadYCm, boolean dpadRight,
                                       float actionXCm, float actionYCm, boolean actionRight) {
        customDpadPos = true;
        dpadEdgeXCm = dpadXCm;
        dpadEdgeYCm = dpadYCm;
        dpadAnchorRight = dpadRight;
        actionEdgeXCm = actionXCm;
        actionEdgeYCm = actionYCm;
        actionAnchorRight = actionRight;
        prefs.putBoolean("custom_dpad_pos", true);
        prefs.putFloat("dpad_edge_x_cm", dpadXCm);
        prefs.putFloat("dpad_edge_y_cm", dpadYCm);
        prefs.putBoolean("dpad_anchor_right", dpadRight);
        prefs.putFloat("action_edge_x_cm", actionXCm);
        prefs.putFloat("action_edge_y_cm", actionYCm);
        prefs.putBoolean("action_anchor_right", actionRight);
        prefs.flush();
    }

    public void clearCustomDpadPosition() {
        customDpadPos = false;
        prefs.putBoolean("custom_dpad_pos", false);
        prefs.flush();
    }
}
