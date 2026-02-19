package com.lucasallegri.launcher;

import com.lucasallegri.dialog.DialogError;
import com.lucasallegri.launcher.settings.Settings;
import com.lucasallegri.launcher.settings.SettingsProperties;
import com.lucasallegri.util.ColorUtil;
import com.lucasallegri.util.Compressor;
import com.lucasallegri.util.FileUtil;
import com.lucasallegri.util.ImageUtil;
import com.lucasallegri.util.ProcessUtil;
import org.apache.commons.io.FileUtils;

import javax.swing.*;
import java.awt.event.*;
import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.net.URL;

import static com.lucasallegri.launcher.Log.log;

public class JVMPatcher extends BaseGUI {

  private final LauncherApp app;
  public static JFrame jvmPatcherFrame;
  private static JLabel headerLabel;
  private static JLabel subHeaderLabel;
  private static JButton buttonAccept;
  private static JButton buttonDecline;
  private static JProgressBar jvmPatcherProgressBar;
  private static JLabel jvmPatcherState;
  private static JComboBox<String> javaVersionComboBox;
  private static int _downloadAttempts = 0;

  public JVMPatcher(LauncherApp app) {
    super();
    this.app = app;
    initialize();
  }

  @SuppressWarnings("static-access")
  public void switchVisibility() {
    this.jvmPatcherFrame.setVisible(!this.jvmPatcherFrame.isVisible());
  }

