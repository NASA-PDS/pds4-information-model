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
package gov.nasa.pds.docsite.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import gov.nasa.pds.docsite.core.SiteException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ConfigLoaderTest {

  static final Path BASE = Path.of("base").toAbsolutePath();

  static SiteConfig yaml(String text) {
    return ConfigLoader.fromYaml(
        new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), BASE, "test");
  }

  @Test
  void defaultsReproduceReference() {
    SiteConfig c = ConfigLoader.defaults();
    assertThat(c.chunking.firstSections).isTrue();
    assertThat(c.chunking.sectionDepth).isEqualTo(1);
    assertThat(c.navigation.autolabel).isFalse();
    assertThat(c.navigation.showTitles).isFalse();
    assertThat(c.search.enabled).isTrue();
    assertThat(c.compatibilityAliases).containsExactly("oxygen-main.html");
  }

  @Test
  void projectConfigLoads() {
    SiteConfig c = ConfigLoader.load(Path.of("config/site.yaml"));
    assertThat(c.input.getFileName().toString()).isEqualTo("PDS4_PDS_DD_1Q00_core.xml");
    assertThat(c.validation.schema).isTrue();
  }

  @Test
  void resolvesRelativePathsAgainstConfigDirectory() {
    SiteConfig c = yaml("input: docs/book.xml\noutput: out\n");
    assertThat(c.input).isEqualTo(BASE.resolve("docs/book.xml"));
    assertThat(c.output).isEqualTo(BASE.resolve("out"));
  }

  @Test
  void readsNestedSectionsAndParams() {
    SiteConfig c =
        yaml(
            "chunking: {sectionDepth: 2, firstSections: false}\n"
                + "search: {stemming: false, stopWords: [a, b]}\n"
                + "docbookParams: {toc.section.depth: 3}\n");
    assertThat(c.chunking.sectionDepth).isEqualTo(2);
    assertThat(c.chunking.firstSections).isFalse();
    assertThat(c.search.stemming).isFalse();
    assertThat(c.search.stopWords).containsExactly("a", "b");
    assertThat(c.docbookParams).containsEntry("toc.section.depth", "3");
  }

  @Test
  void rejectsUnknownKeysAndBadTypes() {
    assertThatThrownBy(() -> yaml("chunkng: {}\n"))
        .isInstanceOf(SiteException.class)
        .hasMessageContaining("chunkng");
    assertThatThrownBy(() -> yaml("search: {enabled: maybe}\n"))
        .isInstanceOf(SiteException.class);
    assertThatThrownBy(() -> yaml("chunking: {sectionDepth: 99}\n"))
        .isInstanceOf(SiteException.class);
    assertThatThrownBy(() -> yaml("docbookParams: {\"bad name\": 1}\n"))
        .isInstanceOf(SiteException.class);
    assertThatThrownBy(() -> yaml("presentation: {theme: fancy}\n"))
        .isInstanceOf(SiteException.class)
        .hasMessageContaining("presentation.theme");
  }

  @Test
  void themeDefaultsToLegacy() {
    assertThat(ConfigLoader.defaults().presentation.theme).isEqualTo("legacy");
    assertThat(yaml("presentation: {theme: modern}\n").presentation.theme).isEqualTo("modern");
  }

  @Test
  void refusesArbitraryObjectTags() {
    assertThatThrownBy(() -> yaml("title: !!javax.script.ScriptEngineManager [x]\n"))
        .isInstanceOf(SiteException.class);
  }
}
