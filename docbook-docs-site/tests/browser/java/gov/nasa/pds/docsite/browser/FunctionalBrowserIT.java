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
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ColorScheme;
import com.microsoft.playwright.options.Media;
import com.microsoft.playwright.options.WaitForSelectorState;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Functional acceptance tests F1–F8 for the generated PDS4 site in real browsers, and the modern
 * theme's additions (run with {@code -Dbrowser.theme=modern}): F9 narrow-screen drawer, F10 dark
 * mode with no unthemed elements, F11 colour-scheme button. F12 (keyboard walkthrough of reader
 * guide §8) and F13 (axe-core, no serious or critical findings) run for both themes.
 */
@Tag("browser")
class FunctionalBrowserIT {

  Browser browser;
  BrowserContext context;
  Page page;
  final List<String> consoleErrors = new ArrayList<>();

  static List<String> browsers() {
    return BrowserSupport.browserNames();
  }

  void open(String browserName, String relative) throws Exception {
    open(browserName, relative, 1280, 800);
  }

  void open(String browserName, String relative, int width, int height) throws Exception {
    open(browserName, relative, width, height, ColorScheme.LIGHT);
  }

  void open(String browserName, String relative, int width, int height, ColorScheme scheme)
      throws Exception {
    browser = BrowserSupport.launch(browserName);
    context =
        browser.newContext(
            new Browser.NewContextOptions().setViewportSize(width, height).setColorScheme(scheme));
    page = context.newPage();
    page.onConsoleMessage(m -> {
      if ("error".equals(m.type())) {
        consoleErrors.add(m.text());
      }
    });
    page.onPageError(consoleErrors::add);
    page.navigate(BrowserSupport.siteUrl() + relative);
    // Attached, not visible: in the modern theme's closed narrow-screen drawer the tree is hidden.
    page.waitForSelector(
        "#wh-toc ul[role=tree]", new Page.WaitForSelectorOptions().setState(WaitForSelectorState.ATTACHED));
  }

  @BeforeEach
  void reset() {
    consoleErrors.clear();
  }

  @AfterEach
  void close() {
    if (browser != null) {
      browser.close();
    }
    assertThat(consoleErrors).as("browser console errors").isEmpty();
  }

  Locator tocItem(String href) {
    return page.locator("#wh-toc li:has(> .wh-toc-item > a[href=\"" + href + "\"])").first();
  }

  /** F1: expand and collapse a node; collapse all / expand all. */
  @ParameterizedTest
  @MethodSource("browsers")
  void f1ExpandCollapse(String b) throws Exception {
    open(b, "index.html");
    Locator ch3 = tocItem("ch03.html");
    Locator child = page.locator("#wh-toc a[href=\"ch03s10.html\"]");
    assertThat(child.isVisible()).isFalse();
    ch3.locator(":scope > .wh-toc-item > .wh-toggle").click();
    assertThat(child.isVisible()).isTrue();
    assertThat(ch3.getAttribute("aria-expanded")).isEqualTo("true");
    page.click("#wh-collapse-all");
    assertThat(child.isVisible()).isFalse();
    page.click("#wh-expand-all");
    assertThat(page.locator("#wh-toc a[href=\"ch05s100.html\"]").isVisible()).isTrue();
  }

  /** F2: the current topic is selected, its ancestors expanded, and it is scrolled into view. */
  @ParameterizedTest
  @MethodSource("browsers")
  void f2CurrentTopicSync(String b) throws Exception {
    open(b, "ch05s500.html");
    Locator link = page.locator("#wh-toc a[aria-current=page]");
    assertThat(link.getAttribute("href")).isEqualTo("ch05s500.html");
    assertThat(tocItem("ch05.html").getAttribute("aria-expanded")).isEqualTo("true");
    Object inView =
        page.evaluate(
            "() => { const a = document.querySelector('#wh-toc a[aria-current=page]');"
                + " const p = document.getElementById('wh-sidebar').getBoundingClientRect();"
                + " const r = a.getBoundingClientRect(); return r.top >= p.top && r.bottom <= p.bottom; }");
    assertThat(inView).isEqualTo(true);
    assertThat(page.locator("#wh-breadcrumb li").count()).isEqualTo(2);
  }

