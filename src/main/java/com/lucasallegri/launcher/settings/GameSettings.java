package com.lucasallegri.launcher.settings;

import com.lucasallegri.launcher.LauncherGlobals;
import com.lucasallegri.launcher.Locale;
import com.lucasallegri.launcher.ProgressBar;
import com.lucasallegri.util.FileUtil;
import com.lucasallegri.util.ProcessUtil;

import java.io.*;
import java.nio.file.Files;
import java.util.Properties;

import static com.lucasallegri.launcher.settings.Log.log;

public class GameSettings {

  public static void load() {
    try {

      ProgressBar.startTask();
      ProgressBar.setBarMax(1);
      ProgressBar.setBarValue(0);
      ProgressBar.setState(Locale.getValue("m.apply"));

      /**
       * Back up the current extra.txt if there's no back up already.
       * This is useful if an user installs Hell Launcher and had already
       * made it's own extra.txt, this way it won't get deleted forever, just renamed.
       */
      if(!FileUtil.fileExists("old-extra.txt")) {
        FileUtil.rename(new File("extra.txt"), new File("old-extra.txt"));
      }

      PrintWriter writer = new PrintWriter("extra.txt", "UTF-8");

      // Add java agent for mod loading if running on Java 8+ and code-mod mode is enabled.
      if (Settings.javaVersion >= 8 && !Settings.useDefaultRuntimeNoMods) {
        String disabledMods = SettingsProperties.getValue("modloader.disabledMods");
        File coreJar = new File("code-mods/core.jar");
        if (coreJar.exists() && !containsMod(disabledMods, "core.jar")) {
          // Check if javaagent argument is not already present in additional args
          String additionalArgs = Settings.gameAdditionalArgs;
          if (additionalArgs == null || !additionalArgs.contains("-javaagent")) {
            StringBuilder agentArgs = new StringBuilder("-javaagent:./code-mods/core.jar=modsdir=./code-mods,silent=false");
            String disabledModsArg = buildDisabledModsArg(disabledMods);
            if (!disabledModsArg.isEmpty()) {
              agentArgs.append(",disabledmods=").append(disabledModsArg);
            }
            writer.println(agentArgs.toString());
          }
        } else if (containsMod(disabledMods, "core.jar")) {
          log.info("core.jar is disabled; skipping javaagent injection");
        }
      } else if (Settings.useDefaultRuntimeNoMods) {
        log.info("Default runtime mode selected; code-mod javaagent injection is disabled.");
      }

      // Add Java 21 --add-opens arguments if running on Java 21
      if (Settings.javaVersion == 21) {
        writer.println("-XX:+IgnoreUnrecognizedVMOptions");
        writer.println("-XX:+UnlockExperimentalVMOptions");
        writer.println("--add-opens=java.base/java.lang=ALL-UNNAMED");
        writer.println("--add-opens=java.base/java.util=ALL-UNNAMED");
        writer.println("--add-opens=java.base/java.net=ALL-UNNAMED");
        writer.println("--add-opens=java.base/sun.nio.ch=ALL-UNNAMED");
        writer.println("--add-opens=java.desktop/java.awt.event=ALL-UNNAMED");
        writer.println("--add-opens=java.desktop/sun.awt.image=ALL-UNNAMED");
        writer.println("--add-opens=java.desktop/java.awt=ALL-UNNAMED");
        writer.println("--add-opens=java.desktop/sun.awt=ALL-UNNAMED");
        writer.println("--add-opens=java.desktop/sun.swing=ALL-UNNAMED");
        writer.println("--add-opens=java.desktop/javax.swing=ALL-UNNAMED");
        writer.println("--add-opens=java.desktop/javax.swing.text.html=ALL-UNNAMED");
        writer.println("--add-opens=java.desktop/javax.swing.plaf.basic=ALL-UNNAMED");
        writer.println("--add-opens=java.desktop/sun.java2d=ALL-UNNAMED");
        writer.println("--add-opens=java.desktop/sun.awt.windows=ALL-UNNAMED");
        writer.println("--add-opens=java.desktop/sun.font=ALL-UNNAMED");
        writer.println("--add-opens=java.base/sun.net.www.protocol.file=ALL-UNNAMED");
        writer.println("--add-opens=java.base/sun.net.www.protocol.ftp=ALL-UNNAMED");
        writer.println("--add-opens=java.base/sun.net.www.protocol.http=ALL-UNNAMED");
        writer.println("--add-opens=java.base/sun.net.www.protocol.https=ALL-UNNAMED");
        writer.println("--add-opens=java.base/sun.net.www.protocol.jar=ALL-UNNAMED");
        writer.println("--add-opens=java.base/sun.net.www.protocol.jmod=ALL-UNNAMED");
        writer.println("--add-opens=java.base/sun.net.www.protocol.mailto=ALL-UNNAMED");
        writer.println("--add-opens=java.base/sun.net.www.protocol.jrt=ALL-UNNAMED");
        writer.println("--add-opens=java.base/jdk.internal.loader=ALL-UNNAMED");
        writer.println("--add-opens=java.base/java.security=ALL-UNNAMED");
      }

      if (Settings.gameUseStringDeduplication) writer.println("-XX:+UseStringDeduplication");
      if (Settings.gameDisableExplicitGC) writer.println("-XX:+DisableExplicitGC");

      if (Settings.gameUseCustomGC) {
        if (Settings.gameGarbageCollector.equals("ParallelOld")) {
          writer.println("-XX:+UseParallelGC");
          writer.println("-XX:+Use" + Settings.gameGarbageCollector + "GC");
        } else if (Settings.gameGarbageCollector.equals("ZGC") || Settings.gameGarbageCollector.equals("Shenandoah")) {
          // ZGC and Shenandoah use different flag format
          writer.println("-XX:+Use" + Settings.gameGarbageCollector);
        } else {
          writer.println("-XX:+Use" + Settings.gameGarbageCollector + "GC");
        }
      }

      if (Settings.gameUndecoratedWindow) writer.println("-Dorg.lwjgl.opengl.Window.undecorated=true");

      if (Settings.gameGarbageCollector.equals("G1") || Settings.gameGarbageCollector.equals("ZGC")) {
        writer.println("-Xms" + Settings.gameMemory + "M");
        writer.println("-Xmx" + Settings.gameMemory + "M");
      } else {
        writer.println("-Xms512M");
        writer.println("-Xmx" + Settings.gameMemory + "M");
      }

      writer.println(Settings.gameAdditionalArgs);
      writer.close();

      ProgressBar.setBarValue(1);
      ProgressBar.finishTask();
    } catch (FileNotFoundException | UnsupportedEncodingException e) {
      log.error(e);
    }
  }

