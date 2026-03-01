package com.lucasallegri.launcher;

import com.lucasallegri.dialog.DialogWarning;
import com.lucasallegri.launcher.mods.ModListGUI;
import com.lucasallegri.launcher.mods.ModLoader;
import com.lucasallegri.launcher.settings.Settings;
import com.lucasallegri.launcher.settings.SettingsGUI;
import com.lucasallegri.launcher.settings.SettingsProperties;
import com.lucasallegri.util.*;
import jiconfont.icons.font_awesome.FontAwesome;
import jiconfont.swing.IconFontSwing;
import mdlaf.MaterialLookAndFeel;
import mdlaf.themes.JMarsDarkTheme;
import mdlaf.themes.MaterialLiteTheme;
import net.sf.image4j.codec.ico.ICOEncoder;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;
import java.util.zip.CRC32;

import static com.lucasallegri.launcher.Log.log;

public class LauncherApp {

  private String[] _args = null;
  protected static LauncherGUI lgui;
  protected static SettingsGUI sgui;
  protected static ModListGUI mgui;
  protected static JVMPatcher jvmPatcher;
  public static String projectXVersion = null;

  public static void main(String[] args) {

    LauncherApp app = new LauncherApp();
    app._args = args;

    if (app.requiresJVMPatch()) {
      jvmPatcher = app.composeJVMPatcher(app);
    } else {
      lgui = app.composeLauncherGUI(app);
      sgui = app.composeSettingsGUI(app);
      mgui = app.composeModListGUI(app);
    }

    app.postInitialization();
  }

  public LauncherApp () {
    setupFileLogging();
    logVMInfo();
    checkStartLocation();
    setupHTTPSProtocol();
    SettingsProperties.setup();
    setupLauncherStyle();
    Locale.setup();
    Fonts.setup();
    ImageUtil.applyTaskbarIconIfSupported();
    try {
      ImageUtil.applyLauncherWindowIcon(JOptionPane.getRootFrame());
    } catch (Exception ignored) {}
    // Discord RPC removed
    checkDirectories();
    LauncherDigester.doDigest();
    if (SystemUtil.isWindows()) checkShortcut();
  }



  private LauncherGUI composeLauncherGUI(LauncherApp app) {
    EventQueue.invokeLater(() -> {
      try {
        lgui = new LauncherGUI(app);
        lgui.switchVisibility();
      } catch (Exception e) {
        log.error(e);
      }
    });
    return lgui;
  }

  private SettingsGUI composeSettingsGUI(LauncherApp app) {
    EventQueue.invokeLater(() -> {
      try {
        sgui = new SettingsGUI(app);
      } catch (Exception e) {
        log.error(e);
      }
    });
    return sgui;
  }

  private ModListGUI composeModListGUI(LauncherApp app) {
    EventQueue.invokeLater(() -> {
      try {
        mgui = new ModListGUI(app);
      } catch (Exception e) {
        log.error(e);
      }
    });
    return mgui;
  }

  private JVMPatcher composeJVMPatcher(LauncherApp app) {
    EventQueue.invokeLater(() -> {
      try {
        jvmPatcher = new JVMPatcher(app);
      } catch (Exception e) {
        log.error(e);
      }
    });
    return jvmPatcher;
  }

  private void checkDirectories() {
    // Stores /rsrc (.zip) mods.
    FileUtil.createDir("mods");

    // Stores /code (.jar) mods.
    FileUtil.createDir("code-mods");

    // Miscellaneous image assets for the launcher to use.
    FileUtil.createDir("KnightLauncher/images/");

    // External modules necessary for extra functionality (eg. RPC)
    FileUtil.createDir("KnightLauncher/modules/");
  }

  // Checking if we're being ran inside the game's directory, "getdown-pro.jar" should always be present if so.
  private void checkStartLocation() {
    if (!FileUtil.fileExists("./getdown-pro.jar")) {
      String pathWarning = "The .jar file appears to be placed in the wrong directory. " +
              "In some cases this is due to a false positive and can be ignored. Hell Launcher will attempt to launch normally."
              + System.lineSeparator() + "If this persists try using the Batch (HellLauncher_windows.bat) file for Windows " +
              "or the Shell (HellLauncher_mac_linux.sh) file for OSX/Linux.";
      if (SystemUtil.isWindows()) {
        pathWarning += System.lineSeparator() + "Additionally, we've detected the following Steam path: " + SteamUtil.getGamePathWindows();
      }
      log.warning(pathWarning);
      DialogWarning.push(pathWarning);
      //if (SystemUtil.isWindows()) DesktopUtil.openDir(SteamUtil.getGamePathWindows());
    }
  }

