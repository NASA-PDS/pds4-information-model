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
}