  private static String buildDisabledModsArg(String disabledMods) {
    if (disabledMods == null || disabledMods.trim().isEmpty()) {
      return "";
    }

    StringBuilder builder = new StringBuilder();
    String[] mods = disabledMods.split(",");
    for (String mod : mods) {
      String normalized = mod == null ? "" : mod.trim();
      if (normalized.isEmpty()) {
        continue;
      }
      if (builder.length() > 0) {
        builder.append('|');
      }
      builder.append(normalized);
    }

    return builder.toString();
  }

  private static boolean containsMod(String disabledMods, String fileName) {
    if (disabledMods == null || disabledMods.trim().isEmpty()) {
      return false;
    }
    String[] mods = disabledMods.split(",");
    for (String mod : mods) {
      if (fileName.equalsIgnoreCase(mod.trim())) {
        return true;
      }
    }
    return false;
  }

  /**
   * @see com.lucasallegri.bootstrap.ProjectXBootstrap
   * @deprecated No longer use the way of modifying files.
   */
  @Deprecated
  private static void loadConnectionSettings() {
    try {
      FileUtil.extractFileWithinJar("/config/deployment.properties", LauncherGlobals.USER_DIR + "\\deployment.properties");
    } catch (IOException e) {
      log.error(e);
    }
    Properties properties = new Properties();
    try {
      properties.load(Files.newInputStream(new File(LauncherGlobals.USER_DIR + "\\deployment.properties").toPath()));
    } catch (IOException e) {
      log.error(e);
    }

    properties.setProperty("server_host", Settings.gameEndpoint);
    properties.setProperty("server_ports", String.valueOf(Settings.gamePort));
    properties.setProperty("datagram_ports", String.valueOf(Settings.gamePort));
    properties.setProperty("key.public", Settings.gamePublicKey);
    properties.setProperty("client_root_url", Settings.gameGetdownURL);

    try {
      properties.store(Files.newOutputStream(new File(LauncherGlobals.USER_DIR + "\\deployment.properties").toPath()), null);
    } catch (IOException e) {
      log.error(e);
    }

    String[] capture = ProcessUtil.runAndCapture(new String[]{"cmd.exe", "/C", LauncherGlobals.USER_DIR + "\\java_vm\\bin\\jar.exe", "uf", "code\\config.jar", "deployment.properties"});
    log.info("stdout", capture[0], "stderr", capture[1]);
    FileUtil.deleteFile(LauncherGlobals.USER_DIR + "\\deployment.properties");

  }

}
