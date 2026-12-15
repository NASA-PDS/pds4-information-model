package io.github.jshughes.webhelp.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.jshughes.webhelp.DocsSite;
import io.github.jshughes.webhelp.DocsSiteException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The library entry point LDDTool's {@code --docs} uses: a successful build, invalid input, and
 * two runs in the same JVM (LDDTool's Cucumber tests run it repeatedly).
 */
@Tag("integration")
class DocsSiteIT {

  static final Path BOOK = Path.of("tests/fixtures/synthetic/book.xml");

  @TempDir Path dir;

  @Test
  void buildsTheSiteAndReportsMessages() throws Exception {
    Path out = dir.resolve("docs");
    List<DocsSite.Message> messages = new ArrayList<>();
    DocsSite.Result r =
        DocsSite.builder()
            .input(BOOK)
            .output(out)
            .title("Library Test")
            .theme("modern")
            .messages(messages::add)
            .build()
            .generate();

    assertThat(r.output()).isEqualTo(out.toAbsolutePath().normalize());
    assertThat(r.pages()).isGreaterThan(5);
    assertThat(out.resolve("index.html")).isRegularFile();
    assertThat(out.resolve("search/index-data.js")).isRegularFile();
    assertThat(out.resolve(".webhelp-classic")).isRegularFile();
    String index = Files.readString(out.resolve("index.html"));
    assertThat(index).contains("css/theme-modern.css").contains("Library Test");
    assertThat(messages).extracting(DocsSite.Message::code).contains("DONE");
    assertThat(messages).noneMatch(m -> m.severity() == DocsSite.Severity.ERROR);
    assertNoTemporaryFolders();
  }

  @Test
  void invalidInputFailsAndKeepsTheEarlierSite() throws Exception {
    Path out = dir.resolve("docs");
    DocsSite.builder().input(BOOK).output(out).build().generate();
    String before = Files.readString(out.resolve("index.html"));

    Path bad = Files.writeString(dir.resolve("bad.xml"), "<book xmlns='http://docbook.org/ns/docbook'>");
    List<DocsSite.Message> messages = new ArrayList<>();
    DocsSite site = DocsSite.builder().input(bad).output(out).messages(messages::add).build();

    assertThatThrownBy(site::generate).isInstanceOf(DocsSiteException.class);
    assertThat(messages).anyMatch(m -> m.severity() == DocsSite.Severity.ERROR);
    assertThat(Files.readString(out.resolve("index.html"))).isEqualTo(before);
    assertNoTemporaryFolders();
  }

  @Test
  void runsTwiceInOneJvmAndReplacesTheSite() throws Exception {
    Path out = dir.resolve("docs");
    DocsSite site = DocsSite.builder().input(BOOK).output(out).build();
    DocsSite.Result first = site.generate();
    Files.writeString(out.resolve("stale.html"), "left over");

    DocsSite.Result second = site.generate();

    assertThat(second.pages()).isEqualTo(first.pages());
    assertThat(out.resolve("stale.html")).doesNotExist();
    assertThat(out.resolve("index.html")).isRegularFile();
    assertNoTemporaryFolders();
  }

  private void assertNoTemporaryFolders() throws Exception {
    try (var s = Files.list(dir)) {
      assertThat(s.map(p -> p.getFileName().toString())).noneMatch(n -> n.contains(".tmp-"));
    }
  }
}