  private void initialize() {
    jvmPatcherFrame = new JFrame();
    jvmPatcherFrame.setVisible(false);
    jvmPatcherFrame.setTitle(Locale.getValue("t.jvm_patcher"));
    jvmPatcherFrame.setBounds(100, 100, 500, 250);
    jvmPatcherFrame.setResizable(false);
    jvmPatcherFrame.setUndecorated(true);
    ImageUtil.applyLauncherWindowIcon(jvmPatcherFrame);
    jvmPatcherFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
    jvmPatcherFrame.getContentPane().setLayout(null);

    headerLabel = new JLabel("Code-mod mode requires Java 21 runtime");
    headerLabel.setBounds(25, 30, 480, 37);
    headerLabel.setFont(Fonts.fontMed);
    headerLabel.setHorizontalAlignment(SwingConstants.LEFT);
    jvmPatcherFrame.getContentPane().add(headerLabel);

    subHeaderLabel = new JLabel("Choose Java 21 for code-mods, or launch default without code-mods");
    subHeaderLabel.setBounds(25, 55, 480, 37);
    subHeaderLabel.setFont(Fonts.fontReg);
    subHeaderLabel.setHorizontalAlignment(SwingConstants.LEFT);
    jvmPatcherFrame.getContentPane().add(subHeaderLabel);

    JLabel javaVersionSelectLabel = new JLabel("Java version to install:");
    javaVersionSelectLabel.setBounds(25, 115, 150, 37);
    javaVersionSelectLabel.setFont(Fonts.fontMed);
    javaVersionSelectLabel.setHorizontalAlignment(SwingConstants.LEFT);
    jvmPatcherFrame.getContentPane().add(javaVersionSelectLabel);

    javaVersionComboBox = new JComboBox<>();
    javaVersionComboBox.setBounds(175, 123, 250, 20);
    javaVersionComboBox.setFocusable(false);
    javaVersionComboBox.setFont(Fonts.fontReg);
    jvmPatcherFrame.add(javaVersionComboBox);

    javaVersionComboBox.addItem("Java 21 (Adoptium)");
    javaVersionComboBox.setSelectedIndex(0);

    jvmPatcherState = new JLabel("");
    jvmPatcherState.setBounds(26, 180, 450, 15);
    jvmPatcherState.setFont(Fonts.fontReg);
    jvmPatcherFrame.getContentPane().add(jvmPatcherState);

    jvmPatcherProgressBar = new JProgressBar();
    jvmPatcherProgressBar.setBounds(25, 204, 450, 5);
    jvmPatcherProgressBar.setVisible(false);
    jvmPatcherFrame.getContentPane().add(jvmPatcherProgressBar);

    buttonAccept = new JButton("Update to Java 21");
    buttonAccept.setFocusPainted(false);
    buttonAccept.setFocusable(false);
    buttonAccept.setFont(Fonts.fontMed);
    buttonAccept.setBounds(30, 200, 200, 23);
    jvmPatcherFrame.getContentPane().add(buttonAccept);
    buttonAccept.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent _action) {
        buttonAccept.setEnabled(false);
        buttonAccept.setVisible(false);
        buttonDecline.setEnabled(false);
        buttonDecline.setVisible(false);
        javaVersionSelectLabel.setVisible(false);
        javaVersionComboBox.setVisible(false);
        headerLabel.setText("This will take a few minutes...");
        subHeaderLabel.setText("Please do not close this window.");
        jvmPatcherProgressBar.setVisible(true);
        initPatcher();
      }
    });

    buttonDecline = new JButton("Use Default (No code-mods)");
    buttonDecline.setFocusPainted(false);
    buttonDecline.setFocusable(false);
    buttonDecline.setFont(Fonts.fontMed);
    buttonDecline.setBounds(245, 200, 225, 23);
    jvmPatcherFrame.getContentPane().add(buttonDecline);
    buttonDecline.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent _action) {
        cancelPatch();
      }
    });

    JPanel titleBar = new JPanel();
    titleBar.setBounds(0, 0, jvmPatcherFrame.getWidth(), 20);
    titleBar.setBackground(ColorUtil.getTitleBarColor());
    jvmPatcherFrame.getContentPane().add(titleBar);


    /*
     * Based on Paul Samsotha's reply @ StackOverflow
     * link: https://stackoverflow.com/questions/24476496/drag-and-resize-undecorated-jframe
     */
    titleBar.addMouseListener(new MouseAdapter() {
      public void mousePressed(MouseEvent me) {

        pX = me.getX();
        pY = me.getY();
      }
    });
    titleBar.addMouseListener(new MouseAdapter() {
      @Override
      public void mousePressed(MouseEvent me) {

        pX = me.getX();
        pY = me.getY();
      }

      @Override
      public void mouseDragged(MouseEvent me) {

        jvmPatcherFrame.setLocation(jvmPatcherFrame.getLocation().x + me.getX() - pX,
                jvmPatcherFrame.getLocation().y + me.getY() - pY);
      }
    });
    titleBar.addMouseMotionListener(new MouseMotionListener() {
      @Override
      public void mouseDragged(MouseEvent me) {

        jvmPatcherFrame.setLocation(jvmPatcherFrame.getLocation().x + me.getX() - pX,
                jvmPatcherFrame.getLocation().y + me.getY() - pY);
      }

      @Override
      public void mouseMoved(MouseEvent arg0) {
        // Auto-generated method stub
      }
    });
    titleBar.setLayout(null);

    JLabel windowTitle = new JLabel(Locale.getValue("t.jvm_patcher"));
    windowTitle.setFont(Fonts.fontMed);
    windowTitle.setBounds(10, 0, jvmPatcherFrame.getWidth() - 100, 20);
    titleBar.add(windowTitle);

    jvmPatcherFrame.setLocationRelativeTo(null);
    jvmPatcherFrame.setVisible(true);

  }

  private static void initPatcher() {
    Thread patchThread = new Thread(new Runnable() {
      public void run() {
        patch();
      }
    });
    patchThread.start();
  }

  private static void patch() {
    jvmPatcherProgressBar.setMaximum(4);
    jvmPatcherProgressBar.setValue(1);
    jvmPatcherState.setText(Locale.getValue("m.jvm_patcher_download", "74"));
    
    downloadPackagedJVM();
    if(_downloadAttempts > 3) {
      String downloadErrMsg = "The Java VM download couldn't be initiated after 3 attempts." +
              "Hell Launcher will boot without patching but be aware game performance might not be the best." +
              "You can manually restart this patcher heading to the 'Files' tab within launcher's settings.";
      DialogError.push(downloadErrMsg);
      log.error(downloadErrMsg);
      finish();
    }

    jvmPatcherProgressBar.setValue(2);
    jvmPatcherState.setText(Locale.getValue("m.jvm_patcher_delete"));
    try {
      if (!FileUtil.fileExists(LauncherGlobals.USER_DIR + "\\java_vm_unpatched")) {
        FileUtils.moveDirectory(new File(LauncherGlobals.USER_DIR + "\\java_vm"), new File(LauncherGlobals.USER_DIR + "\\java_vm_unpatched"));
      }
    } catch (IOException e) {
      log.error(e);
    }

    jvmPatcherProgressBar.setValue(3);
    jvmPatcherState.setText(Locale.getValue("m.jvm_patcher_extract"));
    Compressor.unzip(LauncherGlobals.USER_DIR + "\\jvm_pack.zip", LauncherGlobals.USER_DIR, false);
    new File(LauncherGlobals.USER_DIR + "\\jvm_pack.zip").delete();

    // Handle Adoptium zip structure which extracts to jdk-XX-jre folder.
    if (isJava21Selection(javaVersionComboBox.getSelectedIndex())) {
      try {
        File userDir = new File(LauncherGlobals.USER_DIR);
        File targetFolder = new File(LauncherGlobals.USER_DIR + "\\java_vm");

        // Delete java_vm if it exists (should have been moved to java_vm_unpatched earlier)
        if (targetFolder.exists()) {
          log.info("Deleting existing java_vm folder");
          FileUtils.deleteDirectory(targetFolder);
        }

        // Find the extracted JDK folder
        File[] files = userDir.listFiles(new FileFilter() {
          @Override
          public boolean accept(File file) {
            return file.isDirectory() && file.getName().startsWith("jdk-") && file.getName().contains("-jre");
          }
        });

        if (files != null && files.length > 0) {
          File adoptiumFolder = files[0];
          log.info("Found Adoptium folder", "name", adoptiumFolder.getName());

          // Use the same pattern as restoreBackupLibraries: moveDirectory to replace
          FileUtils.moveDirectory(adoptiumFolder, targetFolder);
          log.info("Successfully moved Adoptium folder to java_vm");
        } else {
          log.error("Could not find extracted Adoptium JDK folder");
          // Log available directories for debugging
          File[] allFiles = userDir.listFiles();
          if (allFiles != null) {
            log.info("Available directories in USER_DIR:");
            for (File f : allFiles) {
              if (f.isDirectory()) {
                log.info("  - " + f.getName());
              }
            }
          }
        }
      } catch (IOException e) {
        log.error("Failed to move Adoptium folder", e);
      }

      // Patch libraries for Java 21 compatibility
      jvmPatcherProgressBar.setMaximum(6);
      jvmPatcherProgressBar.setValue(4);
      jvmPatcherState.setText("Backing up existing libraries...");
      backupExistingLibraries();

      jvmPatcherProgressBar.setValue(5);
      jvmPatcherState.setText("Downloading Java 21 compatible libraries...");
      downloadJava21Libraries();


    }

    jvmPatcherProgressBar.setValue(isJava21Selection(javaVersionComboBox.getSelectedIndex()) ? 5 : 4);
    jvmPatcherState.setText(Locale.getValue("m.jvm_patcher_finish"));
    finish();
  }

  private static void downloadPackagedJVM() {
    String downloadUrl = "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jre/hotspot/normal/eclipse";

    boolean downloadCompleted = false;
    while(_downloadAttempts <= 3 && !downloadCompleted) {
      _downloadAttempts++;
      log.info("Downloading Java VM", "url", downloadUrl, "attempts", _downloadAttempts);
      try {
        FileUtils.copyURLToFile(
                new URL(downloadUrl),
                new File(LauncherGlobals.USER_DIR + "\\jvm_pack.zip"),
                30000,  // 30 second connection timeout for Adoptium API
                60000   // 60 second read timeout for larger downloads
        );
        downloadCompleted = true;
      } catch (IOException e) {
        // Just keep retrying.
        log.error(e);
      }
    }
  }

  private static void backupExistingLibraries() {
    log.info("Backing up existing libraries for Java 21 patch");
    try {
      // Backup code directory
      File codeBackup = new File(LauncherGlobals.USER_DIR + "\\code_backup");
      if (!codeBackup.exists()) {
        File codeDir = new File(LauncherGlobals.USER_DIR + "\\code");
        if (codeDir.exists()) {
          FileUtils.copyDirectory(codeDir, codeBackup);
          log.info("Backed up code directory");
        }
      }

      // Backup native directory
      File nativeBackup = new File(LauncherGlobals.USER_DIR + "\\native_backup");
      if (!nativeBackup.exists()) {
        File nativeDir = new File(LauncherGlobals.USER_DIR + "\\native");
        if (nativeDir.exists()) {
          FileUtils.copyDirectory(nativeDir, nativeBackup);
          log.info("Backed up native directory");
        }
      }
    } catch (IOException e) {
      log.error("Failed to backup libraries", e);
    }
  }

  private static void downloadJava21Libraries() {
    log.info("Downloading Java 21 compatible libraries");

    for (String filePath : LauncherGlobals.JAVA21_REQUIRED_FILES) {
      String downloadUrl = LauncherGlobals.JAVA21_LIBS_BASE_URL + filePath;
      String targetPath = LauncherGlobals.USER_DIR + "\\" + filePath.replace("/", "\\");

      log.info("Downloading Java 21 library", "file", filePath, "url", downloadUrl);

      int attempts = 0;
      boolean downloadCompleted = false;

      while (attempts < 3 && !downloadCompleted) {
        attempts++;
        try {
          FileUtils.copyURLToFile(
                  new URL(downloadUrl),
                  new File(targetPath),
                  15000,
                  30000
          );
          downloadCompleted = true;
          log.info("Successfully downloaded", "file", filePath);
        } catch (IOException e) {
          log.error("Failed to download file (attempt " + attempts + ")", "file", filePath, e);
          if (attempts >= 3) {
            log.error("Max download attempts reached for", "file", filePath);
          }
        }
      }
    }
  }



  private static void finish() {
    SettingsProperties.setValue("launcher.jvm_patched", "true");
    SettingsProperties.setValue("launcher.useDefaultRuntimeNoMods", "false");
    SettingsProperties.setValue("launcher.allowModding", "true");

    // Save the selected Java version
    int javaVersion = 21;
    SettingsProperties.setValue("launcher.java_version", String.valueOf(javaVersion));
    log.info("Saved Java version", "version", javaVersion);

    // Note: No need to delete getdown.txt - LauncherDigester will automatically update
    // the main class (ProjectXBootstrap vs ProjectXApp) on next launch based on the
    // new Java version saved above

    Modules.setupJarExe();
    ProcessUtil.run(new String[]{"java", "-jar", LauncherGlobals.USER_DIR + "\\KnightLauncher.jar"}, true);
    jvmPatcherFrame.dispose();
    System.exit(1);
  }

  private static void cancelPatch() {
    // User selected default runtime mode. Launch without code-mods.
    SettingsProperties.setValue("launcher.useDefaultRuntimeNoMods", "true");
    SettingsProperties.setValue("launcher.allowModding", "false");
    ProcessUtil.run(new String[]{"java", "-jar", LauncherGlobals.USER_DIR + "\\KnightLauncher.jar"}, true);
    jvmPatcherFrame.dispose();
    System.exit(1);
  }

  private static boolean isJava21Selection(int selectedIndex) {
    return selectedIndex == 0;
  }
}

