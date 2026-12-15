package io.github.jshughes.webhelp.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class TokenizerTest {

  @Test
  void splitsIdentifiersAndRemovesZeroWidthSpaces() {
    Tokenizer t = new Tokenizer(false, true, 1, Set.of());
    assertThat(t.tokenize("Array_​2D :: Byte_Stream"))
        .containsExactly("array_2d", "array", "2d", "byte_stream", "byte", "stream");
  }

  @Test
  void dropsStopWordsAndShortWords() {
    Tokenizer t = new Tokenizer(false, false, 2, Set.copyOf(Tokenizer.DEFAULT_STOP_WORDS));
    assertThat(t.tokenize("The class of a Product x")).containsExactly("class", "product");
  }

  @Test
  void stemsWhenEnabled() {
    Tokenizer t = new Tokenizer(true, false, 1, Set.of());
    assertThat(t.tokenize("Classes attributes")).containsExactly("class", "attribut");
  }

  @Test
  void trimsUnderscoresAndKeepsUnicodeLetters() {
    Tokenizer t = new Tokenizer(false, true, 1, Set.of());
    assertThat(t.tokenize("__private__ Ångström")).containsExactly("private", "ångström");
  }
}
