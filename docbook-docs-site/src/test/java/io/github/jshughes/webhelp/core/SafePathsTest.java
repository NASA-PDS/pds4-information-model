package io.github.jshughes.webhelp.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SafePathsTest {
  @TempDir Path root;

  @Test
  void resolvesInsideRoot() {
    assertThat(SafePaths.resolveWithin(root, "a/b.html")).startsWithRaw(SafePaths.canonical(root));
  }

  @Test
  void rejectsTraversalAndAbsolutePaths() {
    assertThatThrownBy(() -> SafePaths.resolveWithin(root, "../escape.txt"))
        .isInstanceOf(WebHelpException.class);
    assertThatThrownBy(() -> SafePaths.resolveWithin(root, root.getRoot().resolve("etc").toString()))
        .isInstanceOf(WebHelpException.class);
  }

  @Test
  void containment() {
    assertThat(SafePaths.isWithin(root.resolve("x/y"), root)).isTrue();
    assertThat(SafePaths.isWithin(root.getParent(), root)).isFalse();
  }
}
