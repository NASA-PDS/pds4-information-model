package io.github.jshughes.webhelp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Argument checks of the library entry point; generation itself is covered by DocsSiteIT. */
class DocsSiteTest {

  @TempDir Path dir;

  @Test
  void inputAndOutputAreRequired() {
    assertThatThrownBy(() -> DocsSite.builder().output(dir).build())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("input");
    assertThatThrownBy(() -> DocsSite.builder().input(dir.resolve("a.xml")).build())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("output");
  }

  @Test
  void unknownThemeIsRejected() {
    assertThatThrownBy(
            () -> DocsSite.builder().input(dir.resolve("a.xml")).output(dir).theme("dark").build())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("classic");
  }

  @Test
  void missingInputFailsWithCheckedExceptionAndWritesNothing() throws Exception {
    Path out = dir.resolve("site");
    var messages = new java.util.ArrayList<DocsSite.Message>();
    DocsSite site =
        DocsSite.builder().input(dir.resolve("missing.xml")).output(out).messages(messages::add).build();
    assertThatThrownBy(site::generate)
        .isInstanceOf(DocsSiteException.class)
        .hasMessageContaining("not found");
    assertThat(messages)
        .anyMatch(m -> m.severity() == DocsSite.Severity.ERROR && m.text().contains("not found"));
    assertThat(out).doesNotExist();
    try (var s = Files.list(dir)) {
      assertThat(s).isEmpty();
    }
  }

  @Test
  void refusesToReplaceAForeignFolder() throws Exception {
    Path out = Files.createDirectories(dir.resolve("site"));
    Files.writeString(out.resolve("keep.txt"), "mine");
    Path in = Files.writeString(dir.resolve("a.xml"), "<book/>");
    var messages = new java.util.ArrayList<DocsSite.Message>();
    DocsSite site = DocsSite.builder().input(in).output(out).messages(messages::add).build();
    assertThatThrownBy(site::generate)
        .isInstanceOf(DocsSiteException.class)
        .hasMessageContaining("Refusing");
    assertThat(messages)
        .anyMatch(m -> m.severity() == DocsSite.Severity.ERROR && m.text().contains("Refusing"));
    assertThat(out.resolve("keep.txt")).hasContent("mine");
  }
}
