package gov.nasa.pds.docsite.cli;

import gov.nasa.pds.docsite.Generator;
import gov.nasa.pds.docsite.config.SiteConfig;
import gov.nasa.pds.docsite.core.Diagnostics;
import gov.nasa.pds.docsite.input.DocBookDocument;
import java.util.Map;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;

/** {@code docs-site validate}: checks a DocBook file without generating output. */
@Command(
    mixinStandardHelpOptions = true,
    name = "validate",
    description = "Check DocBook XML: well-formedness, links, IDs, resources and schema.")
public final class ValidateCommand implements Callable<Integer> {

  @Mixin InputOptions options;

  @Override
  public Integer call() {
    SiteConfig cfg = options.toConfig();
    Diagnostics diag = new Diagnostics();
    DocBookDocument doc = new Generator(cfg).validate(diag);
    if (cfg.validation.failOnWarnings && diag.count(Diagnostics.Severity.WARNING) > 0) {
      diag.error("STRICT", "Warnings present in strict mode", null);
    }
    diag.print(System.out, options.verbose);
    if (options.verbose) {
      System.out.println("Element counts:");
      for (Map.Entry<String, Integer> e : doc.elementCounts().entrySet()) {
        System.out.printf("  %-24s %8d%n", e.getKey(), e.getValue());
      }
    }
    System.out.printf(
        "%s: %d error(s), %d warning(s)%n",
        cfg.input,
        diag.count(Diagnostics.Severity.ERROR),
        diag.count(Diagnostics.Severity.WARNING));
    return diag.hasErrors() ? DocsSiteCli.FAILED : DocsSiteCli.OK;
  }
}
