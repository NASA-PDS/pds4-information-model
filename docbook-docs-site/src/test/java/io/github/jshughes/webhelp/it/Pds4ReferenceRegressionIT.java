package io.github.jshughes.webhelp.it;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.jshughes.webhelp.Generator;
import io.github.jshughes.webhelp.config.ConfigLoader;
import io.github.jshughes.webhelp.config.WebHelpConfig;
import io.github.jshughes.webhelp.core.Diagnostics;
import io.github.jshughes.webhelp.verify.Baseline;
import io.github.jshughes.webhelp.verify.TocBaseline;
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
 * the Oxygen WebHelp Classic reference; it contains titles and hashes only. When the reference
 * itself is present ({@code -Dreference.dir}, default {@code sources/webhelp}) the baseline is
 * also checked to still describe it.
 */
@Tag("integration")
class Pds4ReferenceRegressionIT {

  static final Path BASELINE = Path.of("tests/regression/baseline/pds4-dd");
  static Generator.Result result;
  static Diagnostics diag = new Diagnostics();

  @BeforeAll
  static void generate() {
    WebHelpConfig cfg = ConfigLoader.load(Path.of("config/webhelp.yaml"));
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
    Path ref = Path.of(System.getProperty("reference.dir", "sources/webhelp"));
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
