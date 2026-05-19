package northern.captain.starquake.desktop;

import com.badlogic.gdx.Graphics.DisplayMode;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import northern.captain.starquake.StarquakeGame;

public class DesktopLauncher {
    public static void main(String[] arg) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Starquake");
        config.setFullscreenMode(findFullscreenMode());
        config.setResizable(true);
        new Lwjgl3Application(new StarquakeGame("1.0.1"), config);
    }

    private static DisplayMode findFullscreenMode() {
        for (DisplayMode mode : Lwjgl3ApplicationConfiguration.getDisplayModes()) {
            if (mode.width == 1920 && mode.height == 1080) {
                return mode;
            }
        }
        return Lwjgl3ApplicationConfiguration.getDisplayMode();
    }
}
