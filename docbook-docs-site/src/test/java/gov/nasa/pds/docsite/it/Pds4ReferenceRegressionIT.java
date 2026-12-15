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
import gov.nasa.pds.docsite.verify.Baseline;
import gov.nasa.pds.docsite.verify.TocBaseline;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Acceptance tests S1–S6 and N1 against the PDS4 Data Dictionary.
 *
 * <p>The committed baseline ({@code tests/regression/baseline/pds4-dd.*.tsv}) was extracted from
 * the Oxygen-built reference site; it contains titles and hashes only. When the reference
 * itself is present ({@code -Dreference.dir}, default {@code sources/oxygen-reference}) the baseline is
 * also checked to still describe it.
 */
@Tag("integration")
class Pds4ReferenceRegressionIT {

  static final Path BASELINE = Path.of("tests/regression/baseline/pds4-dd");
  static Generator.Result result;
  static Diagnostics diag = new Diagnostics();

  @BeforeAll
  static void generate() {
    SiteConfig cfg = ConfigLoader.load(Path.of("config/site.yaml"));
    cfg.output = Path.of("target/it/pds4-dd");
    result = new Generator(cfg).generate(diag);
  }

  @Test
  void noErrorsOrWarnings() {
    diag.print(System.out, true);
    assertThat(diag.messages())
        .filteredOn(m -> m.severity() != Diagnostics.Severity.INFO)
        .isEmpty();
  }

  /** S1–S3, S6: page set, titles, text, link sequences and anchors equal the reference. */
  @Test
  void pagesMatchBaseline() {
    Map<String, Baseline.Page> expected = Baseline.read(Path.of(BASELINE + ".pages.tsv"));
    List<Baseline.Difference> diffs = Baseline.compare(expected, Baseline.extract(result.output()));
    assertThat(expected).hasSize(1408);
    assertThat(diffs).isEmpty();
  }

  /** S4: the navigation tree equals the reference TOC. */
  @Test
  void tocMatchesBaseline() {
    List<String> expected = TocBaseline.read(Path.of(BASELINE + ".toc.tsv"));
    assertThat(TocBaseline.fromTocData(result.output().resolve("js/toc-data.js")))
        .containsExactlyElementsOf(expected);
  }

  /** The committed baseline still describes the reference, when the reference is available. */
  @Test
  void baselineDescribesReference() {
    Path ref = Path.of(System.getProperty("reference.dir", "sources/oxygen-reference"));
    org.junit.jupiter.api.Assumptions.assumeTrue(
        Files.isRegularFile(ref.resolve("index.html")), "reference output not present: " + ref);
    assertThat(Baseline.compare(Baseline.read(Path.of(BASELINE + ".pages.tsv")), Baseline.extract(ref)))
        .isEmpty();
  }

  /** N1 (hard limit): generation completes in under five minutes. */
  @Test
  void generationTime() {
    assertThat(result.millis()).isLessThan(300_000);
  }

  /** N3: no Oxygen artefact names in the generated site (content strings are allowed). */
  @Test
  void noOxygenArtefacts() throws Exception {
    assertThat(result.output().resolve("oxygen-webhelp")).doesNotExist();
    String page = Files.readString(result.output().resolve("ch03s10.html"));
    assertThat(page.toLowerCase()).doesNotContain("oxygen").doesNotContain("syncro");
  }
}
