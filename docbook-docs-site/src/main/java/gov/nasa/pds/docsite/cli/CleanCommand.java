package gov.nasa.pds.docsite.cli;

import gov.nasa.pds.docsite.config.ConfigLoader;
import gov.nasa.pds.docsite.config.SiteConfig;
import gov.nasa.pds.docsite.core.OutputMarker;
import gov.nasa.pds.docsite.core.SiteException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 * {@code docs-site clean}: deletes a generated output directory. Refuses to delete any
 * directory that does not carry the generator's marker file, so a mistyped path cannot erase
 * unrelated data.
 */
@Command(
    mixinStandardHelpOptions = true,
    name = "clean", description = "Delete a generated output directory.")
public final class CleanCommand implements Callable<Integer> {

  @Option(
      names = {"-o", "--output"},
      description = "Output directory to delete (default: from config).")
  Path output;

  @Option(
      names = {"-c", "--config"},
      description = "Configuration file.")
  Path config;

  @Override
  public Integer call() throws IOException {
    SiteConfig cfg = config == null ? ConfigLoader.defaults() : ConfigLoader.load(config);
    Path target = output != null ? output : cfg.output;
    if (target == null) {
      throw new SiteException("No output directory given");
    }
    boolean deleted = OutputMarker.deleteGeneratedDirectory(target);
    System.out.println(deleted ? "Deleted " + target : "Nothing to delete at " + target);
    return DocsSiteCli.OK;
  }
}
