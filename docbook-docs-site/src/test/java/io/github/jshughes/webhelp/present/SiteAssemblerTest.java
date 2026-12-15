package io.github.jshughes.webhelp.present;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class SiteAssemblerTest {

  static final Path SITE = Path.of("src/main/resources/site");

  /** Every file under src/main/resources/site is listed in the manifest and vice versa. */
  @Test
  void manifestMatchesStaticFiles() throws Exception {
    List<String> onDisk;
    try (Stream<Path> s = Files.walk(SITE)) {
      onDisk =
          s.filter(Files::isRegularFile)
              .map(p -> SITE.relativize(p).toString().replace('\\', '/'))
              .filter(p -> !p.equals("manifest.txt"))
              .sorted()
              .toList();
    }
    assertThat(SiteAssembler.staticFiles()).containsExactlyInAnyOrderElementsOf(onDisk);
  }

  /** Architectural constraint: no Oxygen-derived names or strings in shipped site resources. */
  @Test
  void staticFilesContainNoOxygenMaterial() throws Exception {
    for (String f : SiteAssembler.staticFiles()) {
      String text = Files.readString(SITE.resolve(f)).toLowerCase(Locale.ROOT);
      assertThat(text).as(f).doesNotContain("oxygen").doesNotContain("syncro");
    }
  }
}
