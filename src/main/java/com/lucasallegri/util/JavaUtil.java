package com.lucasallegri.util;

import com.lucasallegri.launcher.LauncherGlobals;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Properties;

import static com.lucasallegri.launcher.settings.Log.log;

public class JavaUtil {

  public static int determineJVMArch(String path) {
    File javaFile = new File(path);
    if (!javaFile.exists()) {
      return 0;
    }
    String[] output = ProcessUtil.runAndCapture(new String[]{"cmd.exe", "/C", path, "-version"});

    // We got no output, so we can't do any checks.
    if(output[1].isEmpty()) return 0;

    // Matches a 64-bit '-version' output.
    if(output[1].contains("64-Bit Server VM")) return 64;

    // No results matched. We assume it's 32-bit.
    return 32;
  }

  public static String currentJVMData() {
    if(!FileUtil.fileExists(System.getProperty("user.dir") + "\\java_vm\\release")) {
      return "Unknown Java VM";
    }

    Properties releaseFile = new Properties();
    try {
      releaseFile.load(Files.newInputStream(new File(LauncherGlobals.USER_DIR + "\\java_vm\\release").toPath()));
    } catch (IOException e) {
      log.error(e);
    }

    String version = releaseFile.getProperty("JAVA_VERSION");
    String osArch = releaseFile.getProperty("OS_ARCH");

    return (version + ", " + osArch).replace("\"", "");
  }

  /**
   * Detects the actual Java version from the installed java_vm folder.
   * This auto-detection ensures that Settings.javaVersion always matches
   * the actual installed JVM, even if the user manually replaces java_vm.
   *
   * @return The detected major Java version (7, 8, or 21), or 7 as fallback
   */
  public static int detectInstalledJavaVersion() {
    File releaseFile = new File(LauncherGlobals.USER_DIR + "\\java_vm\\release");
    if (!releaseFile.exists()) {
      log.info("No java_vm/release file found, defaulting to Java 7");
      return 7; // Default
    }

    try {
      Properties props = new Properties();
      props.load(Files.newInputStream(releaseFile.toPath()));
      String version = props.getProperty("JAVA_VERSION", "").replace("\"", "");

      log.info("Detecting Java version from release file", "version", version);

      // Parse version string (e.g., "1.7.0_80", "1.8.0_202", "21.0.1")
      if (version.startsWith("1.7")) return 7;
      if (version.startsWith("1.8")) return 8;
      if (version.startsWith("21")) return 21;

      // Try parsing major version for Java 9+
      String[] parts = version.split("\\.");
      if (parts.length > 0) {
        try {
          int major = Integer.parseInt(parts[0]);
          if (major >= 21) return 21;
          if (major >= 9) return 8; // Treat Java 9-20 as Java 8 for mod loading purposes
          return major; // Return actual major version for 7-8
        } catch (NumberFormatException e) {
          log.warning("Failed to parse Java major version", "version", version);
        }
      }
    } catch (IOException e) {
      log.error("Failed to detect Java version from release file", e);
    }

    log.warning("Could not detect Java version, defaulting to 7");
    return 7; // Default fallback
  }

  /**
   * Detects the Java version that the game will actually use.
   * The vanilla game runtime in ./java has priority over patched ./java_vm.
   *
   * @return detected major Java version or 0 when unknown
   */
  public static int detectGameJavaVersion() {
    int version = detectVersionFromRelease(LauncherGlobals.USER_DIR + "\\java\\release");
    if (version > 0) {
      return version;
    }
    version = detectVersionFromRelease(LauncherGlobals.USER_DIR + "\\java_vm\\release");
    if (version > 0) {
      return version;
    }
    return 0;
  }

  private static int detectVersionFromRelease(String releasePath) {
    File releaseFile = new File(releasePath);
    if (!releaseFile.exists()) {
      return 0;
    }

    try {
      Properties props = new Properties();
      props.load(Files.newInputStream(releaseFile.toPath()));
      String version = props.getProperty("JAVA_VERSION", "").replace("\"", "");
      return parseJavaMajorVersion(version);
    } catch (IOException e) {
      log.error("Failed reading Java release file", "path", releasePath, e);
      return 0;
    }
  }

  private static int parseJavaMajorVersion(String version) {
    if (version == null || version.isEmpty()) {
      return 0;
    }
    if (version.startsWith("1.7")) return 7;
    if (version.startsWith("1.8")) return 8;

    String[] parts = version.split("\\.");
    if (parts.length == 0) {
      return 0;
    }
    try {
      return Integer.parseInt(parts[0]);
    } catch (NumberFormatException e) {
      return 0;
    }
  }
}
