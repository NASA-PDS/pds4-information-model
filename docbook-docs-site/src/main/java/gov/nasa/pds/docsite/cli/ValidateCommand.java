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
