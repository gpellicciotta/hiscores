package com.pellicciotta.hiscores.server;

/** The process entry point; see {@link Cli} for the actions. */
public final class App {
  private App() { }

  /**
   * Runs the command line and exits with its exit code.
   *
   * @param args the command-line arguments
   */
  public static void main(String[] args) {
    int exitCode = Cli.run(args, System.getenv(), System.out, System.err);
    if (exitCode != Cli.EXIT_OK) {
      System.exit(exitCode);
    }
  }
}
