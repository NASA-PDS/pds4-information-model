package io.github.jshughes.webhelp.search;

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
