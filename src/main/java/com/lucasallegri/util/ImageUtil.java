package com.lucasallegri.util;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import static com.lucasallegri.util.Log.log;

public class ImageUtil {
  private static final String PRIMARY_LAUNCHER_ICON_PATH = "/img/img.png";
  private static final double TASKBAR_ICON_SCALE_MULTIPLIER = 1.2d;
  private static final double SHORTCUT_ICON_SCALE_MULTIPLIER = 1.0d;
  private static final double TASKBAR_ICON_PADDING_RATIO = 0.02d;
  private static final double SHORTCUT_ICON_PADDING_RATIO = 0.04d;
  private static final int[] LAUNCHER_ICON_SIZES = {
      16, 32, 48, 64, 92, 128, 256, 512
  };
  private static final String[] LEGACY_LAUNCHER_ICON_PATHS = {
      "/img/icon-16.png",
      "/img/icon-32.png",
      "/img/icon-48.png",
      "/img/icon-64.png",
      "/img/icon-92.png",
      "/img/icon-128.png",
      "/img/icon-256.png",
      "/img/icon-512-hi.png"
  };
  private static List<Image> launcherIcons;

  public static Image getImageFromURL(String url, int width, int height) {

    Image image = null;

    try {
      URL _url = new URL(url);
      image = ImageIO.read(_url);
      image = image.getScaledInstance(width, height, Image.SCALE_SMOOTH);
    } catch (IOException e) {
      log.error(e);
    }

    return image;
  }

  /*
   * Based on Philipp Reichart's response
   * @ https://stackoverflow.com/questions/7603400/how-to-make-a-rounded-corner-image-in-java
   */
  public static Image addRoundedCorners(Image image, int radius) {

    int w = image.getWidth(null);
    int h = image.getHeight(null);
    BufferedImage output = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);

    Graphics2D g2 = output.createGraphics();

    // This is what we want, but it only does hard-clipping, i.e. aliasing
    // g2.setClip(new RoundRectangle2D ...)

    // so instead fake soft-clipping by first drawing the desired clip shape
    // in fully opaque white with antialiasing enabled...
    g2.setComposite(AlphaComposite.Src);
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setColor(Color.WHITE);
    g2.fill(new RoundRectangle2D.Float(0, 0, w, h, radius, radius));

    // ... then compositing the image on top,
    // using the white shape from above as alpha source
    g2.setComposite(AlphaComposite.SrcAtop);
    g2.drawImage(image, 0, 0, null);

    g2.dispose();

