package gov.nasa.pds.docsite.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;
import gov.nasa.pds.docsite.Generator;
import gov.nasa.pds.docsite.config.ConfigLoader;
import gov.nasa.pds.docsite.config.SiteConfig;
import gov.nasa.pds.docsite.core.Diagnostics;
import gov.nasa.pds.docsite.preview.StaticServer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Shared fixtures for browser tests: the PDS4 site is generated once per JVM and served on a
 * loopback port; the reference site (when present) is served on a second port.
 *
 * <p>Browser selection: {@code -Dbrowsers=chromium,firefox,webkit} (default chromium). Theme:
 * {@code -Dbrowser.theme=legacy|modern} (default legacy); each theme has its own site directory.
 */
final class BrowserSupport {

  static final String THEME = System.getProperty("browser.theme", "legacy");
  static final Path SITE =
      Path.of(THEME.equals("legacy") ? "target/browser/pds4-dd" : "target/browser/pds4-dd-" + THEME);
  static final Path REFERENCE = Path.of(System.getProperty("reference.dir", "sources/oxygen-reference"));

  private static StaticServer siteServer;
  private static StaticServer referenceServer;
  private static Playwright playwright;

  private BrowserSupport() {}

  static synchronized String siteUrl() throws Exception {
    if (siteServer == null) {
      if (!Files.isRegularFile(SITE.resolve(".docs-site"))
          || Boolean.getBoolean("browser.regenerate")) {
        SiteConfig cfg = ConfigLoader.load(Path.of("config/site.yaml"));
        cfg.output = SITE;
        cfg.presentation.theme = THEME;
        Diagnostics d = new Diagnostics();
        new Generator(cfg).generate(d);
        if (d.hasErrors()) {
          throw new IllegalStateException("Site generation failed: " + d.messages());
        }
      }
      siteServer = new StaticServer(SITE, 0);
      siteServer.start();
    }
    return siteServer.uri().toString();
  }

  static boolean referenceAvailable() {
    return Files.isRegularFile(REFERENCE.resolve("index.html"));
  }

  static synchronized String referenceUrl() throws Exception {
    if (referenceServer == null) {
      referenceServer = new StaticServer(REFERENCE, 0);
      referenceServer.start();
    }
    return referenceServer.uri().toString();
  }

  static synchronized Playwright playwright() {
    if (playwright == null) {
      playwright = Playwright.create();
    }
    return playwright;
  }

  static List<String> browserNames() {
    return List.of(System.getProperty("browsers", "chromium").split(","));
  }

  static Browser launch(String name) {
    Playwright pw = playwright();
    BrowserType type =
        switch (name.trim()) {
          case "firefox" -> pw.firefox();
          case "webkit" -> pw.webkit();
          default -> pw.chromium();
        };
    return type.launch(new BrowserType.LaunchOptions().setHeadless(true));
  }
}
