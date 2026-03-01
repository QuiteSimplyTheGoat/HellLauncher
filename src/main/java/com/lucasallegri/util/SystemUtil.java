package com.lucasallegri.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static com.lucasallegri.util.Log.log;

public class SystemUtil {

  private static final String OS = System.getProperty("os.name").toLowerCase();
  private static final String OS_ARCH = System.getProperty("os.arch", "").toLowerCase();

  public static boolean isWindows() {
    return OS.contains("win");
  }

  public static boolean isMac() {
    return OS.contains("mac");
  }

  public static boolean isUnix() {
    return (OS.contains("nix") || OS.contains("nux") || OS.contains("aix"));
  }

  public static boolean is64Bit() {
    boolean is64Bit;
    if (isWindows()) {
      is64Bit = (System.getenv("ProgramFiles(x86)") != null);
    } else {
      is64Bit = (System.getProperty("os.arch").indexOf("64") != -1);
    }
    return is64Bit;
  }

  public static boolean isARM() {
    return OS_ARCH.contains("arm") || OS_ARCH.contains("aarch64");
  }

  public static boolean isAppleSiliconHardware() {
    if (!isMac()) {
      return false;
    }
    if (OS_ARCH.contains("arm") || OS_ARCH.contains("aarch64")) {
      return true;
    }

    String sysctlArm64 = runCommand("sysctl", "-in", "hw.optional.arm64");
    if ("1".equals(sysctlArm64)) {
      return true;
    }

    String machine = runCommand("uname", "-m");
    return machine.contains("arm64") || machine.contains("aarch64");
  }

  @Deprecated
  public static boolean hasValidJavaHome() {
    return System.getProperty("java.home").contains("1.6") ||
            System.getProperty("java.home").contains("1.7") ||
            System.getProperty("java.home").contains("1.8");
  }

  private static String runCommand(String... command) {
    Process process = null;
    try {
      process = new ProcessBuilder(command).start();
      byte[] output = readAllBytes(process.getInputStream());
      process.waitFor();
      return new String(output, StandardCharsets.UTF_8).trim().toLowerCase();
    } catch (Exception e) {
      return "";
    } finally {
      if (process != null && process.isAlive()) {
        process.destroy();
      }
    }
  }

  private static byte[] readAllBytes(java.io.InputStream input) throws IOException {
    java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
    byte[] buffer = new byte[1024];
    int read;
    while ((read = input.read(buffer)) != -1) {
      output.write(buffer, 0, read);
    }
    return output.toByteArray();
  }

}
