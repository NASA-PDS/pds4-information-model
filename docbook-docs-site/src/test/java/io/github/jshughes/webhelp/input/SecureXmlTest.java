package io.github.jshughes.webhelp.input;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.jshughes.webhelp.core.Diagnostics;
import io.github.jshughes.webhelp.core.WebHelpException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.sf.saxon.s9api.Processor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** XML External Entity (XXE) and entity-expansion protections. */
class SecureXmlTest {
  @TempDir Path tmp;

  static final String DB =
      "<book xmlns=\"http://docbook.org/ns/docbook\" version=\"5.0\"><title>T</title>";

  DocBookDocument load(Path doc, Path root) {
    SecureXml s = new SecureXml(List.of(root), List.of());
    return new DocBookLoader(new Processor(false), s).load(doc, new Diagnostics());
  }

  @Test
  void refusesEntityOutsideApprovedRoot() throws Exception {
    Path secret = tmp.resolve("secret.txt");
    Files.writeString(secret, "TOP SECRET");
    Path dir = Files.createDirectories(tmp.resolve("doc"));
    Path doc = dir.resolve("book.xml");
    Files.writeString(
        doc,
        "<!DOCTYPE book [<!ENTITY x SYSTEM \""
            + secret.toUri()
            + "\">]>"
            + DB
            + "<para>&x;</para></book>");
    assertThatThrownBy(() -> load(doc, dir))
        .isInstanceOf(WebHelpException.class)
        .hasMessageContaining("not permitted");
  }

  @Test
  void refusesNetworkEntities() throws Exception {
    Path doc = tmp.resolve("book.xml");
    Files.writeString(
        doc,
        "<!DOCTYPE book [<!ENTITY x SYSTEM \"http://example.invalid/x\">]>"
            + DB
            + "<para>&x;</para></book>");
    assertThatThrownBy(() -> load(doc, tmp)).hasMessageContaining("not permitted");
  }

  @Test
  void refusesExternalDtd() throws Exception {
    Path doc = tmp.resolve("book.xml");
    Files.writeString(
        doc, "<!DOCTYPE book SYSTEM \"http://example.invalid/docbook.dtd\">" + DB + "</book>");
    assertThatThrownBy(() -> load(doc, tmp)).hasMessageContaining("not permitted");
  }

  @Test
  void allowsEntityInsideApprovedRoot() throws Exception {
    Files.writeString(tmp.resolve("chapter.ent"), "<para>included</para>");
    Path doc = tmp.resolve("book.xml");
    Files.writeString(
        doc,
        "<!DOCTYPE book [<!ENTITY ch SYSTEM \"chapter.ent\">]>"
            + DB
            + "<chapter><title>C</title>&ch;</chapter></book>");
    assertThat(load(doc, tmp).node().getStringValue()).contains("included");
  }

  @Test
  void limitsEntityExpansion() throws Exception {
    StringBuilder dtd = new StringBuilder("<!DOCTYPE book [<!ENTITY a0 \"lollollollollol\">");
    for (int i = 1; i <= 10; i++) {
      dtd.append("<!ENTITY a").append(i).append(" \"");
      dtd.append(("&a" + (i - 1) + ";").repeat(10)).append("\">");
    }
    dtd.append("]>");
    Path doc = tmp.resolve("bomb.xml");
    Files.writeString(doc, dtd + DB + "<para>&a10;</para></book>");
    assertThatThrownBy(() -> load(doc, tmp)).isInstanceOf(WebHelpException.class);
  }
}
