package io.github.jshughes.webhelp.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OutputMarkerTest {
  @TempDir Path tmp;

  @Test
  void refusesToOverwriteOrDeleteForeignDirectory() throws Exception {
    Path dir = tmp.resolve("precious");
    Files.createDirectories(dir);
    Files.writeString(dir.resolve("data.txt"), "keep me");
    assertThatThrownBy(() -> OutputMarker.prepareOutputDirectory(dir))
        .isInstanceOf(WebHelpException.class);
    assertThatThrownBy(() -> OutputMarker.deleteGeneratedDirectory(dir))
        .isInstanceOf(WebHelpException.class);
    assertThat(dir.resolve("data.txt")).exists();
  }

  @Test
  void cleansGeneratedDirectory() throws Exception {
    Path dir = tmp.resolve("site");
    OutputMarker.prepareOutputDirectory(dir);
    Files.writeString(dir.resolve("index.html"), "x");
    OutputMarker.write(dir, "test");
    OutputMarker.prepareOutputDirectory(dir);
    assertThat(dir).isEmptyDirectory();
    OutputMarker.write(dir, "test");
    assertThat(OutputMarker.deleteGeneratedDirectory(dir)).isTrue();
    assertThat(dir).doesNotExist();
  }
}
