package io.github.jshughes.webhelp.cli;

import io.github.jshughes.webhelp.Generator;
import io.github.jshughes.webhelp.config.WebHelpConfig;
import io.github.jshughes.webhelp.core.Diagnostics;
import io.github.jshughes.webhelp.input.DocBookDocument;
import java.util.Map;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;

/** {@code webhelp-classic validate}: checks a DocBook file without generating output. */
@Command(
    mixinStandardHelpOptions = true,
    name = "validate",
    description = "Check DocBook XML: well-formedness, links, IDs, resources and schema.")
public final class ValidateCommand implements Callable<Integer> {

  @Mixin InputOptions options;

  @Override
  public Integer call() {
    WebHelpConfig cfg = options.toConfig();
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
    return diag.hasErrors() ? WebHelpClassic.FAILED : WebHelpClassic.OK;
  }
}
