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
package gov.nasa.pds.docsite.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Verifies the stemmer against Martin Porter's published vocabulary (voc.txt) and expected output
 * (output.txt) from https://tartarus.org/martin/PorterStemmer/ (23,531 words).
 */
class PorterStemmerTest {

  static List<String> lines(String name) throws IOException {
    try (InputStream in = PorterStemmerTest.class.getResourceAsStream("/porter/" + name)) {
      assertThat(in).as(name).isNotNull();
      return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
    }
  }

  @Test
  void matchesPublishedVocabulary() throws IOException {
    List<String> voc = lines("voc.txt");
    List<String> expected = lines("output.txt");
    assertThat(voc).hasSameSizeAs(expected).hasSizeGreaterThan(20_000);
    PorterStemmer s = new PorterStemmer();
    List<String> failures = new ArrayList<>();
    for (int i = 0; i < voc.size(); i++) {
      String got = s.apply(voc.get(i));
      if (!got.equals(expected.get(i))) {
        failures.add(voc.get(i) + " -> " + got + " (expected " + expected.get(i) + ")");
      }
    }
    assertThat(failures).isEmpty();
  }

  @Test
  void typicalWords() {
    assertThat(PorterStemmer.stem("classes")).isEqualTo("class");
    assertThat(PorterStemmer.stem("attributes")).isEqualTo("attribut");
    assertThat(PorterStemmer.stem("attribute")).isEqualTo("attribut");
    assertThat(PorterStemmer.stem("relational")).isEqualTo("relat");
    assertThat(PorterStemmer.stem("at")).isEqualTo("at");
  }
}
