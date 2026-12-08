package com.pellicciotta.hiscores.server;

/**
 * Name, version, and copyright of the server, read from the jar manifest that Gradle stamps from
 * {@code gradle.properties}, so no second copy of the version exists.
 */
public final class Info {
  /** The product name shown by {@code version} and {@code help}. */
  public static final String NAME = "Hiscores";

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
