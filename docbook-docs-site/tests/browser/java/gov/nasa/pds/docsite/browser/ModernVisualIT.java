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
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ColorScheme;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.WaitForSelectorState;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Screenshot baseline of the {@code modern} theme (plan §5, option a): the modern look is our own
 * design target, so it is compared with screenshots of itself, not with the Oxygen-built
 * reference site (that is {@link VisualRegressionIT}, for the legacy theme).
 *
 * <p>Run with {@code -Pbrowser -Dbrowser.theme=modern}. Chromium only. The baseline lives in
 * {@code tests/browser/baseline/modern-<os>/}: the theme uses the system font stack, so pixels
 * differ between operating systems and each OS has its own baseline. Without a baseline for the
 * current OS the test is skipped. After an intended design change, regenerate with
 * {@code -Dvisual.regenerate=true} and review the new PNGs before committing them. Failures write
 * the actual image and a diff to {@code target/modern-visual/}.
 */
@Tag("browser")
class ModernVisualIT {

  /**
   * YIQ threshold per pixel. Stricter than VisualRegressionIT (0.1, which compares against a
   * different renderer): here the baseline comes from the same renderer, and 0.1 would miss
   * small colour changes such as a table-stripe shade.
   */
  static final double PIXEL_THRESHOLD = 0.02;

  /** At most this share of pixels may differ (font hinting, sub-pixel rounding). */
  static final double TOLERANCE = 0.002;

  static final Path BASELINE =
      Path.of("tests/browser/baseline", "modern-" + os());
  static final Path REPORT = Path.of("target/modern-visual");
  static final boolean REGENERATE = Boolean.getBoolean("visual.regenerate");

  static Browser browser;

  /** name, page, width, height, dark, action. */
  record Shot(String name, String page, int width, int height, boolean dark, String action) {
    @Override
    public String toString() {
      return name;
    }
  }

  static List<Shot> shots() {
    return List.of(
        new Shot("entry", "ch05s100.html", 1280, 800, false, ""),
        new Shot("entry-dark", "ch05s100.html", 1280, 800, true, ""),
        new Shot("class-highlight", "ch03s10.html?hl=Array_2D", 1280, 800, false, ""),
        new Shot("long-table-sticky-header", "ch05s671.html", 1280, 800, false, "scroll:1500"),
        new Shot("search-results", "index.html", 1280, 800, false, "search:Array_2D"),
        new Shot("search-results-dark", "index.html", 1280, 800, true, "search:Array_2D"),
        new Shot("drawer-layout", "ch05s100.html", 800, 700, false, ""),
        new Shot("phone", "ch05s100.html", 375, 740, false, ""),
        new Shot("phone-drawer-open", "ch05s100.html", 375, 740, false, "menu"),
        new Shot("phone-drawer-open-dark", "ch05s100.html", 375, 740, true, "menu"));
  }

  static String os() {
    String n = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    return n.contains("win") ? "windows" : n.contains("mac") ? "macos" : "linux";
  }

  @BeforeAll
  static void setUp() {
    Assumptions.assumeTrue(BrowserSupport.THEME.equals("modern"), "run with -Dbrowser.theme=modern");
    Assumptions.assumeTrue(
        REGENERATE || Files.isDirectory(BASELINE),
        "no modern screenshot baseline for " + os() + " (create one with -Dvisual.regenerate=true)");
    browser = BrowserSupport.launch("chromium");
  }

  @AfterAll
  static void tearDown() {
    if (browser != null) {
      browser.close();
    }
  }

  @ParameterizedTest
  @MethodSource("shots")
  void matchesBaseline(Shot shot) throws Exception {
    BrowserContext ctx =
        browser.newContext(
            new Browser.NewContextOptions()
                .setViewportSize(shot.width(), shot.height())
                .setDeviceScaleFactor(1)
                .setColorScheme(shot.dark() ? ColorScheme.DARK : ColorScheme.LIGHT)
                .setReducedMotion(ReducedMotion.REDUCE)); // no drawer slide mid-screenshot
    try {
      Page page = ctx.newPage();
      page.navigate(BrowserSupport.siteUrl() + shot.page());
      page.waitForSelector(
          "#wh-toc ul[role=tree]", new Page.WaitForSelectorOptions().setState(WaitForSelectorState.ATTACHED));
      String action = shot.action();
      if (action.startsWith("search:")) {
        page.fill("#textToSearch", action.substring(7));
        page.press("#textToSearch", "Enter");
        page.waitForSelector("#wh-search-results li a");
      } else if (action.startsWith("scroll:")) {
        page.evaluate("y => { document.getElementById('wh-content').scrollTop = y; }", Integer.parseInt(action.substring(7)));
      } else if (action.equals("menu")) {
        page.click("#wh-menu");
      }
      if (shot.page().contains("hl=")) {
        page.waitForSelector("mark.wh-highlight");
      }
      // No blinking caret or focus ring: those are timing-dependent
      page.evaluate("() => document.activeElement && document.activeElement.blur()");
      page.waitForTimeout(300);
      byte[] png = page.screenshot();
      Path expected = BASELINE.resolve(shot.name() + ".png");
      if (REGENERATE) {
        Files.createDirectories(BASELINE);
        Files.write(expected, png);
        return;
      }
      assertThat(expected).as("baseline image").isRegularFile();
      BufferedImage want = ImageDiff.read(Files.readAllBytes(expected));
      BufferedImage got = ImageDiff.read(png);
      ImageDiff.Result r = ImageDiff.compare(want, got, PIXEL_THRESHOLD);
      if (r.ratio() > TOLERANCE || r.widthDelta() != 0 || r.heightDelta() != 0) {
        ImageDiff.write(got, REPORT.resolve(shot.name() + "-actual.png"));
        ImageDiff.write(r.diff(), REPORT.resolve(shot.name() + "-diff.png"));
      }
      assertThat(r.widthDelta()).as(shot.name() + " width").isZero();
      assertThat(r.heightDelta()).as(shot.name() + " height").isZero();
      assertThat(r.ratio()).as(shot.name() + ": " + r.summary() + "; see " + REPORT).isLessThanOrEqualTo(TOLERANCE);
    } finally {
      ctx.close();
    }
  }
}
