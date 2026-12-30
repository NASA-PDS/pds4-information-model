package gov.nasa.pds.docsite.verify;

import static org.assertj.core.api.Assertions.assertThat;

import gov.nasa.pds.docsite.core.Diagnostics;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LinkCheckerTest {
  @TempDir Path tmp;
  Path site;
  final Diagnostics diag = new Diagnostics();

  @BeforeEach
  void createSite() throws Exception {
    site = Files.createDirectories(tmp.resolve("site"));
    Files.writeString(tmp.resolve("outside.html"), "<p id=\"x\">outside the site</p>");
  }

  void page(String name, String body) throws Exception {
    Path p = site.resolve(name);
    Files.createDirectories(p.getParent());
    Files.writeString(p, "<!DOCTYPE html><html><head><title>T</title></head><body>" + body + "</body></html>");
  }

  LinkChecker.Result check() {
    return new LinkChecker().check(site, diag);
  }

  List<String> errors() {
    return diag.messages().stream()
        .filter(m -> m.severity() == Diagnostics.Severity.ERROR)
        .map(m -> m.code() + " | " + m.text() + " | " + m.location())
        .toList();
  }

  @Test
  void acceptsEveryKindOfWorkingLink() throws Exception {
    page(
        "a.html",
        "<h1 id=\"top\">A</h1><a href=\"#top\">1</a><a href=\"b.html\">2</a><a href=\"b.html#old\">3</a>"
            + "<a href=\"b.html?hl=x#new%20id\">4</a><a href=\"sub/c%20d.html\">5</a><a href=\"b.html#\">6</a>"
            + "<a href=\"?hl=x\">7</a><img src=\"i.png\"><object data=\"i.png#frag\"></object>");
    page("b.html", "<a name=\"old\"></a><p id=\"new id\">B</p>");
    page("sub/c d.html", "<a href=\"../a.html#top\">up</a>");
    Files.writeString(site.resolve("i.png"), "");

    assertThat(check()).isEqualTo(new LinkChecker.Result(3, 10, 0));
    assertThat(errors()).isEmpty();
    assertThat(diag.messages())
        .extracting(Diagnostics.Message::text)
        .containsExactly("Checked 10 internal links in 3 pages, 0 broken");
  }

  @Test
  void ignoresEmptyAndExternalLinks() throws Exception {
    page(
        "a.html",
        "<a href=\"\">1</a><a href=\"#\">2</a><a href=\"https://example.invalid/x.html\">3</a>"
            + "<a href=\"mailto:a@example.invalid\">4</a>");
    assertThat(check()).isEqualTo(new LinkChecker.Result(1, 0, 0));
  }

  @Test
  void reportsMissingFilesAnchorsAndLinksOutsideTheSite() throws Exception {
    page(
        "a.html",
        "<a href=\"gone.html#x\">1</a><a href=\"#none\">2</a><a href=\"b.html#none\">3</a>"
            + "<a href=\"../outside.html#x\">4</a><script src=\"gone.js\"></script>");
    page("b.html", "<p id=\"some\">B</p>");

    assertThat(check()).isEqualTo(new LinkChecker.Result(2, 5, 5));
    assertThat(errors())
        .containsExactly(
            "LINK-404 | Broken link to gone.html#x | a.html",
            "LINK-ANCHOR | Missing anchor #none in a.html | a.html",
            "LINK-ANCHOR | Missing anchor #none in b.html | a.html",
            "LINK-404 | Broken link to ../outside.html#x | a.html",
            "LINK-404 | Broken link to gone.js | a.html");
  }

  @Test
  void listsFiftyBrokenLinksThenSummarises() throws Exception {
    page("a.html", "<a href=\"gone.html\">x</a>".repeat(30) + "<a href=\"#none\">y</a>".repeat(25));
    assertThat(check()).isEqualTo(new LinkChecker.Result(1, 55, 55));
    assertThat(errors()).hasSize(51).last().isEqualTo("LINK | 5 further broken link(s) not listed | null");
  }
}
