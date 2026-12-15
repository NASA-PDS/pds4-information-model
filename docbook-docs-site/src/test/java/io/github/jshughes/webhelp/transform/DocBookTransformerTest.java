package io.github.jshughes.webhelp.transform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class DocBookTransformerTest {

  @Test
  void resolvesRelativeReferencesInsideJarUris() throws Exception {
    String base = "jar:file:/opt/w/lib/webhelp-modern.jar!/docbook-xsl-1.79.2/xhtml/chunk.xsl";
    assertThat(DocBookTransformer.resolveAgainst(base, "../common/l10n.xml"))
        .isEqualTo("jar:file:/opt/w/lib/webhelp-modern.jar!/docbook-xsl-1.79.2/common/l10n.xml");
  }

  @Test
  void refusesEscapingTheArchiveRoot() {
    String base = "jar:file:/opt/w/lib/webhelp-modern.jar!/xslt/webhelp.xsl";
    assertThatThrownBy(() -> DocBookTransformer.resolveAgainst(base, "../../../etc/passwd"))
        .hasMessageContaining("escapes");
  }

  @Test
  void resolvesFileUris() throws Exception {
    assertThat(DocBookTransformer.resolveAgainst("file:/a/b/c.xsl", "../d.xml")).isEqualTo("file:/a/d.xml");
  }
}
