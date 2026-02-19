package com.lucasallegri.launcher;

import com.lucasallegri.launcher.mods.ModLoader;
import com.lucasallegri.launcher.settings.GameSettings;
import com.lucasallegri.launcher.settings.Settings;
import com.lucasallegri.util.ProcessUtil;
import com.lucasallegri.util.SteamUtil;
import com.lucasallegri.util.SystemUtil;

import java.io.File;

import static com.lucasallegri.launcher.Log.log;

public class LauncherEventHandler {

  private static final String[] RPC_COMMAND_LINE = new String[] { ".\\KnightLauncher\\modules\\skdiscordrpc\\SK-DiscordRPC.exe" };

  public static void launchGameEvent() {
    launchGameEvent(false);
  }

  public static void launchGameEvent(boolean altLaunch) {

    Thread launchThread = new Thread(() -> {

      if (ModLoader.mountRequired) ModLoader.mount();
      GameSettings.load();

      boolean hasLocalGetdown = new File(LauncherGlobals.USER_DIR + File.separator + "getdown-pro.jar").exists();
      // Alt+Play always launches standalone for easier multi-client use.
      boolean steamMode = !altLaunch && Settings.gamePlatform != null && Settings.gamePlatform.startsWith("Steam");

      if (steamMode) {
        try {
          SteamUtil.startGameById(99900);
        } catch (Exception e) {
          log.error(e);
          if (hasLocalGetdown) {
            ProcessUtil.run(LauncherGlobals.getGetdownArgs(SystemUtil.isWindows()), true);
          }
        }
      } else {
        if (hasLocalGetdown) {
          ProcessUtil.run(LauncherGlobals.getGetdownArgs(SystemUtil.isWindows()), true);
        } else {
          log.error("Could not launch game: getdown-pro.jar is missing and Steam mode is disabled.");
        }

      }

      String effectivePlatform = steamMode ? "Steam" : "Standalone";
      log.info("Starting game", "platform", effectivePlatform, "alt_launch", altLaunch);

      // Discord RPC removed
      if (Settings.useIngameRPC) ProcessUtil.run(RPC_COMMAND_LINE, true);
      if (!Settings.keepOpen && !altLaunch) {
        LauncherGUI.launcherGUIFrame.dispose();
        System.exit(1);
      }

    });
    launchThread.start();

  }



}