  // Create/update desktop shortcut icon metadata when enabled or already present.
  private void checkShortcut() {
    String desktopPath = DesktopUtil.getPathToDesktop();
    Set<String> candidateShortcutNames = new LinkedHashSet<>(Arrays.asList(
        LauncherGlobals.SHORTCUT_FILE_NAME,
        "Knight Launcher",
        "KnightLauncher",
        "Lite Launcher",
        "LiteLauncher",
        "Hell Launcher",
        "HellLauncher"
    ));

    Set<String> existingShortcutNames = new LinkedHashSet<>();
    for (String shortcutName : candidateShortcutNames) {
      String shortcutPath = desktopPath + "/" + shortcutName + ".lnk";
      if (FileUtil.fileExists(shortcutPath)) {
        existingShortcutNames.add(shortcutName);
      }
    }
    existingShortcutNames.addAll(findDesktopLauncherShortcutNames(desktopPath));

    if (!Settings.createShortcut && existingShortcutNames.isEmpty()) {
      return;
    }

    BufferedImage bimg = ImageUtil.getLauncherShortcutIconImage();
    String shortcutIconPath = LauncherGlobals.USER_DIR + "\\KnightLauncher\\images\\icon-128.ico";
    try {
      if (bimg != null) {
        String imageHash = computeImageCrc(bimg);
        File hashedIcon = new File(LauncherGlobals.USER_DIR + "/KnightLauncher/images/icon-" + imageHash + ".ico");
        ICOEncoder.write(bimg, hashedIcon);
        shortcutIconPath = hashedIcon.getAbsolutePath();
      }
    } catch (IOException e) {
      log.error(e);
    }

    Set<String> shortcutsToUpdate = new LinkedHashSet<>(existingShortcutNames);
    if (shortcutsToUpdate.isEmpty() && Settings.createShortcut) {
      shortcutsToUpdate.add(LauncherGlobals.SHORTCUT_FILE_NAME);
    }

    for (String shortcutName : shortcutsToUpdate) {
      DesktopUtil.createShellLink(System.getProperty("java.home") + "\\bin\\javaw.exe",
          "-jar \"" + LauncherGlobals.USER_DIR + "\\KnightLauncher.jar\"",
          LauncherGlobals.USER_DIR,
          shortcutIconPath,
          "Start HellLauncher",
          shortcutName
      );
    }
  }

  private Set<String> findDesktopLauncherShortcutNames(String desktopPath) {
    Set<String> names = new LinkedHashSet<>();
    File desktopDir = new File(desktopPath);
    if (!desktopDir.isDirectory()) {
      return names;
    }

    File[] links = desktopDir.listFiles((dir, name) -> name != null && name.toLowerCase().endsWith(".lnk"));
    if (links == null) {
      return names;
    }

    for (File link : links) {
      String fileName = link.getName();
      if (fileName.length() <= 4) {
        continue;
      }
      String baseName = fileName.substring(0, fileName.length() - 4);
      String lower = baseName.toLowerCase();
      if (lower.contains("launcher") || lower.contains("knight") || lower.contains("hell") || lower.contains("lite")) {
        names.add(baseName);
      }
    }
    return names;
  }

