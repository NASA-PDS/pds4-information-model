// Copyright 2026, California Institute of Technology ("Caltech").
// U.S. Government sponsorship acknowledged.
//
// All rights reserved.
//
// Redistribution and use in source and binary forms, with or without
// modification, are permitted provided that the following conditions are met:
//
// * Redistributions of source code must retain the above copyright notice,
// this list of conditions and the following disclaimer.
// * Redistributions must reproduce the above copyright notice, this list of
// conditions and the following disclaimer in the documentation and/or other
// materials provided with the distribution.
// * Neither the name of Caltech nor its operating division, the Jet Propulsion
// Laboratory, nor the names of its contributors may be used to endorse or
// promote products derived from this software without specific prior written
// permission.
//
// THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
// AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
// IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
// ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE
// LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
// CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
// SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
// INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
// CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
// ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
// POSSIBILITY OF SUCH DAMAGE.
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
