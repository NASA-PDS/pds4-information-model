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
package gov.nasa.pds.docsite.input;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import gov.nasa.pds.docsite.core.Diagnostics;
import gov.nasa.pds.docsite.core.SiteException;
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
        .isInstanceOf(SiteException.class)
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
    assertThatThrownBy(() -> load(doc, tmp)).isInstanceOf(SiteException.class);
  }
}
