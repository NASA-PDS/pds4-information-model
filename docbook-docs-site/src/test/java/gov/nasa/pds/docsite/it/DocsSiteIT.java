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

import gov.nasa.pds.docsite.DocsSite;
import gov.nasa.pds.docsite.DocsSiteException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The library entry point LDDTool's {@code --docs} uses: a successful build, invalid input, and
 * two runs in the same JVM (LDDTool's Cucumber tests run it repeatedly).
 */
@Tag("integration")
class DocsSiteIT {

  static final Path BOOK = Path.of("tests/fixtures/synthetic/book.xml");

  @TempDir Path dir;

  @Test
  void buildsTheSiteAndReportsMessages() throws Exception {
    Path out = dir.resolve("docs");
    List<DocsSite.Message> messages = new ArrayList<>();
    DocsSite.Result r =
        DocsSite.builder()
            .input(BOOK)
            .output(out)
            .title("Library Test")
            .theme("modern")
            .messages(messages::add)
            .build()
            .generate();

    assertThat(r.output()).isEqualTo(out.toAbsolutePath().normalize());
    assertThat(r.pages()).isGreaterThan(5);
    assertThat(out.resolve("index.html")).isRegularFile();
    assertThat(out.resolve("search/index-data.js")).isRegularFile();
    assertThat(out.resolve(".docs-site")).isRegularFile();
    String index = Files.readString(out.resolve("index.html"));
    assertThat(index).contains("css/theme-modern.css").contains("Library Test");
    assertThat(messages).extracting(DocsSite.Message::code).contains("DONE");
    assertThat(messages).noneMatch(m -> m.severity() == DocsSite.Severity.ERROR);
    assertNoTemporaryFolders();
  }

  @Test
  void invalidInputFailsAndKeepsTheEarlierSite() throws Exception {
    Path out = dir.resolve("docs");
    DocsSite.builder().input(BOOK).output(out).build().generate();
    String before = Files.readString(out.resolve("index.html"));

    Path bad = Files.writeString(dir.resolve("bad.xml"), "<book xmlns='http://docbook.org/ns/docbook'>");
    List<DocsSite.Message> messages = new ArrayList<>();
    DocsSite site = DocsSite.builder().input(bad).output(out).messages(messages::add).build();

    assertThatThrownBy(site::generate).isInstanceOf(DocsSiteException.class);
    assertThat(messages).anyMatch(m -> m.severity() == DocsSite.Severity.ERROR);
    assertThat(Files.readString(out.resolve("index.html"))).isEqualTo(before);
    assertNoTemporaryFolders();
  }

  @Test
  void runsTwiceInOneJvmAndReplacesTheSite() throws Exception {
    Path out = dir.resolve("docs");
    DocsSite site = DocsSite.builder().input(BOOK).output(out).build();
    DocsSite.Result first = site.generate();
    Files.writeString(out.resolve("stale.html"), "left over");

    DocsSite.Result second = site.generate();

    assertThat(second.pages()).isEqualTo(first.pages());
    assertThat(out.resolve("stale.html")).doesNotExist();
    assertThat(out.resolve("index.html")).isRegularFile();
    assertNoTemporaryFolders();
  }

  private void assertNoTemporaryFolders() throws Exception {
    try (var s = Files.list(dir)) {
      assertThat(s.map(p -> p.getFileName().toString())).noneMatch(n -> n.contains(".tmp-"));
    }
  }
}
