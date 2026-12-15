package io.github.jshughes.webhelp.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.jshughes.webhelp.core.WebHelpException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ConfigLoaderTest {

  static final Path BASE = Path.of("base").toAbsolutePath();

  static WebHelpConfig yaml(String text) {
    return ConfigLoader.fromYaml(
        new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), BASE, "test");
  }

  @Test
  void defaultsReproduceReference() {
    WebHelpConfig c = ConfigLoader.defaults();
    assertThat(c.chunking.firstSections).isTrue();
    assertThat(c.chunking.sectionDepth).isEqualTo(1);
    assertThat(c.navigation.autolabel).isFalse();
    assertThat(c.navigation.showTitles).isFalse();
    assertThat(c.search.enabled).isTrue();
    assertThat(c.compatibilityAliases).containsExactly("oxygen-main.html");
  }

  @Test
  void projectConfigLoads() {
    WebHelpConfig c = ConfigLoader.load(Path.of("config/webhelp.yaml"));
    assertThat(c.input.getFileName().toString()).isEqualTo("PDS4_PDS_DD_1Q00_core.xml");
    assertThat(c.validation.schema).isTrue();
  }

  @Test
  void resolvesRelativePathsAgainstConfigDirectory() {
    WebHelpConfig c = yaml("input: docs/book.xml\noutput: out\n");
    assertThat(c.input).isEqualTo(BASE.resolve("docs/book.xml"));
    assertThat(c.output).isEqualTo(BASE.resolve("out"));
  }

  @Test
  void readsNestedSectionsAndParams() {
    WebHelpConfig c =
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
        .isInstanceOf(WebHelpException.class)
        .hasMessageContaining("chunkng");
    assertThatThrownBy(() -> yaml("search: {enabled: maybe}\n"))
        .isInstanceOf(WebHelpException.class);
    assertThatThrownBy(() -> yaml("chunking: {sectionDepth: 99}\n"))
        .isInstanceOf(WebHelpException.class);
    assertThatThrownBy(() -> yaml("docbookParams: {\"bad name\": 1}\n"))
        .isInstanceOf(WebHelpException.class);
    assertThatThrownBy(() -> yaml("presentation: {theme: fancy}\n"))
        .isInstanceOf(WebHelpException.class)
        .hasMessageContaining("presentation.theme");
  }

  @Test
  void themeDefaultsToClassic() {
    assertThat(ConfigLoader.defaults().presentation.theme).isEqualTo("classic");
    assertThat(yaml("presentation: {theme: modern}\n").presentation.theme).isEqualTo("modern");
  }

  @Test
  void refusesArbitraryObjectTags() {
    assertThatThrownBy(() -> yaml("title: !!javax.script.ScriptEngineManager [x]\n"))
        .isInstanceOf(WebHelpException.class);
  }
}
