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
package gov.nasa.pds.docsite.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

class DocsSiteCliTest {
  @TempDir Path tmp;

  int run(StringWriter err, String... args) {
    CommandLine cl = DocsSiteCli.commandLine();
    cl.setErr(new PrintWriter(err, true));
    return cl.execute(args);
  }

  @Test
  void helpAndVersionSucceed() {
    assertThat(run(new StringWriter(), "help")).isZero();
    assertThat(run(new StringWriter(), "version")).isZero();
    assertThat(run(new StringWriter(), "--version")).isZero();
  }

  @Test
  void allRequiredCommandsExist() {
    assertThat(DocsSiteCli.commandLine().getSubcommands().keySet())
        .contains("validate", "generate", "preview", "clean", "version", "help");
  }

  @Test
  void missingInputIsAUsageError() {
    StringWriter err = new StringWriter();
    assertThat(run(err, "validate", "--input", tmp.resolve("nope.xml").toString()))
        .isEqualTo(DocsSiteCli.USAGE);
    assertThat(err.toString()).contains("not found");
  }

  @Test
  void cleanRefusesUnmarkedDirectory() throws Exception {
    Path dir = Files.createDirectories(tmp.resolve("keep"));
    Files.writeString(dir.resolve("f.txt"), "x");
    assertThat(run(new StringWriter(), "clean", "--output", dir.toString()))
        .isEqualTo(DocsSiteCli.USAGE);
    assertThat(dir.resolve("f.txt")).exists();
  }
}