  private String computeImageCrc(BufferedImage image) {
    try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      ImageIO.write(image, "png", out);
      CRC32 crc32 = new CRC32();
      byte[] bytes = out.toByteArray();
      crc32.update(bytes, 0, bytes.length);
      return Long.toHexString(crc32.getValue());
    } catch (IOException e) {
      log.error(e);
      return "default";
    }
  }

  private void setupLauncherStyle() {
    IconFontSwing.register(FontAwesome.getIconFont());
    try {
      UIManager.setLookAndFeel(new MaterialLookAndFeel());

      if ("dark".equals(Settings.launcherStyle)) {
        MaterialLookAndFeel.changeTheme(new JMarsDarkTheme());
      } else {
        MaterialLookAndFeel.changeTheme(new MaterialLiteTheme());
      }
    } catch (UnsupportedLookAndFeelException e) {
      log.error(e);
    }
  }

  private void setupHTTPSProtocol() {
    System.setProperty("https.protocols", "TLSv1,TLSv1.1,TLSv1.2");
    System.setProperty("http.agent", "Mozilla/5.0");
    System.setProperty("https.agent", "Mozilla/5.0");
  }

  private void setupFileLogging() {
    File logFile = new File("helllauncher.log");
    File oldLogFile = new File("old-helllauncher.log");

    if (logFile.exists()) {
      logFile.renameTo(oldLogFile);
    }

    try {
      PrintStream printStream = new PrintStream(new BufferedOutputStream(Files.newOutputStream(logFile.toPath())), true);
      System.setOut(printStream);
      System.setErr(printStream);
    } catch (IOException e) {
      e.printStackTrace();
    }
  }

  private void logVMInfo() {
    log.info("------------ VM Info ------------");
    log.info("OS Name: " + System.getProperty("os.name"));
    log.info("OS Arch: " + System.getProperty("os.arch"));
    log.info("OS Vers: " + System.getProperty("os.version"));
    log.info("Java Home: " + System.getProperty("java.home"));
    log.info("Java Vers: " + System.getProperty("java.version"));
    log.info("User Name: " + System.getProperty("user.name"));
    log.info("User Home: " + System.getProperty("user.home"));
    log.info("Current Directory: " + System.getProperty("user.dir"));
    log.info("---------------------------------");
  }

  private boolean requiresJVMPatch() {

    // First of all see if we're being forced to patch.
    if(_args.length > 0 && _args[0].equals("forceJVMPatch")) return true;

    // You need a 64-bit system to begin with.
    if(!SystemUtil.is64Bit()) return false;

    // Currently Java VM patching is only supported on Windows systems.
    if(!SystemUtil.isWindows()) return false;

    // User explicitly selected default runtime mode (no code-mods).
    if (Settings.useDefaultRuntimeNoMods) return false;

    // Code-mod mode requires Java 21 runtime.
    int gameJavaVersion = JavaUtil.detectGameJavaVersion();
    if (gameJavaVersion > 0) {
      return gameJavaVersion != 21;
    }

    // If the game already ships a 64-bit runtime in ./java, no patching is required.
    if (JavaUtil.determineJVMArch(LauncherGlobals.USER_DIR + "\\java\\bin\\java.exe") == 64) {
      return false;
    }

    // Check if there's already a 64-bit Java VM patched by Hell Launcher.
    if (JavaUtil.determineJVMArch(LauncherGlobals.USER_DIR + "\\java_vm\\bin\\java.exe") == 64 ||
        Settings.jvmPatched) {
      Settings.jvmPatched = true;
      SettingsProperties.setValue("launcher.jvm_patched", "true");
      return false;
    }

    return true;
  }

  private void postInitialization() {
    ModLoader.checkInstalled();
    if (Settings.doRebuilds && ModLoader.rebuildRequired) ModLoader.startFileRebuild();
    if (Settings.useIngameRPC) Modules.setupIngameRPC();
    if (!FileUtil.fileExists(LauncherGlobals.USER_DIR + "\\KnightLauncher\\modules\\safeguard\\bundle.zip")) {
      ModLoader.extractSafeguard();
    }
    Modules.setupJarExe();

    // Discord RPC removed
    loadOnlineAssets();
  }

  private void loadOnlineAssets() {
    Thread onlineAssetsThread = new Thread(() -> {
      getProjectXVersion();

      int steamPlayers = SteamUtil.getCurrentPlayers("99900");
      if (LauncherGUI.playerCountLabel != null) {
        if (steamPlayers == 0) {
          LauncherGUI.playerCountLabel.setText(Locale.getValue("error.get_player_count"));
        } else {
          int approximateTotalPlayers = Math.round(steamPlayers * 1.6f);
          LauncherGUI.playerCountLabel.setText(Locale.getValue("m.player_count", new String[]{
              String.valueOf(approximateTotalPlayers), String.valueOf(steamPlayers)
          }));
        }
      }

      String tweets;
      tweets = INetUtil.getWebpageContent(LauncherGlobals.CDN_URL_V1 + "tweets.html");
      if (LauncherGUI.tweetsContainer != null) {
        if (tweets == null) {
          LauncherGUI.tweetsContainer.setText(Locale.getValue("error.tweets_retrieve"));
        } else {
          String styledTweets = tweets.replaceFirst("FONT_FAMILY", LauncherGUI.tweetsContainer.getFont().getFamily())
              .replaceFirst("COLOR", Settings.launcherStyle.equals("dark") ? "#ffffff" : "#000000");
          LauncherGUI.tweetsContainer.setContentType("text/html");
          LauncherGUI.tweetsContainer.setText(styledTweets);
        }
      }

      Image eventImage;
      String eventImageLang = Settings.lang.startsWith("es") ? "es" : "en";
      eventImage = ImageUtil.getImageFromURL(LauncherGlobals.CDN_URL_V1 + "event_" + eventImageLang + ".png", 525, 305);
      if (LauncherGUI.imageContainer != null) {
        if (eventImage == null) {
          LauncherGUI.imageContainer.setText(Locale.getValue("error.event_image_missing"));
        } else {
          eventImage = ImageUtil.addRoundedCorners(eventImage, 25);
          LauncherGUI.imageContainer.setText("");
          LauncherGUI.imageContainer.setIcon(new ImageIcon(eventImage));
        }
      }
    });
    onlineAssetsThread.start();
  }

  private void getProjectXVersion() {
    URL url = null;
    try {
      url = new URL(Settings.gameGetdownFullURL + "getdown.txt");
    } catch (MalformedURLException e) {
      log.error(e);
    }
    Properties prop = new Properties();
    try {
      prop.load(url.openStream());
    } catch (IOException e) {
      log.error(e);
    }

    LauncherApp.projectXVersion = prop.getProperty("version");
    log.info("Latest ProjectX version updated", "version", LauncherApp.projectXVersion);
  }

}
