package io.github.jshughes.webhelp.core;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class JsonTest {
  @Test
  void escapesScriptBreakingCharacters() {
    String input = "a\"b\\c</script>&" + (char) 0x2028 + "\n";
    String expected =
        "\"a\\\"b\\\\c" + "\\" + "u003c/script" + "\\" + "u003e" + "\\" + "u0026" + "\\" + "u2028"
            + "\\n\"";
    assertThat(Json.quote(input)).isEqualTo(expected);
  }
}
