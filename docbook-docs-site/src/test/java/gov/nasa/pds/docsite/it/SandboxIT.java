package gov.nasa.pds.docsite.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import gov.nasa.pds.docsite.Generator;
import gov.nasa.pds.docsite.config.SiteConfig;
import gov.nasa.pds.docsite.core.Diagnostics;
import gov.nasa.pds.docsite.core.SiteException;
import gov.nasa.pds.docsite.transform.DocBookTransformer;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * XSLT sandbox: a (malicious or buggy) customisation stylesheet must not be able to read files
 * outside the approved directories or write outside the output directory.
 */
@Tag("integration")
class SandboxIT {
  @TempDir Path tmp;

  Path setup(String extraTemplate) throws Exception {
    Path src = Files.createDirectories(tmp.resolve("src"));
    Files.writeString(
        src.resolve("book.xml"),
        "<article xmlns=\"http://docbook.org/ns/docbook\" version=\"5.0\"><title>T</title>"
            + "<para>Hello</para></article>");
    Files.writeString(tmp.resolve("secret.txt"), "<secret>TOP SECRET</secret>");
    Path xsl = Files.createDirectories(tmp.resolve("custom")).resolve("custom.xsl");
    Files.writeString(
        xsl,
        "<xsl:stylesheet version=\"3.0\" xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\""
            + " xmlns:d=\"http://docbook.org/ns/docbook\">"
            + "<xsl:import href=\"" + DocBookTransformer.BUNDLED_ALIAS + "\"/>"
            + extraTemplate
            + "</xsl:stylesheet>");
    return xsl;
  }

  SiteConfig config(Path xsl) {
    SiteConfig cfg = new SiteConfig();
    cfg.input = tmp.resolve("src/book.xml");
    cfg.output = tmp.resolve("out");
    cfg.presentation.stylesheet = xsl;
    cfg.validation.schema = false;
    return cfg;
  }

  @Test
  void customStylesheetWithinRulesWorks() throws Exception {
    Path xsl = setup("<xsl:template match=\"d:para\"><p class=\"custom\"><xsl:apply-templates/></p></xsl:template>");
    Generator.Result r = new Generator(config(xsl)).generate(new Diagnostics());
    assertThat(Files.readString(r.output().resolve("index.html"))).contains("class=\"custom\"");
  }

  @Test
  void cannotReadOutsideApprovedDirectories() throws Exception {
    String secret = tmp.resolve("secret.txt").toUri().toString();
    Path xsl = setup("<xsl:template match=\"d:para\"><xsl:value-of select=\"document('" + secret + "')\"/></xsl:template>");
    Generator generator = new Generator(config(xsl));
    Diagnostics diag = new Diagnostics();
    assertThatThrownBy(() -> generator.generate(diag))
        .isInstanceOf(SiteException.class)
        .hasMessageContaining("Access denied");
  }

  @Test
  void cannotUseNetworkUris() throws Exception {
    Path xsl = setup("<xsl:template match=\"d:para\"><xsl:value-of select=\"document('http://example.invalid/x.xml')\"/></xsl:template>");
    Generator generator = new Generator(config(xsl));
    Diagnostics diag = new Diagnostics();
    assertThatThrownBy(() -> generator.generate(diag))
        .isInstanceOf(SiteException.class);
  }

  @Test
  void cannotWriteOutsideOutputDirectory() throws Exception {
    Path xsl = setup(
        "<xsl:template match=\"d:para\"><xsl:result-document href=\"../escaped.html\"><p>x</p></xsl:result-document></xsl:template>");
    Generator generator = new Generator(config(xsl));
    Diagnostics diag = new Diagnostics();
    assertThatThrownBy(() -> generator.generate(diag))
        .isInstanceOf(SiteException.class);
    assertThat(tmp.resolve("escaped.html")).doesNotExist();
  }
}
