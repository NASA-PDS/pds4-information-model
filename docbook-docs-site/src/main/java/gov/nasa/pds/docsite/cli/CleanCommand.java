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
