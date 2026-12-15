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
package gov.nasa.pds.docsite.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OutputMarkerTest {
  @TempDir Path tmp;

  @Test
  void refusesToOverwriteOrDeleteForeignDirectory() throws Exception {
    Path dir = tmp.resolve("precious");
    Files.createDirectories(dir);
    Files.writeString(dir.resolve("data.txt"), "keep me");
    assertThatThrownBy(() -> OutputMarker.prepareOutputDirectory(dir))
        .isInstanceOf(SiteException.class);
    assertThatThrownBy(() -> OutputMarker.deleteGeneratedDirectory(dir))
        .isInstanceOf(SiteException.class);
    assertThat(dir.resolve("data.txt")).exists();
  }

  @Test
  void cleansGeneratedDirectory() throws Exception {
    Path dir = tmp.resolve("site");
    OutputMarker.prepareOutputDirectory(dir);
    Files.writeString(dir.resolve("index.html"), "x");
    OutputMarker.write(dir, "test");
    OutputMarker.prepareOutputDirectory(dir);
    assertThat(dir).isEmptyDirectory();
    OutputMarker.write(dir, "test");
    assertThat(OutputMarker.deleteGeneratedDirectory(dir)).isTrue();
    assertThat(dir).doesNotExist();
  }

  @Test
  void acceptsTheLegacyMarker() throws Exception {
    Path dir = tmp.resolve("old-site");
    Files.createDirectories(dir);
    Files.writeString(dir.resolve(OutputMarker.LEGACY_NAME), "old");
    Files.writeString(dir.resolve("index.html"), "x");
    assertThat(OutputMarker.isGenerated(dir)).isTrue();
    OutputMarker.prepareOutputDirectory(dir);
    assertThat(dir).isEmptyDirectory();
    OutputMarker.write(dir, "test");
    assertThat(dir.resolve(OutputMarker.NAME)).isRegularFile();
  }
}
