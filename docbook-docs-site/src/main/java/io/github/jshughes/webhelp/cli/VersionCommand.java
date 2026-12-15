package io.github.jshughes.webhelp.cli;

import java.util.concurrent.Callable;
import net.sf.saxon.Version;
import picocli.CommandLine.Command;
import picocli.CommandLine.IVersionProvider;

/** {@code webhelp-classic version}: prints generator and component versions. */
@Command(
    mixinStandardHelpOptions = true,
    name = "version", description = "Show version information.")
public final class VersionCommand implements Callable<Integer> {

  /** Version of this generator, from the jar manifest (or "development" when unpackaged). */
  public static String generatorVersion() {
    String v = VersionCommand.class.getPackage().getImplementationVersion();
    return v == null ? "development" : v;
  }

  static String[] lines() {
    return new String[] {
      "webhelp-classic " + generatorVersion(),
      "  XSLT processor : " + Version.getProductTitle(),
      "  DocBook XSL    : 1.79.2 (bundled, unmodified)",
      "  Java runtime   : "
          + System.getProperty("java.vendor")
          + " "
          + System.getProperty("java.version")
    };
  }

  @Override
  public Integer call() {
    for (String line : lines()) {
      System.out.println(line);
    }
    return WebHelpClassic.OK;
  }

  /** Supplies {@code --version} output for the top-level command. */
  public static final class Provider implements IVersionProvider {
    @Override
    public String[] getVersion() {
      return lines();
    }
  }
}
