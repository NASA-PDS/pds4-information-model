package io.github.jshughes.webhelp.it;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.jshughes.webhelp.Generator;
import io.github.jshughes.webhelp.config.ConfigLoader;
import io.github.jshughes.webhelp.config.WebHelpConfig;
import io.github.jshughes.webhelp.core.Diagnostics;
import java.nio.file.Files;
import java.nio.file.Path;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** End-to-end generation of tests/fixtures/synthetic/book.xml (constructs absent from PDS4). */
@Tag("integration")
class SyntheticBookIT {

  @TempDir static Path out;
  static Generator.Result result;
  static Diagnostics diag = new Diagnostics();

  @BeforeAll
  static void generate() {
    WebHelpConfig cfg = ConfigLoader.load(Path.of("tests/fixtures/synthetic/webhelp.yaml"));
    cfg.output = out.resolve("site");
    result = new Generator(cfg).generate(diag);
  }

  static Document page(String name) throws Exception {
    return Jsoup.parse(result.output().resolve(name).toFile(), "UTF-8");
  }

  @Test
  void generatesWithoutErrorsOrWarnings() {
    assertThat(diag.messages())
        .filteredOn(m -> m.severity() != Diagnostics.Severity.INFO)
        .isEmpty();
  }

  @Test
  void producesExpectedPagesAndAssets() {
    Path site = result.output();
    for (String f :
        new String[] {
          "index.html", "pr01.html", "ch01.html", "ch01s01.html", "ch01s02.html", "ch02.html",
          "apa.html", "go01.html", "ix01.html", "images/diagram.svg", "css/webhelp.css",
          "js/webhelp.js", "js/toc-data.js", "search/search.js", "search/index-data.js",
          ".webhelp-classic"
        }) {
      assertThat(site.resolve(f)).as(f).isRegularFile();
    }
  }

  @Test
  void rendersDocBookConstructs() throws Exception {
    Document basics = page("ch01.html");
    assertThat(basics.select("a[href^=https://docbook.org]")).isNotEmpty();
    assertThat(basics.select("div.footnotes, div.footnote")).isNotEmpty();
    Document tables = page("ch01s02.html");
    assertThat(tables.select("div.table table")).isNotEmpty();
    assertThat(tables.select("td[colspan=2]")).isNotEmpty();
    // DocBook XSL renders SVG via <object>; use.svg=0 would silently drop it (see CHANGELOG).
    assertThat(tables.select("div.figure object[data=images/diagram.svg]")).hasSize(1);
    assertThat(tables.select("pre.programlisting").text()).contains("<hello> & goodbye");
    Document adm = page("ch02.html");
    assertThat(adm.select("div.note, div.tip, div.important, div.caution, div.warning")).hasSize(5);
    assertThat(page("go01.html").select("dt").text()).contains("Chunk");
  }

  @Test
  void autolabelNumbersChapters() throws Exception {
    assertThat(page("ch01.html").title()).startsWith("Chapter 1");
  }

  @Test
  void everyPageHasTheWebHelpFrame() throws Exception {
    for (String f : new String[] {"index.html", "ch01s01.html", "go01.html"}) {
      Document d = page(f);
      assertThat(d.select("#wh-header #wh-product-title").text()).isEqualTo("Synthetic Test Manual");
      assertThat(d.select("nav#wh-sidebar #wh-toc")).hasSize(1);
      assertThat(d.select("main#wh-content")).hasSize(1);
      assertThat(d.select("form#searchForm input#textToSearch")).hasSize(1);
      assertThat(d.select("script[src^=js/webhelp.js]")).hasSize(1);
      assertThat(d.html()).doesNotContain("urn:x-docbook-webhelp-classic");
    }
  }

  @Test
  void searchIndexContainsDeepSectionWord() throws Exception {
    String index = Files.readString(result.output().resolve("search/index-data.js"));
    assertThat(index).contains("\"zanzibarit\":"); // stemmed form of "zanzibarite"
  }

  @Test
  void tocDataListsAllChunks() throws Exception {
    String toc = Files.readString(result.output().resolve("js/toc-data.js"));
    assertThat(toc).contains("\"ch01s01.html\"", "\"go01.html\"", "\"apa.html\"");
  }

  /** SVG figures are named images: DocBook's <object> gets the mediaobject's text alternative. */
  @Test
  void svgObjectsHaveATextAlternative() throws Exception {
    var object = page("ch01s02.html").selectFirst("object[type=image/svg+xml]");
    assertThat(object).isNotNull();
    assertThat(object.attr("role")).isEqualTo("img");
    assertThat(object.attr("aria-label")).isEqualTo("Diagram of boxes");
    assertThat(object.attr("data")).isEqualTo("images/diagram.svg");
  }

  /** The topic pane is keyboard-focusable and the splitter exposes its value (axe-core). */
  @Test
  void frameIsAccessible() throws Exception {
    Document d = page("ch01.html");
    assertThat(d.selectFirst("main#wh-content").attr("tabindex")).isEqualTo("0");
    assertThat(d.selectFirst("#wh-splitter").attr("aria-valuenow")).isEqualTo("25");
  }
}