  /** F3: Prev / Next / Up / Home navigation. */
  @ParameterizedTest
  @MethodSource("browsers")
  void f3PrevNextUpHome(String b) throws Exception {
    open(b, "ch03s10.html");
    assertThat(page.locator("#wh-navigation-links a.wh-nav-next").getAttribute("accesskey")).isEqualTo("n");
    page.click("#wh-navigation-links a.wh-nav-next");
    assertThat(page.url()).endsWith("ch03s11.html");
    page.click("#wh-navigation-links a.wh-nav-prev");
    assertThat(page.url()).endsWith("ch03s10.html");
    page.click("#wh-navigation-links a.wh-nav-up");
    assertThat(page.url()).endsWith("ch03.html");
    page.click("#wh-product-title a");
    assertThat(page.url()).endsWith("index.html");
    // The in-content DocBook bars are present in the markup but hidden in the frame layout
    assertThat(page.locator("#wh-content > .navheader").isVisible()).isFalse();
  }

  /** F4: search for an identifier, open the first result, terms are highlighted. */
  @ParameterizedTest
  @MethodSource("browsers")
  void f4SearchAndHighlight(String b) throws Exception {
    open(b, "index.html");
    page.fill("#textToSearch", "Array_2D");
    page.press("#textToSearch", "Enter");
    page.waitForSelector("#wh-search-results li a");
    assertThat(page.locator("#wh-search-panel").isVisible()).isTrue();
    assertThat(page.locator("#wh-tab-search").getAttribute("aria-selected")).isEqualTo("true");
    Locator first = page.locator("#wh-search-results li:not(.wh-result-group) a").first();
    assertThat(first.getAttribute("href")).startsWith("ch03s10.html?hl=");
    first.click();
    page.waitForURL("**/ch03s10.html?hl=*");
    page.waitForSelector("mark.wh-highlight");
    assertThat(page.locator("#wh-content mark.wh-highlight").count()).isGreaterThan(0);
    // Search results persist after navigation
    assertThat(page.locator("#wh-search-results li a").count()).isGreaterThan(0);
  }

  /** F5: query operators. */
  @ParameterizedTest
  @MethodSource("browsers")
  void f5SearchOperators(String b) throws Exception {
    open(b, "index.html");
    page.waitForFunction("() => window.DocsSiteSearch !== undefined");
    int any = count("cartesian vector");
    int both = count("cartesian AND vector");
    int notVector = count("cartesian NOT vector");
    int prefix = count("cartes*");
    assertThat(any).isGreaterThan(both);
    assertThat(both).isGreaterThan(0);
    assertThat(notVector).isLessThan(count("cartesian"));
    assertThat(prefix).isGreaterThanOrEqualTo(count("cartesian"));
    assertThat(count("\"Byte Stream\"")).isGreaterThan(0).isLessThanOrEqualTo(count("byte AND stream"));
    assertThat(count("zzzznotaword")).isZero();
  }

  int count(String q) {
    Object n =
        page.evaluate("q => window.DocsSiteSearch.query(q).then(r => r.hits.length)", q);
    return ((Number) n).intValue();
  }

  /** F6: legacy URLs of the Oxygen-built site redirect to the topic. */
  @ParameterizedTest
  @MethodSource("browsers")
  void f6LegacyUrls(String b) throws Exception {
    open(b, "index.html#ch03s10.html");
    page.waitForURL("**/ch03s10.html");
    page.navigate(BrowserSupport.siteUrl() + "oxygen-main.html");
    page.waitForURL("**/index.html");
  }

  /** F6b: a legacy URL keeps its anchor, and the redirect never leaves the site's folder. */
  @ParameterizedTest
  @MethodSource("browsers")
  void f6bLegacyRedirectStaysOnSite(String b) throws Exception {
    open(b, "index.html#ch03s10.html#wh-content");
    page.waitForURL("**/ch03s10.html#wh-content");
    List<String> offSite =
        List.of("#//example.invalid/x.html", "#/x.html", "#https://example.invalid/x.html");
    for (String hash : offSite) {
      page.navigate("about:blank"); // a full load each time, not a same-page hash change
      page.navigate(BrowserSupport.siteUrl() + "index.html" + hash);
      page.waitForSelector("#wh-toc a");
      assertThat(page.url()).as(hash).startsWith(BrowserSupport.siteUrl()).contains("index.html");
    }
  }

  /** F7: the site works from file:// (TOC renders and search loads its index). */
  @ParameterizedTest
  @MethodSource("browsers")
  void f7WorksFromFileUrls(String b) throws Exception {
    BrowserSupport.siteUrl(); // ensures the site exists
    browser = BrowserSupport.launch(b);
    page = browser.newContext().newPage();
    page.onPageError(consoleErrors::add);
    page.navigate(BrowserSupport.SITE.toAbsolutePath().resolve("ch03s10.html").toUri().toString());
    page.waitForSelector("#wh-toc a[aria-current=page]");
    page.fill("#textToSearch", "Array_2D");
    page.press("#textToSearch", "Enter");
    page.waitForSelector("#wh-search-results li a");
  }

