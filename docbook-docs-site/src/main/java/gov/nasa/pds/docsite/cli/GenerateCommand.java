package gov.nasa.pds.docsite.cli;

import gov.nasa.pds.docsite.Generator;
import gov.nasa.pds.docsite.config.SiteConfig;
import gov.nasa.pds.docsite.core.Diagnostics;
import gov.nasa.pds.docsite.core.SiteException;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;

/** {@code docs-site generate}: builds the documentation site. */
@Command(
    mixinStandardHelpOptions = true,
    name = "generate", description = "Generate the documentation site.")
public final class GenerateCommand implements Callable<Integer> {

  @Mixin InputOptions options;

  @Option(
      names = {"-o", "--output"},
      description = "Output directory (overrides config).")
  Path output;

  @Option(
      names = {"--no-search"},
      description = "Do not build the search index.")
  boolean noSearch;

  @Option(
      names = {"--no-verify"},
      description = "Skip the internal link check after generation.")
  boolean noVerify;

  @Override
  public Integer call() {
    SiteConfig cfg = options.toConfig();
    if (output != null) {
      cfg.output = output;
    }
    if (noSearch) {
      cfg.search.enabled = false;
    }
    Diagnostics diag = new Diagnostics();
    Generator.Result result;
    try {
      result = new Generator(cfg).verifyLinks(!noVerify).generate(diag);
    } catch (SiteException e) {
      diag.print(System.out, options.verbose);
      throw e;
    }
    diag.print(System.out, options.verbose);
    System.out.printf(
        "Generated %d pages in %s (%.1f s): %d error(s), %d warning(s)%n",
        result.pages(),
        result.output(),
        result.millis() / 1000.0,
        diag.count(Diagnostics.Severity.ERROR),
        diag.count(Diagnostics.Severity.WARNING));
    return diag.hasErrors() ? DocsSiteCli.FAILED : DocsSiteCli.OK;
  }
}
