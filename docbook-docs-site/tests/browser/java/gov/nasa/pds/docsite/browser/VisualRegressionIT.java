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
package gov.nasa.pds.docsite.browser;

import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.ElementHandle;
import com.microsoft.playwright.Frame;
import com.microsoft.playwright.Page;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Visual comparison with the Oxygen-built reference site (requires the reference output, which is
 * not committed; the test is skipped without it). Writes a side-by-side HTML report to
 * {@code target/visual-report/index.html}.
 *
 * <p>Tolerances (acceptance V3):
 *
 * <ul>
 *   <li>content region (topic body below the navigation bar): ≤ {@value #CONTENT_TOLERANCE}% of
 *       pixels differ at YIQ threshold {@value #PIXEL_THRESHOLD};
 *   <li>layout boxes (header height, side-pane width, content left edge): within ±{@value
 *       #BOX_TOLERANCE_PX} px;
 *   <li>full page: reported only (the frame chrome is intentionally original, not a copy).
 * </ul>
 */
@Tag("browser")
class VisualRegressionIT {

  static final double PIXEL_THRESHOLD = 0.1;
  static final double CONTENT_TOLERANCE = 1.0;
  static final int BOX_TOLERANCE_PX = 12;
  static final int MAX_SHIFT_PX = 4;
  static final int CONTENT_WIDTH = 900;
  static final int WIDTH = 1280;
  static final int HEIGHT = 800;
  static final Path REPORT = Path.of("target/visual-report");

  static final Map<String, String> rows = new LinkedHashMap<>();
  static Browser browser;

  static List<String> pages() {
    return List.of("ch01.html", "ch01s04.html", "ch03s10.html", "ch05s100.html", "ch07s01.html", "ch03.html");
  }

  @BeforeAll
  static void setUp() {
    Assumptions.assumeTrue(BrowserSupport.referenceAvailable(), "reference output not present");
    // Only the legacy theme is meant to match the Oxygen-built reference site (plan §5, option a).
    Assumptions.assumeTrue(BrowserSupport.THEME.equals("legacy"), "reference comparison is for the legacy theme");
    browser = BrowserSupport.launch("chromium");
  }

  @AfterAll
  static void writeReport() throws Exception {
    if (browser != null) {
      browser.close();
    }
    if (rows.isEmpty()) {
      return;
    }
    StringBuilder html =
        new StringBuilder(
            "<!DOCTYPE html><meta charset=utf-8><title>Visual regression report</title>"
                + "<style>body{font:14px sans-serif;margin:16px}img{width:32%;border:1px solid #ccc}"
                + "h2{margin-top:2em}</style><h1>Visual regression: generated vs. reference</h1>"
                + "<p>Columns: reference, generated, difference (red = differing pixels).</p>");
    rows.values().forEach(html::append);
    Files.createDirectories(REPORT);
    Files.writeString(REPORT.resolve("index.html"), html.toString(), StandardCharsets.UTF_8);
  }

  static Page newPage() {
    return browser.newContext(new Browser.NewContextOptions().setViewportSize(WIDTH, HEIGHT)).newPage();
  }

  /** Loads a reference topic in its frame shell and returns the content frame. */
  static Frame openReference(Page p, String file) throws Exception {
    p.navigate(BrowserSupport.referenceUrl() + "index.html#" + file);
    p.waitForSelector("#frm");
    Frame f = null;
    for (int i = 0; i < 100 && f == null; i++) {
      for (Frame fr : p.frames()) {
        if (fr.url().endsWith(file)) {
          f = fr;
        }
      }
      p.waitForTimeout(100);
    }
    assertThat(f).as("reference frame for " + file).isNotNull();
    f.waitForLoadState();
    p.waitForTimeout(500);
    return f;
  }

  static Page openGenerated(String file) throws Exception {
    Page p = newPage();
    p.navigate(BrowserSupport.siteUrl() + file);
    p.waitForSelector("#wh-toc a[aria-current=page]");
    p.waitForTimeout(300);
    return p;
  }

  /** V1/V3: topic content region. */
  @ParameterizedTest
  @MethodSource("pages")
  void contentRegionMatches(String file) throws Exception {
    Page refPage = newPage();
    Frame ref = openReference(refPage, file);
    ElementHandle refContent = ref.querySelector("body > div:not(.navheader):not(.navfooter):not(.footer)");
    // Pane widths are verified by layoutMatches(); here both content blocks get the same width so
    // the comparison measures content rendering only.
    refContent.evaluate("e => { e.style.width = '" + CONTENT_WIDTH + "px'; e.style.margin = '0'; }");
    byte[] refPng = refContent.screenshot();

    Page ours = openGenerated(file);
    ElementHandle ourContent = ours.querySelector("#wh-content > div:not(.navheader):not(.navfooter)");
    ourContent.evaluate("e => { e.style.width = '" + CONTENT_WIDTH + "px'; e.style.margin = '0'; }");
    byte[] ourPng = ourContent.screenshot();

    BufferedImage a = ImageDiff.read(refPng);
    BufferedImage b = ImageDiff.read(ourPng);
    ImageDiff.Aligned al = ImageDiff.compareAligned(a, b, PIXEL_THRESHOLD, MAX_SHIFT_PX);
    ImageDiff.Result r = al.result();
    String base = file.replace(".html", "");
    ImageDiff.write(a, REPORT.resolve(base + "-content-ref.png"));
    ImageDiff.write(b, REPORT.resolve(base + "-content-gen.png"));
    ImageDiff.write(r.diff(), REPORT.resolve(base + "-content-diff.png"));

    // Block-wise comparison: each top-level block (title, table, list, ...) is aligned on its own,
    // so sub-pixel rounding of the space *between* blocks is not counted as a rendering difference.
    List<ElementHandle> refBlocks = visibleBlocks(refContent);
    List<ElementHandle> ourBlocks = visibleBlocks(ourContent);
    long differing = 0;
    long total = 0;
    List<String> blockReport = new ArrayList<>();
    for (int i = 0; i < Math.min(refBlocks.size(), ourBlocks.size()); i++) {
      ImageDiff.Aligned bl =
          ImageDiff.compareAligned(
              ImageDiff.read(refBlocks.get(i).screenshot()),
              ImageDiff.read(ourBlocks.get(i).screenshot()),
              PIXEL_THRESHOLD,
              MAX_SHIFT_PX);
      differing += bl.result().differing();
      total += (long) bl.result().width() * bl.result().height();
      blockReport.add("block " + (i + 1) + ": " + bl.summary());
    }
    double blockPct = total == 0 ? 100 : differing * 100.0 / total;
    rows.put(
        base + "-content",
        "<h2>" + file + " — content region</h2><p>Whole region: " + al.summary()
            + String.format("<br><b>Block-wise: %.2f%% differ</b> (tolerance %.1f%%)<br>", blockPct, CONTENT_TOLERANCE)
            + String.join("<br>", blockReport) + "</p>"
            + img(base + "-content-ref.png") + img(base + "-content-gen.png") + img(base + "-content-diff.png"));
    refPage.context().close();
    ours.context().close();
    assertThat(ourBlocks).as(file + " block count").hasSameSizeAs(refBlocks);
    assertThat(blockPct).as(file + " block-wise difference %; " + blockReport).isLessThanOrEqualTo(CONTENT_TOLERANCE);
    assertThat(Math.abs(r.heightDelta())).as("content height delta").isLessThanOrEqualTo(BOX_TOLERANCE_PX);
    assertThat(Math.abs(r.widthDelta())).as("content width delta").isLessThanOrEqualTo(BOX_TOLERANCE_PX);
  }

  /** V3: layout boxes and full-page report. */
  @ParameterizedTest
  @MethodSource("pages")
  void layoutMatches(String file) throws Exception {
    Page refPage = newPage();
    openReference(refPage, file);
    Map<String, Double> ref = boxes(refPage, "#header", "#leftPane", "#rightPane");
    byte[] refFull = refPage.screenshot();

    Page ours = openGenerated(file);
    Map<String, Double> gen = boxes(ours, "#wh-header", "#wh-sidebar", "#wh-content");
    byte[] ourFull = ours.screenshot();

    ImageDiff.Result r = ImageDiff.compare(ImageDiff.read(refFull), ImageDiff.read(ourFull), PIXEL_THRESHOLD);
    String base = file.replace(".html", "");
    ImageDiff.write(ImageDiff.read(refFull), REPORT.resolve(base + "-page-ref.png"));
    ImageDiff.write(ImageDiff.read(ourFull), REPORT.resolve(base + "-page-gen.png"));
    ImageDiff.write(r.diff(), REPORT.resolve(base + "-page-diff.png"));
    List<String> boxReport = new ArrayList<>();
    for (String k : ref.keySet()) {
      boxReport.add(k + ": reference " + ref.get(k).intValue() + " px, generated " + gen.get(k).intValue() + " px");
    }
    rows.put(
        base + "-page",
        "<h2>" + file + " — full page</h2><p>" + r.summary() + "<br>" + String.join("<br>", boxReport) + "</p>"
            + img(base + "-page-ref.png") + img(base + "-page-gen.png") + img(base + "-page-diff.png"));
    refPage.context().close();
    ours.context().close();
    for (String k : ref.keySet()) {
      assertThat(gen.get(k)).as(file + " " + k).isCloseTo(ref.get(k), org.assertj.core.data.Offset.offset((double) BOX_TOLERANCE_PX));
    }
  }

  /** Top-level blocks of a content element that are rendered with a non-zero box. */
  static List<ElementHandle> visibleBlocks(ElementHandle content) {
    List<ElementHandle> out = new ArrayList<>();
    for (ElementHandle e : content.querySelectorAll(":scope > *")) {
      Object h = e.evaluate("e => e.getBoundingClientRect().height * e.getBoundingClientRect().width");
      if (((Number) h).doubleValue() >= 4) {
        out.add(e);
      }
    }
    return out;
  }

  static Map<String, Double> boxes(Page p, String header, String left, String content) {
    Map<String, Double> m = new LinkedHashMap<>();
    m.put("header height", (Double) num(p.evaluate("s => document.querySelector(s).getBoundingClientRect().height", header)));
    m.put("side pane width", (Double) num(p.evaluate("s => document.querySelector(s).getBoundingClientRect().width", left)));
    m.put("content left edge", (Double) num(p.evaluate("s => document.querySelector(s).getBoundingClientRect().left", content)));
    return m;
  }

  static Double num(Object o) {
    return ((Number) o).doubleValue();
  }

  static String img(String name) {
    return "<a href=\"" + name + "\"><img src=\"" + name + "\" alt=\"" + name + "\"></a>";
  }
}