  /** F8: keyboard operation of the tree, tabs and skip link. */
  @ParameterizedTest
  @MethodSource("browsers")
  void f8Keyboard(String b) throws Exception {
    open(b, "ch01.html");
    page.focus("#wh-toc a[href=\"ch01.html\"]");
    page.keyboard().press("ArrowDown");
    assertThat(page.evaluate("() => document.activeElement.getAttribute('href')")).isEqualTo("ch01s01.html");
    page.keyboard().press("ArrowLeft");
    assertThat(page.evaluate("() => document.activeElement.getAttribute('href')")).isEqualTo("ch01.html");
    page.keyboard().press("ArrowLeft"); // collapse
    assertThat(tocItem("ch01.html").getAttribute("aria-expanded")).isEqualTo("false");
    page.keyboard().press("ArrowRight"); // expand
    assertThat(tocItem("ch01.html").getAttribute("aria-expanded")).isEqualTo("true");
    // Home and End go to the first and last visible entries; the arrows stop there.
    String links =
        "[...document.querySelectorAll('#wh-toc .wh-toc-item > a')].filter(e => e.offsetParent !== null)";
    for (String[] step : new String[][] {{"Home", "0"}, {"ArrowUp", "0"}, {"End", "-1"}, {"ArrowDown", "-1"}}) {
      page.keyboard().press(step[0]);
      assertThat(page.evaluate("() => document.activeElement === " + links + ".at(" + step[1] + ")"))
          .as(step[0])
          .isEqualTo(true);
    }
    page.focus("#wh-tab-content");
    page.keyboard().press("ArrowRight");
    assertThat(page.locator("#wh-tab-search").getAttribute("aria-selected")).isEqualTo("true");
    // Every interactive control has an accessible name
    Object unnamed =
        page.evaluate(
            "() => [...document.querySelectorAll('button, a[href], input')]"
                + ".filter(e => !(e.getAttribute('aria-label') || e.textContent.trim() || e.labels?.length || e.title)).length");
    assertThat(((Number) unnamed).intValue()).isZero();
  }

  /** F9 (modern theme): below 900px the side pane is a drawer opened by the menu button. */
  @ParameterizedTest
  @MethodSource("browsers")
  void f9NarrowScreenDrawer(String b) throws Exception {
    Assumptions.assumeTrue(BrowserSupport.THEME.equals("modern"), "drawer exists in the modern theme only");
    open(b, "ch05s500.html", 375, 740);
    Locator menu = page.locator("#wh-menu");
    Locator current = page.locator("#wh-toc a[aria-current=page]");
    // Closed: menu shown, side pane off screen and out of the tab order, no sideways page scroll
    assertThat(menu.isVisible()).isTrue();
    assertThat(menu.getAttribute("aria-expanded")).isEqualTo("false");
    assertThat(current.isVisible()).isFalse();
    assertThat(page.evaluate("() => document.documentElement.scrollWidth <= window.innerWidth")).isEqualTo(true);
    // Open: current topic visible and focused
    menu.click();
    assertThat(menu.getAttribute("aria-expanded")).isEqualTo("true");
    page.waitForFunction("() => document.activeElement.getAttribute('aria-current') === 'page'");
    assertThat(current.isVisible()).isTrue();
    // Escape closes and returns focus to the menu button
    page.keyboard().press("Escape");
    assertThat(menu.getAttribute("aria-expanded")).isEqualTo("false");
    assertThat(page.evaluate("() => document.activeElement.id")).isEqualTo("wh-menu");
    // A click beside the open drawer closes it
    menu.click();
    page.mouse().click(360, 400);
    assertThat(menu.getAttribute("aria-expanded")).isEqualTo("false");
    // Searching opens the drawer on the results
    page.fill("#textToSearch", "Array_2D");
    page.press("#textToSearch", "Enter");
    page.waitForSelector("#wh-search-results li a");
    assertThat(menu.getAttribute("aria-expanded")).isEqualTo("true");
    assertThat(page.locator("#wh-search-results li a").first().isVisible()).isTrue();
    // A TOC link in the drawer navigates
    page.click("#wh-tab-content");
    page.locator("#wh-toc a[href=\"ch05s501.html\"]").click();
    page.waitForURL("**/ch05s501.html");
    // Wide again: no menu, two panes
    page.setViewportSize(1280, 800);
    assertThat(menu.isVisible()).isFalse();
    assertThat(page.locator("#wh-toc a[aria-current=page]").isVisible()).isTrue();
  }

