package gov.nasa.pds.docsite.verify;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BaselineTest {
  @TempDir Path tmp;

  static Map<String, Baseline.Page> pages(Baseline.Page... pages) {
    Map<String, Baseline.Page> map = new LinkedHashMap<>();
    for (Baseline.Page p : pages) {
      map.put(p.file(), p);
    }
    return map;
  }

  static Baseline.Page page(String file) {
    return new Baseline.Page(file, "T", "text", "hrefs", "ids", 2, 3);
  }

  @Test
  void equalFingerprintsHaveNoDifferences() {
    assertThat(Baseline.compare(pages(page("ch01.html")), pages(page("ch01.html")))).isEmpty();
  }

  @Test
  void reportsEveryDifferenceInOrder() {
    var expected = pages(page("ch01.html"), page("ch02.html"), page("ch03.html"));
    var actual =
        pages(
            page("ch04.html"),
            page("ch03.html"),
            new Baseline.Page("ch02.html", "U", "other", "other", "other", 5, 6));
    assertThat(Baseline.compare(expected, actual))
        .extracting(Baseline.Difference::toString)
        .containsExactly(
            "ch01.html: missing page",
            "ch04.html: unexpected page",
            "ch02.html: title (expected 'T', got 'U')",
            "ch02.html: text",
            "ch02.html: links (2 expected, 5 found)",
            "ch02.html: anchors (3 expected, 6 found)");
  }

  @Test
  void fingerprintsContentPagesAndReadsThemBack() throws Exception {
    Files.writeString(tmp.resolve("index.html"), "<p>not a content page</p>");
    Files.writeString(
        tmp.resolve("ch01.html"),
        "<title>One</title><main id=\"wh-content\"><div class=\"navheader\"><a href=\"x.html\">x</a></div>"
            + "<p id=\"a\">Text</p><p id=\"d5e12\"></p><a href=\"ch02.html\">2</a>"
            + "<a href=\"https://example.invalid/\">ext</a></main>");
    Map<String, Baseline.Page> site = Baseline.extract(tmp);
    assertThat(site).containsOnlyKeys("ch01.html");
    Baseline.Page p = site.get("ch01.html");
    assertThat(p.title()).isEqualTo("One");
    assertThat(p.hrefCount()).isEqualTo(1);
    assertThat(p.idCount()).isEqualTo(1);

    Path file = tmp.resolve("b/site.pages.tsv");
    Baseline.write(site, file);
    assertThat(Baseline.read(file)).isEqualTo(site);
  }
}