    return output;
  }

  public static BufferedImage loadImageWithinJar(String fileName) {

    BufferedImage buff;
    try (InputStream stream = ImageUtil.class.getResourceAsStream(fileName)) {
      if (stream == null) {
        return null;
      }
      buff = ImageIO.read(stream);
    } catch (IOException e) {
      log.error(e);
      return null;
    }
    return buff;
  }

  public static synchronized List<Image> loadLauncherIcons() {
    if (launcherIcons != null) {
      return launcherIcons;
    }

    List<Image> icons = new ArrayList<>();
    BufferedImage primaryImage = loadImageWithinJar(PRIMARY_LAUNCHER_ICON_PATH);
    if (primaryImage != null) {
      BufferedImage normalizedPrimary = normalizePrimaryIcon(primaryImage, TASKBAR_ICON_PADDING_RATIO);
      for (int size : LAUNCHER_ICON_SIZES) {
        BufferedImage resizedImage = resizeImage(normalizedPrimary, size, TASKBAR_ICON_SCALE_MULTIPLIER);
        if (resizedImage != null) {
          icons.add(resizedImage);
        }
      }
    }

    if (icons.isEmpty()) {
      for (String path : LEGACY_LAUNCHER_ICON_PATHS) {
        BufferedImage image = loadImageWithinJar(path);
        if (image != null) {
          icons.add(image);
        }
      }
    }

    if (icons.isEmpty()) {
      icons.add(createFallbackIcon(16));
      icons.add(createFallbackIcon(32));
      icons.add(createFallbackIcon(64));
      icons.add(createFallbackIcon(128));
    }

    launcherIcons = Collections.unmodifiableList(icons);
    return launcherIcons;
  }

  public static BufferedImage getLauncherShortcutIconImage() {
    BufferedImage primaryImage = loadImageWithinJar(PRIMARY_LAUNCHER_ICON_PATH);
    if (primaryImage != null) {
      return resizeImage(
          normalizePrimaryIcon(primaryImage, SHORTCUT_ICON_PADDING_RATIO),
          256,
          SHORTCUT_ICON_SCALE_MULTIPLIER
      );
    }

    BufferedImage icon256 = loadImageWithinJar("/img/icon-256.png");
    if (icon256 != null) {
      return icon256;
    }
    return loadImageWithinJar("/img/icon-128.png");
  }

  public static void applyLauncherWindowIcon(Window window) {
    List<Image> icons = loadLauncherIcons();
    if (icons.isEmpty()) {
      return;
    }
    Image primaryIcon = selectPrimaryIcon(icons);
    window.setIconImages(icons);
    if (window instanceof Frame) {
      ((Frame) window).setIconImage(primaryIcon);
    }
  }

  public static void applyTaskbarIconIfSupported() {
    try {
      Class<?> taskbarClass = Class.forName("java.awt.Taskbar");
      Method isTaskbarSupported = taskbarClass.getMethod("isTaskbarSupported");
      if (!Boolean.TRUE.equals(isTaskbarSupported.invoke(null))) {
        return;
      }

      Method getTaskbar = taskbarClass.getMethod("getTaskbar");
      Object taskbar = getTaskbar.invoke(null);
      Method setIconImage = taskbarClass.getMethod("setIconImage", Image.class);
      List<Image> icons = loadLauncherIcons();
      if (!icons.isEmpty()) {
        setIconImage.invoke(taskbar, selectPrimaryIcon(icons));
      }
    } catch (Throwable ignored) {
      // Java 8 or unsupported platform: no-op.
    }
  }

  private static Image selectPrimaryIcon(List<Image> icons) {
    return icons.stream()
        .max(Comparator.comparingInt(icon -> icon.getWidth(null) * icon.getHeight(null)))
        .orElse(icons.get(0));
  }

  private static BufferedImage createFallbackIcon(int size) {
    BufferedImage icon = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = icon.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setColor(new Color(35, 35, 35));
    g.fillRoundRect(0, 0, size, size, Math.max(4, size / 5), Math.max(4, size / 5));
    g.setColor(new Color(192, 32, 32));
    g.fillRoundRect(size / 8, size / 8, size * 3 / 4, size * 3 / 4, Math.max(4, size / 5), Math.max(4, size / 5));
    g.setColor(Color.WHITE);
    g.setFont(new Font("Dialog", Font.BOLD, Math.max(8, size / 3)));
    FontMetrics fm = g.getFontMetrics();
    String text = "H";
    int x = (size - fm.stringWidth(text)) / 2;
    int y = (size + fm.getAscent() - fm.getDescent()) / 2;
    g.drawString(text, x, y);
    g.dispose();
    return icon;
  }

  private static BufferedImage resizeImage(BufferedImage source, int size, double scaleMultiplier) {
    if (source == null) {
      return null;
    }
    BufferedImage resized = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = resized.createGraphics();
    try {
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setComposite(AlphaComposite.Clear);
      g.fillRect(0, 0, size, size);
      g.setComposite(AlphaComposite.SrcOver);

      double scale = Math.min((double) size / source.getWidth(), (double) size / source.getHeight());
      scale *= Math.max(0.01d, scaleMultiplier);
      int drawWidth = Math.max(1, (int) Math.round(source.getWidth() * scale));
      int drawHeight = Math.max(1, (int) Math.round(source.getHeight() * scale));
      int x = (size - drawWidth) / 2;
      int y = (size - drawHeight) / 2;
      g.drawImage(source, x, y, drawWidth, drawHeight, null);
    } finally {
      g.dispose();
    }
    return resized;
  }

  private static BufferedImage normalizePrimaryIcon(BufferedImage source, double paddingRatio) {
    BufferedImage trimmed = trimTransparentPadding(source);
    if (trimmed == null) {
      return source;
    }

    int longest = Math.max(trimmed.getWidth(), trimmed.getHeight());
    int padding = Math.max(1, (int) Math.round(longest * Math.max(0d, paddingRatio)));
    int canvasSize = longest + (padding * 2);
    BufferedImage normalized = new BufferedImage(canvasSize, canvasSize, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = normalized.createGraphics();
    try {
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      int x = (canvasSize - trimmed.getWidth()) / 2;
      int y = (canvasSize - trimmed.getHeight()) / 2;
      g.drawImage(trimmed, x, y, null);
    } finally {
      g.dispose();
    }
    return normalized;
  }

  private static BufferedImage trimTransparentPadding(BufferedImage source) {
    int width = source.getWidth();
    int height = source.getHeight();
    int minX = width;
    int minY = height;
    int maxX = -1;
    int maxY = -1;

    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        int alpha = (source.getRGB(x, y) >>> 24) & 0xFF;
        if (alpha > 10) {
          if (x < minX) minX = x;
          if (y < minY) minY = y;
          if (x > maxX) maxX = x;
          if (y > maxY) maxY = y;
        }
      }
    }

    if (maxX < minX || maxY < minY) {
      return source;
    }

    int croppedWidth = (maxX - minX) + 1;
    int croppedHeight = (maxY - minY) + 1;
    BufferedImage cropped = new BufferedImage(croppedWidth, croppedHeight, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = cropped.createGraphics();
    try {
      g.drawImage(source, 0, 0, croppedWidth, croppedHeight,
          minX, minY, maxX + 1, maxY + 1, null);
    } finally {
      g.dispose();
    }
    return cropped;
  }

  public static ImageIcon imageStreamToIcon(InputStream imageStream) {
    BufferedImage image = null;
    try {
      image = ImageIO.read(imageStream);
    } catch (IOException e) {
      log.error(e);
    }
    ImageIcon icon = new ImageIcon(image);
    return icon;
  }

}