  /** Audit script: every visible element themed (no light surfaces, rules, icons or UA link colours; text at AA). */
  static String darkScan() throws Exception {
    return Files.readString(Path.of("src/test/resources/browser/dark-scan.js"), StandardCharsets.UTF_8);
  }

  @SuppressWarnings("unchecked")
  List<String> scan(String state) throws Exception {
    page.waitForTimeout(300); // drawer and scheme transitions
    List<String> problems = (List<String>) page.evaluate(darkScan());
    return problems.stream().map(p -> state + ": " + p).toList();
  }

  /**
   * F10 (modern theme): with the system in dark mode, no element is left unthemed, including
   * data tables, pattern values, search results, highlights and the open drawer.
   */
  @ParameterizedTest
  @MethodSource("browsers")
  void f10DarkModeHasNoUnthemedElements(String b) throws Exception {
    Assumptions.assumeTrue(BrowserSupport.THEME.equals("modern"), "dark mode exists in the modern theme only");
    List<String> problems = new ArrayList<>();
    open(b, "ch05s100.html", 1280, 800, ColorScheme.DARK);
    problems.addAll(scan("ch05s100"));
    page.navigate(BrowserSupport.siteUrl() + "ch05s671.html"); // long permissible-values table
    problems.addAll(scan("ch05s671"));
    page.navigate(BrowserSupport.siteUrl() + "ch03s10.html?hl=Array_2D");
    page.waitForSelector("mark.wh-highlight");
    problems.addAll(scan("highlight"));
    page.fill("#textToSearch", "Array_2D");
    page.press("#textToSearch", "Enter");
    page.waitForSelector("#wh-search-results li a");
    problems.addAll(scan("search results"));
    page.setViewportSize(375, 740);
    page.click("#wh-menu");
    problems.addAll(scan("narrow, drawer open"));
    assertThat(problems).isEmpty();
    // Printing stays light whatever the screen scheme
    page.emulateMedia(new Page.EmulateMediaOptions().setMedia(Media.PRINT));
    assertThat(page.evaluate("() => getComputedStyle(document.body).backgroundColor")).isEqualTo("rgb(255, 255, 255)");
  }

  /** F11 (modern theme): the colour-scheme button cycles System, Light, Dark and is remembered. */
  @ParameterizedTest
  @MethodSource("browsers")
  void f11ColourSchemeButton(String b) throws Exception {
    Assumptions.assumeTrue(BrowserSupport.THEME.equals("modern"), "the button exists in the modern theme only");
    open(b, "ch03s10.html");
    Locator btn = page.locator("#wh-color-scheme");
    String attr = "() => document.documentElement.getAttribute('data-wh-color-scheme')";
    String bodyBg = "() => getComputedStyle(document.body).backgroundColor";
    assertThat(btn.getAttribute("aria-label")).isEqualTo("Colour scheme: System");
    assertThat(page.evaluate(attr)).isNull();
    assertThat(page.evaluate(bodyBg)).isEqualTo("rgb(255, 255, 255)"); // system is light here
    btn.click();
    assertThat(btn.getAttribute("aria-label")).isEqualTo("Colour scheme: Light");
    assertThat(page.evaluate(attr)).isEqualTo("light");
    btn.click();
    assertThat(btn.getAttribute("aria-label")).isEqualTo("Colour scheme: Dark");
    assertThat(page.evaluate(attr)).isEqualTo("dark");
    assertThat(page.evaluate(bodyBg)).isEqualTo("rgb(13, 17, 23)");
    // Remembered on the next page, applied by theme-init.js before site.js runs
    page.click("#wh-navigation-links a.wh-nav-next");
    page.waitForURL("**/ch03s11.html");
    assertThat(page.evaluate(attr)).isEqualTo("dark");
    assertThat(page.locator("#wh-color-scheme").getAttribute("aria-label")).isEqualTo("Colour scheme: Dark");
    // Back to System: choice forgotten
    page.locator("#wh-color-scheme").click();
    assertThat(page.evaluate(attr)).isNull();
    assertThat(page.evaluate("() => localStorage.getItem('wh:color-scheme')")).isNull();
    assertThat(page.evaluate(bodyBg)).isEqualTo("rgb(255, 255, 255)");
  }

