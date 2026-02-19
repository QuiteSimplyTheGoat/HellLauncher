package com.lucasallegri.launcher;

import com.lucasallegri.launcher.settings.Settings;

import java.io.File;

public class LauncherGlobals {

  public static final String VERSION = "1.0.0";

  public static final String SHORTCUT_FILE_NAME = "Hell Launcher";

  public static final String GITHUB_API = "https://api.github.com/";
  public static final String GITHUB_AUTHOR = "lucasluqui";
  public static final String GITHUB_REPO = "HellLauncher";
  public static final String GITHUB_MAIN_BRANCH = "master";

  public static final String CDN_URL_V1 = "https://lucasallegri.b-cdn.net/helllauncher/v1/";
  public static final String LARGE_CDN_URL_V1 = "https://lucasallegri.b-cdn.net/helllauncher/v1/";
  public static final String JAVA_REDISTRIBUTABLES_URL = "https://lucasallegri.b-cdn.net/helllauncher/v2/java/windows/{version}/redist.zip";
  public static final String JAVA21_LIBS_BASE_URL = "https://raw.githubusercontent.com/The-File/SK-Fixed/main/Windows/";
  public static final String[] JAVA21_REQUIRED_FILES = {
      "code/jinput.jar",
      "native/OpenAL32.dll",
      "native/OpenAL64.dll",
      "native/jinput-dx8.dll",
      "native/jinput-dx8_64.dll",
      "native/jinput-raw.dll",
      "native/jinput-raw_64.dll",
  };
  public static final String DISCORD_URL = "https://discord.gg/RAf499a";
  public static final String GET_MODS_URL = "https://discord.gg/fAR8qtrat2";
  public static final String KOFI_URL = "https://ko-fi.com/lucasallegri";
  public static final String BUG_REPORT_URL = "https://github.com/lucasluqui/HellLauncher/issues";

  public static final String USER_DIR = System.getProperty("user.dir");

  public static String[] getGetdownArgs(boolean windows) {
    String javaPath = getPreferredJavaPath();
    String getdownJarPath = USER_DIR + File.separator + "getdown-pro.jar";
    if (windows) {
      return new String[]{
          javaPath,
          "-Dsun.java2d.d3d=false",
          "-Dcheck_unpacked=false",
          "-jar",
          getdownJarPath,
          ".",
          "client"
      };
    }
    return new String[]{
        javaPath,
        "-Dsun.java2d.d3d=false",
        "-Dcheck_unpacked=false",
        "-jar",
        "./getdown-pro.jar",
        ".",
        "client"
    };
  }

  private static String getPreferredJavaPath() {
    String javaVmPath = buildBundledJavaPath("java_vm");
    String bundledJavaPath = buildBundledJavaPath("java");
    File javaVm = new File(javaVmPath);
    File bundledJava = new File(bundledJavaPath);

    if (Settings.jvmPatched && javaVm.exists()) {
      return javaVmPath;
    }
    if (bundledJava.exists()) {
      return bundledJavaPath;
    }
    if (javaVm.exists()) {
      return javaVmPath;
    }
    return "java";
  }

  private static String buildBundledJavaPath(String runtimeDir) {
    String executableName = System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java";
    return USER_DIR + File.separator + runtimeDir + File.separator + "bin" + File.separator + executableName;
  }

}
