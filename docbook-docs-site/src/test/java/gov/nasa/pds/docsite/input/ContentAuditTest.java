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

import gov.nasa.pds.docsite.core.Diagnostics;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.sf.saxon.s9api.Processor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContentAuditTest {
  @TempDir Path tmp;

  static final String NS = "xmlns=\"http://docbook.org/ns/docbook\" version=\"5.0\"";

  Diagnostics audit(String xml) throws Exception {
    Path doc = tmp.resolve("b.xml");
    Files.writeString(doc, xml);
    Diagnostics d = new Diagnostics();
    new DocBookLoader(new Processor(false), new SecureXml(List.of(tmp), List.of())).load(doc, d);
    return d;
  }

  static List<String> codes(Diagnostics d) {
    return d.messages().stream()
        .filter(m -> m.severity() != Diagnostics.Severity.INFO)
        .map(Diagnostics.Message::code)
        .toList();
  }

  @Test
  void reportsBrokenLinksDuplicateIdsForeignElementsAndMissingResources() throws Exception {
    Diagnostics d =
        audit(
            "<book " + NS + " xmlns:x=\"urn:x\"><title>T</title>"
                + "<chapter xml:id=\"c1\"><title>C</title>"
                + "<para xml:id=\"c1\"><link linkend=\"nope\">x</link><x:foo/></para>"
                + "<mediaobject><imageobject><imagedata fileref=\"img/missing.png\"/>"
                + "</imageobject></mediaobject></chapter></book>");
    assertThat(codes(d))
        .contains("ID-DUPLICATE", "LINK-BROKEN", "INPUT-FOREIGN", "RESOURCE-MISSING");
    assertThat(d.hasErrors()).isTrue();
  }

  @Test
  void rejectsNonDocBook5Root() throws Exception {
    assertThat(codes(audit("<book><title>DocBook 4</title></book>"))).contains("INPUT-NOT-DB5");
  }

  @Test
  void rejectsResourceEscapingSourceDirectory() throws Exception {
    Diagnostics d =
        audit(
            "<article " + NS + "><title>T</title><para><inlinemediaobject><imageobject>"
                + "<imagedata fileref=\"../../etc/x.png\"/></imageobject></inlinemediaobject>"
                + "</para></article>");
    assertThat(codes(d)).contains("RESOURCE-ESCAPE");
  }

  @Test
  void cleanDocumentHasNoProblems() throws Exception {
    Diagnostics d =
        audit(
            "<article " + NS + "><title>T</title><section xml:id=\"s\"><title>S</title>"
                + "<para><xref linkend=\"s\"/></para></section></article>");
    assertThat(codes(d)).isEmpty();
  }

  /** Every message of the audit, in document order, with its location. */
  @Test
  void reportsProblemsInDocumentOrder() throws Exception {
    Files.writeString(tmp.resolve("here.png"), "");
    Diagnostics d =
        audit(
            "<book " + NS + " xmlns:x=\"urn:x\" xmlns:xi=\"http://www.w3.org/2001/XInclude\">\n"
                + "<title>T</title><x:foo/>\n<x:foo/><x:bar/>\n<xi:include href=\"c.xml\"/>\n"
                + "<chapter xml:id=\"c1\"><title>C</title><math xmlns=\"http://www.w3.org/1998/Math/MathML\"/>\n"
                + "<para xml:id=\"c1\"><xref linkend=\"n1\" endterm=\"n2\"/><link linkends=\" c1  n3 n4 \"/>\n"
                + "<imagedata fileref=\"here.png\"/><imagedata fileref=\"http://example.invalid/i.png\"/>\n"
                + "<imagedata fileref=\"../up.png\"/><imagedata fileref=\"no.png\"/></para></chapter></book>");
    assertThat(d.messages().stream().map(m -> m.code() + " | " + m.text() + " | " + m.location()))
        .containsExactly(
            "INPUT-FOREIGN | Element <x:foo> is not DocBook and will not be rendered | b.xml:2",
            "INPUT-FOREIGN | Element <x:bar> is not DocBook and will not be rendered | b.xml:3",
            "INPUT-XINCLUDE | Unexpanded xi:include (XInclude is not processed; pre-assemble the document)"
                + " | b.xml:4",
            "ID-DUPLICATE | Duplicate xml:id \"c1\" | b.xml:6",
            "RESOURCE-ESCAPE | fileref \"../up.png\" points outside the source directory | b.xml:8",
            "RESOURCE-MISSING | fileref \"no.png\" not found | b.xml:8",
            "LINK-BROKEN | <xref linkend=\"n1\"> has no matching xml:id | b.xml:6",
            "LINK-BROKEN | <xref endterm=\"n2\"> has no matching xml:id | b.xml:6",
            "LINK-BROKEN | <link linkends=\"n3\"> has no matching xml:id | b.xml:6",
            "LINK-BROKEN | <link linkends=\"n4\"> has no matching xml:id | b.xml:6",
            "INPUT-SUMMARY | DocBook 5.0 <book>: 11 elements, 1 IDs, 3 links | null");
  }

  @Test
  void limitsRepeatedMessages() throws Exception {
    Diagnostics d =
        audit(
            "<article " + NS + "><title>T</title>"
                + "<para xml:id=\"p\"><xref linkend=\"none\"/></para>".repeat(30)
                + "</article>");
    assertThat(codes(d)).filteredOn("ID-DUPLICATE"::equals).hasSize(25);
    assertThat(codes(d)).filteredOn("LINK-BROKEN"::equals).hasSize(26);
    assertThat(d.messages())
        .extracting(Diagnostics.Message::text)
        .contains("5 further broken link(s) not listed");
  }
}