  /**
   * F12 (both themes): keyboard-only walkthrough of reader guide §8. Skip link; every Tab stop is
   * visible and shows a focus indicator; TOC Home/End; tabs; splitter resize; access keys.
   */
  @ParameterizedTest
  @MethodSource("browsers")
  void f12KeyboardWalkthrough(String b) throws Exception {
    open(b, "ch05s500.html");
    // Skip link: visible when focused, Enter moves focus to the topic pane
    page.focus("a.wh-skip");
    assertThat(page.evaluate("() => document.activeElement.getBoundingClientRect().left >= 0")).isEqualTo(true);
    page.keyboard().press("Enter");
    page.waitForFunction("() => document.activeElement.id === 'wh-content'");
    // Tab through the first stops from the top of a freshly loaded page (not reload(): the skip
    // link left #wh-content in the URL, and Firefox would start tabbing from there)
    page.navigate(BrowserSupport.siteUrl() + "ch05s500.html");
    page.waitForSelector("#wh-toc a[aria-current=page]");
    List<String> bad = new ArrayList<>();
    java.util.Set<Object> tocStops = new java.util.HashSet<>();
    for (int i = 0; i < 25; i++) {
      page.keyboard().press("Tab");
      Object info =
          page.evaluate(
              "() => { const e = document.activeElement; if (!e || e === document.body) return 'body';"
                  + " const cs = getComputedStyle(e); const r = e.getBoundingClientRect();"
                  + " const shown = r.width > 0 && r.height > 0 && cs.visibility === 'visible';"
                  + " const ring = (cs.outlineStyle !== 'none' && parseFloat(cs.outlineWidth) > 0) || cs.boxShadow !== 'none';"
                  + " const id = e.tagName + (e.id ? '#' + e.id : '') + (e.getAttribute('href') ? '[' + e.getAttribute('href') + ']' : '');"
                  + " if (shown && ring) return e.closest('#wh-toc') ? 'toc:' + e.getAttribute('href') : 'ok';"
                  + " return (shown ? 'no focus indicator: ' : 'hidden: ') + id; }");
      if (String.valueOf(info).startsWith("toc:")) {
        tocStops.add(info);
      } else if (!"ok".equals(info) && !"body".equals(info)) {
        bad.add("stop " + (i + 1) + " " + info);
      }
    }
    assertThat(bad).as("Tab stops").isEmpty();
    // The TOC tree is a single Tab stop (roving tabindex); the arrow keys move inside it. (WebKit
    // skips ordinary links on Tab and wraps around within 25 presses, so count distinct entries.)
    assertThat(tocStops).as("Tab stops inside the TOC tree").containsExactly("toc:ch05s500.html");
    assertThat(page.locator("#wh-toc a[tabindex='0']").count()).isEqualTo(1);
    // TOC: Home / End move to the first / last visible entry
    page.focus("#wh-toc a[aria-current=page]");
    page.keyboard().press("End");
    String last = (String) page.evaluate("() => document.activeElement.getAttribute('href')");
    page.keyboard().press("Home");
    assertThat(page.evaluate("() => document.activeElement.getAttribute('href')")).isEqualTo("ch01.html");
    assertThat(last).isNotEqualTo("ch01.html");
    assertThat(page.evaluate("() => document.activeElement.getAttribute('tabindex')")).isEqualTo("0");
    // Collapse all hides the roving entry: the tree stays reachable by Tab through a visible entry
    page.click("#wh-collapse-all");
    assertThat(page.evaluate("() => { const a = document.querySelector('#wh-toc a[tabindex=\"0\"]'); return !!a && a.offsetParent !== null; }"))
        .isEqualTo(true);
    page.click("#wh-expand-all");
    // Pane divider: arrow keys resize, aria-valuenow follows
    if (page.locator("#wh-splitter").isVisible()) {
      page.focus("#wh-splitter");
      int before = Integer.parseInt(page.locator("#wh-splitter").getAttribute("aria-valuenow"));
      double width = ((Number) page.evaluate("() => document.getElementById('wh-sidebar').getBoundingClientRect().width")).doubleValue();
      page.keyboard().press("ArrowRight");
      page.keyboard().press("ArrowRight");
      page.keyboard().press("ArrowRight");
      assertThat(((Number) page.evaluate("() => document.getElementById('wh-sidebar').getBoundingClientRect().width")).doubleValue())
          .isGreaterThan(width);
      assertThat(Integer.parseInt(page.locator("#wh-splitter").getAttribute("aria-valuenow"))).isGreaterThan(before);
    }
    // Access keys p / u / n on the header links, h on the home link
    assertThat(page.locator("#wh-navigation-links a[accesskey=p]").count()).isEqualTo(1);
    assertThat(page.locator("#wh-navigation-links a[accesskey=u]").count()).isEqualTo(1);
    assertThat(page.locator("#wh-navigation-links a[accesskey=n]").count()).isEqualTo(1);
    assertThat(page.locator("a[accesskey=h]").count()).isGreaterThan(0);
    if (b.trim().equals("firefox")) { // headless Chromium and WebKit ignore synthetic access-key presses
      page.keyboard().press("Alt+Shift+n");
      page.waitForURL("**/ch05s501.html");
      page.keyboard().press("Alt+Shift+h");
      page.waitForURL("**/index.html");
    }
  }

