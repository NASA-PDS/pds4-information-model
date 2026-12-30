// Copyright 2026, California Institute of Technology ("Caltech").
// U.S. Government sponsorship acknowledged.
//
// All rights reserved.
//
// Redistribution and use in source and binary forms, with or without
// modification, are permitted provided that the following conditions are met:
//
// * Redistributions of source code must retain the above copyright notice,
// this list of conditions and the following disclaimer.
// * Redistributions must reproduce the above copyright notice, this list of
// conditions and the following disclaimer in the documentation and/or other
// materials provided with the distribution.
// * Neither the name of Caltech nor its operating division, the Jet Propulsion
// Laboratory, nor the names of its contributors may be used to endorse or
// promote products derived from this software without specific prior written
// permission.
//
// THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
// AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
// IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
// ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE
// LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
// CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
// SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
// INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
// CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
// ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
// POSSIBILITY OF SUCH DAMAGE.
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
