package com.lucasallegri.util;

import org.apache.commons.io.IOUtils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.ArrayList;

import static com.lucasallegri.util.Log.log;

public class ProcessUtil {

  public static void run(String[] command, boolean keepAlive) {
    Process process = null;
    try {
      process = Runtime.getRuntime().exec(command);
    } catch (IOException e) {
      log.error(e);
    } finally {

      // No need to keep the process alive.
      if (process != null && !keepAlive) process.destroy();
    }
  }

  public static String[] runAndCapture(String[] command) {
    Process process = null;
    try {
      process = new ProcessBuilder(command).start();

      // Capture both streams and send them back. Ideally we'd only pass stdout but Java likes
      // sending important stuff through stderr like -version.
      String stdout = IOUtils.toString(process.getInputStream(), Charset.defaultCharset());
      String stderr = IOUtils.toString(process.getErrorStream(), Charset.defaultCharset());
      return new String[] {stdout, stderr};
    } catch (IOException e) {
      log.error(e);
    } finally {

      // No need to keep the process active.
      if(process != null) process.destroy();
    }
    return new String[1];
  }

  public static int runAndWait(String[] command, java.io.File workingDirectory) {
    Process process = null;
    try {
      ProcessBuilder pb = new ProcessBuilder(command);
      if (workingDirectory != null) {
        pb.directory(workingDirectory);
      }
      // Discard output to prevent deadlock when process generates lots of output
      // Java 8 compatible approach using null device
      java.io.File nullFile = new java.io.File(System.getProperty("os.name").startsWith("Windows") ? "NUL" : "/dev/null");
      pb.redirectOutput(nullFile);
      pb.redirectError(nullFile);
      process = pb.start();

      // Wait for the process to complete
      int exitCode = process.waitFor();
      return exitCode;
    } catch (IOException e) {
      log.error("Failed to execute command", e);
      return -1;
    } catch (InterruptedException e) {
      log.error("Process execution interrupted", e);
      Thread.currentThread().interrupt();
      return -1;
    } finally {
      if(process != null && process.isAlive()) {
        process.destroy();
      }
    }
  }

}