  static String axeSource() throws Exception {
    try (var in = FunctionalBrowserIT.class.getClassLoader().getResourceAsStream("axe.min.js")) {
      assertThat(in).as("axe.min.js (com.deque.html.axe-core:playwright) on the test classpath").isNotNull();
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  /** axe-core violations of impact serious or critical on the current page. */
  @SuppressWarnings("unchecked")
  List<String> axe(String state) throws Exception {
    page.waitForTimeout(300);
    page.addScriptTag(new Page.AddScriptTagOptions().setContent(axeSource()));
    List<String> found =
        (List<String>)
            page.evaluate(
                "() => axe.run(document).then(r => r.violations"
                    + ".filter(v => v.impact === 'serious' || v.impact === 'critical')"
                    + ".map(v => v.impact + ' ' + v.id + ': ' + v.help + ' -> '"
                    + " + v.nodes.slice(0, 3).map(n => n.target.join(' ')).join(' | ')))");
    return found.stream().map(v -> state + ": " + v).toList();
  }

  /** F13 (both themes): axe-core finds no serious or critical accessibility violations. */
  @ParameterizedTest
  @MethodSource("browsers")
  void f13AxeHasNoSeriousFindings(String b) throws Exception {
    boolean modern = BrowserSupport.THEME.equals("modern");
    List<String> found = new ArrayList<>();
    open(b, "ch05s100.html", 1280, 800, ColorScheme.LIGHT);
    found.addAll(axe("entry"));
    page.navigate(BrowserSupport.siteUrl() + "ch03s10.html?hl=Array_2D");
    page.waitForSelector("mark.wh-highlight");
    found.addAll(axe("highlight"));
    page.fill("#textToSearch", "Array_2D");
    page.press("#textToSearch", "Enter");
    page.waitForSelector("#wh-search-results li a");
    found.addAll(axe("search results"));
    page.navigate(BrowserSupport.siteUrl() + "index.html");
    page.waitForSelector("#wh-toc ul[role=tree]", new Page.WaitForSelectorOptions().setState(WaitForSelectorState.ATTACHED));
    found.addAll(axe("home"));
    if (modern) {
      page.navigate(BrowserSupport.siteUrl() + "ch05s100.html");
      page.setViewportSize(375, 740);
      page.click("#wh-menu");
      found.addAll(axe("narrow, drawer open"));
      browser.close();
      open(b, "ch05s671.html", 1280, 800, ColorScheme.DARK);
      found.addAll(axe("dark, long table"));
    }
    assertThat(found).isEmpty();
  }

  /** The JavaScript stemmer agrees with the Java stemmer on Porter's full vocabulary. */
  @ParameterizedTest
  @MethodSource("browsers")
  void jsStemmerMatchesPublishedVocabulary(String b) throws Exception {
    open(b, "index.html");
    List<String> voc = Files.readAllLines(Path.of("src/test/resources/porter/voc.txt"), StandardCharsets.UTF_8);
    List<String> out = Files.readAllLines(Path.of("src/test/resources/porter/output.txt"), StandardCharsets.UTF_8);
    @SuppressWarnings("unchecked")
    List<String> got =
        (List<String>) page.evaluate("words => words.map(w => window.DocsSiteSearch.stem(w))", voc);
    List<String> mismatches = new ArrayList<>();
    for (int i = 0; i < voc.size(); i++) {
      if (!out.get(i).equals(got.get(i))) {
        mismatches.add(voc.get(i) + " -> " + got.get(i) + " (expected " + out.get(i) + ")");
      }
    }
    assertThat(mismatches).isEmpty();
  }
}
