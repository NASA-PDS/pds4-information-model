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
package gov.nasa.pds.docsite.it;

import static org.assertj.core.api.Assertions.assertThat;

import gov.nasa.pds.docsite.Generator;
import gov.nasa.pds.docsite.config.ConfigLoader;
import gov.nasa.pds.docsite.config.SiteConfig;
import gov.nasa.pds.docsite.core.Diagnostics;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Validates generated HTML with the Nu Html Checker (vnu). Runs only when vnu is on the test
 * classpath: {@code mvn -Phtml-validate verify}. Errors fail the test; warnings are ignored.
 *
 * <p>Coverage, for each theme: every page of the synthetic book, and the PDS4 home page, all
 * chapter pages and every 25th section page.
 */
@Tag("integration")
class HtmlValidationIT {

  @TempDir Path tmp;

  static boolean vnuAvailable() {
    try {
      Class.forName("nu.validator.client.SimpleCommandLineValidator");
      return true;
    } catch (ClassNotFoundException e) {
      return false;
    }
  }

  @Test
  void generatedPagesAreValidHtml() throws Exception {
    Assumptions.assumeTrue(vnuAvailable(), "vnu not on classpath (use -Phtml-validate)");
    List<Path> pages = new ArrayList<>();

    // Both themes: the modern theme has its own page frame (header, side-pane tabs, toolbar).
    for (String theme : SiteConfig.Presentation.THEMES) {
      SiteConfig synth = ConfigLoader.load(Path.of("tests/fixtures/synthetic/site.yaml"));
      synth.output = tmp.resolve("synthetic-" + theme);
      synth.presentation.theme = theme;
      new Generator(synth).verifyLinks(false).generate(new Diagnostics());
      try (Stream<Path> s = Files.list(synth.output)) {
        s.filter(p -> p.toString().endsWith(".html")).forEach(pages::add);
      }

      // Always generate fresh output: validating a stale site would test an old build.
      Path pds = tmp.resolve("pds4-dd-" + theme);
      SiteConfig cfg = ConfigLoader.load(Path.of("config/site.yaml"));
      cfg.output = pds;
      cfg.presentation.theme = theme;
      new Generator(cfg).verifyLinks(false).generate(new Diagnostics());
      pages.add(pds.resolve("index.html"));
      try (Stream<Path> s = Files.list(pds)) {
        List<Path> all = s.filter(p -> p.getFileName().toString().matches("ch\\d+(s\\d+)?\\.html")).sorted().toList();
        for (int i = 0; i < all.size(); i++) {
          if (!all.get(i).getFileName().toString().contains("s") || i % 25 == 0) {
            pages.add(all.get(i));
          }
        }
      }
    }

    List<String> cmd = new ArrayList<>();
    cmd.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
    cmd.add("-cp");
    cmd.add(System.getProperty("java.class.path"));
    cmd.add("nu.validator.client.SimpleCommandLineValidator");
    cmd.add("--errors-only");
    cmd.add("--format");
    cmd.add("gnu");
    pages.forEach(p -> cmd.add(p.toAbsolutePath().toString()));
    Path log = tmp.resolve("vnu.txt");
    Process proc = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(log.toFile()).start();
    proc.waitFor();
    List<String> errors =
        Files.readAllLines(log, StandardCharsets.UTF_8).stream()
            .filter(l -> l.contains("error:"))
            .map(l -> l.replaceAll("^\"?file:[^\"]*" + File.separator.replace("\\", "\\\\") + "?", ""))
            .toList();
    System.out.println("Validated " + pages.size() + " pages with vnu");
    assertThat(errors).as("HTML validation errors").isEmpty();
  }
}
