package io.github.jshughes.webhelp.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

class WebHelpClassicTest {
  @TempDir Path tmp;

  int run(StringWriter err, String... args) {
    CommandLine cl = WebHelpClassic.commandLine();
    cl.setErr(new PrintWriter(err, true));
    return cl.execute(args);
  }

  @Test
  void helpAndVersionSucceed() {
    assertThat(run(new StringWriter(), "help")).isZero();
    assertThat(run(new StringWriter(), "version")).isZero();
    assertThat(run(new StringWriter(), "--version")).isZero();
  }

  @Test
  void allRequiredCommandsExist() {
    assertThat(WebHelpClassic.commandLine().getSubcommands().keySet())
        .contains("validate", "generate", "preview", "clean", "version", "help");
  }

  @Test
  void missingInputIsAUsageError() {
    StringWriter err = new StringWriter();
    assertThat(run(err, "validate", "--input", tmp.resolve("nope.xml").toString()))
        .isEqualTo(WebHelpClassic.USAGE);
    assertThat(err.toString()).contains("not found");
  }

  @Test
  void cleanRefusesUnmarkedDirectory() throws Exception {
    Path dir = Files.createDirectories(tmp.resolve("keep"));
    Files.writeString(dir.resolve("f.txt"), "x");
    assertThat(run(new StringWriter(), "clean", "--output", dir.toString()))
        .isEqualTo(WebHelpClassic.USAGE);
    assertThat(dir.resolve("f.txt")).exists();
  }
}
