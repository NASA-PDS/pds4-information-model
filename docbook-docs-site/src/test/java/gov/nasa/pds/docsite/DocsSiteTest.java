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
package gov.nasa.pds.docsite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Argument checks of the library entry point; generation itself is covered by DocsSiteIT. */
class DocsSiteTest {

  @TempDir Path dir;

  @Test
  void inputAndOutputAreRequired() {
    DocsSite.Builder noInput = DocsSite.builder().output(dir);
    assertThatThrownBy(noInput::build)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("input");
    DocsSite.Builder noOutput = DocsSite.builder().input(dir.resolve("a.xml"));
    assertThatThrownBy(noOutput::build)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("output");
  }

  @Test
  void unknownThemeIsRejected() {
    DocsSite.Builder unknownTheme =
        DocsSite.builder().input(dir.resolve("a.xml")).output(dir).theme("dark");
    assertThatThrownBy(unknownTheme::build)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("legacy");
  }

  @Test
  void missingInputFailsWithCheckedExceptionAndWritesNothing() throws Exception {
    Path out = dir.resolve("site");
    var messages = new java.util.ArrayList<DocsSite.Message>();
    DocsSite site =
        DocsSite.builder().input(dir.resolve("missing.xml")).output(out).messages(messages::add).build();
    assertThatThrownBy(site::generate)
        .isInstanceOf(DocsSiteException.class)
        .hasMessageContaining("not found");
    assertThat(messages)
        .anyMatch(m -> m.severity() == DocsSite.Severity.ERROR && m.text().contains("not found"));
    assertThat(out).doesNotExist();
    try (var s = Files.list(dir)) {
      assertThat(s).isEmpty();
    }
  }

  @Test
  void refusesToReplaceAForeignFolder() throws Exception {
    Path out = Files.createDirectories(dir.resolve("site"));
    Files.writeString(out.resolve("keep.txt"), "mine");
    Path in = Files.writeString(dir.resolve("a.xml"), "<book/>");
    var messages = new java.util.ArrayList<DocsSite.Message>();
    DocsSite site = DocsSite.builder().input(in).output(out).messages(messages::add).build();
    assertThatThrownBy(site::generate)
        .isInstanceOf(DocsSiteException.class)
        .hasMessageContaining("Refusing");
    assertThat(messages)
        .anyMatch(m -> m.severity() == DocsSite.Severity.ERROR && m.text().contains("Refusing"));
    assertThat(out.resolve("keep.txt")).hasContent("mine");
  }
}
