package com.pellicciotta.hiscores.server;

/**
 * Name, version, and copyright of the server, read from the jar manifest that Gradle stamps from
 * {@code gradle.properties}, so no second copy of the version exists.
 */
public final class Info {
  /** The product name shown by {@code version} and {@code help}. */
  public static final String NAME = "Hiscores";
  /** The one-line description that {@code GET /api/status} reports. */
  public static final String DESCRIPTION = "Top scores across games";

  private static final String UNKNOWN_BUILD_TIME = "unknown";
  private static final String FALLBACK_VERSION = "0.0.0+unknown";
  private static final String FALLBACK_COPYRIGHT = "Copyright (c) Giovanni Pellicciotta";

  private Info() { }

  /**
   * Returns the server version, such as {@code 0.1.0-pre+abc1234}.
   *
   * @return the manifest's {@code Implementation-Version}, or {@code 0.0.0+unknown} outside a jar
   */
  public static String version() {
    String version = Info.class.getPackage().getImplementationVersion();
    return (version == null || version.isBlank()) ? FALLBACK_VERSION : version;
  }

  /**
   * Returns when the server was built, taken from the time the jar file was last written.
   *
   * @return the UTC time with second precision, or {@code unknown} outside a jar
   */
  public static String buildTime() {
    try {
      java.security.CodeSource source = Info.class.getProtectionDomain().getCodeSource();
      if (source != null) {
        java.nio.file.Path location = java.nio.file.Path.of(source.getLocation().toURI());
        if (java.nio.file.Files.isRegularFile(location)) {
          return java.time.Instant.ofEpochSecond(java.nio.file.Files.getLastModifiedTime(location).toInstant()
              .getEpochSecond()).toString();
        }
      }
    }
    catch (java.io.IOException | java.net.URISyntaxException | RuntimeException e) {
      return UNKNOWN_BUILD_TIME;
    }
    return UNKNOWN_BUILD_TIME;
  }

  /**
   * Returns the copyright notice.
   *
   * @return {@code Copyright (c)} and the manifest's {@code Implementation-Vendor}, or the default notice outside a jar
   */
  public static String copyright() {
    String vendor = Info.class.getPackage().getImplementationVendor();
    return (vendor == null || vendor.isBlank()) ? FALLBACK_COPYRIGHT : "Copyright (c) " + vendor;
  }

  /**
   * Returns the one-line banner.
   *
   * @return {@code Hiscores v{version} - {copyright}}
   */
  public static String banner() {
    return NAME + " v" + version() + " - " + copyright();
  }
}
