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
package gov.nasa.pds.docsite.present;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * The site stylesheets are driven by design tokens (docs/architecture/css-tokens.md): a theme
 * changes the look by overriding {@code --wh-*} custom properties. These checks keep that true as
 * the CSS evolves, and check the {@code modern} theme's colour pairs against WCAG AA.
 */
class CssTokensTest {

  static final Path CSS = Path.of("src/main/resources/site/css");
  static final Path TOKENS_DOC = Path.of("docs/architecture/css-tokens.md");
  static final List<String> FILES = List.of("site.css", "print.css", "theme-modern.css");

  static final Pattern ROOT_BLOCK = Pattern.compile(":root\\s*\\{(.*?)\\n}", Pattern.DOTALL);
  static final Pattern TOKEN_DECL = Pattern.compile("(--wh-[a-z0-9-]+)\\s*:\\s*([^;]+);");
  static final Pattern TOKEN_USE = Pattern.compile("var\\((--wh-[a-z0-9-]+)\\)");
  static final Pattern COLOUR =
      Pattern.compile(
          "#[0-9a-fA-F]{3,8}\\b|\\b(?:rgb|rgba|hsl|hsla)\\("
              + "|(?<![-\\w])(?:navy|white|black|red|blue|green|gray|grey|silver|yellow)(?![-\\w])");
  static final Pattern ABSOLUTE_TYPE = Pattern.compile("(?:font-size|line-height)\\s*:\\s*[0-9.]+(?:px|pt)");
  static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
  static final Pattern TOKEN_LINE = Pattern.compile("^\\s*--wh-[a-z0-9-]+\\s*:");
  static final Pattern DARK_CHOSEN =
      Pattern.compile(":root\\[data-wh-color-scheme=\"dark\"\\]\\s*\\{(.*?)\\n\\s*}", Pattern.DOTALL);
  static final Pattern DARK_SYSTEM =
      Pattern.compile(
          "prefers-color-scheme: dark\\)\\s*\\{\\s*:root:not\\(\\[data-wh-color-scheme=\"light\"\\]\\)\\s*\\{(.*?)\\n\\s*}",
          Pattern.DOTALL);

  static String css(String name) throws Exception {
    return COMMENT.matcher(Files.readString(CSS.resolve(name))).replaceAll("");
  }

  /** Token declarations in a file's :root block (empty map when the file has none). */
  static Map<String, String> tokens(String file) throws Exception {
    Map<String, String> tokens = new LinkedHashMap<>();
    Matcher root = ROOT_BLOCK.matcher(css(file));
    if (root.find()) {
      Matcher m = TOKEN_DECL.matcher(root.group(1));
      while (m.find()) {
        tokens.put(m.group(1), m.group(2).trim());
      }
    }
    return tokens;
  }

  static Set<String> declared() throws Exception {
    Set<String> all = new LinkedHashSet<>(tokens("site.css").keySet());
    all.addAll(tokens("theme-modern.css").keySet());
    return all;
  }

  /**
   * Rules outside the :root block use tokens, not literal colours or absolute type sizes. Token
   * declarations themselves (scheme and breakpoint overrides such as the dark block) may hold
   * literals.
   */
  @Test
  void rulesUseTokensNotLiterals() throws Exception {
    assertThat(tokens("site.css")).as("site.css :root token block").isNotEmpty();
    for (String file : FILES) {
      String rules = ROOT_BLOCK.matcher(css(file)).replaceFirst("");
      List<String> offending = new ArrayList<>();
      for (String line : rules.split("\n")) {
        if (TOKEN_LINE.matcher(line).find()) {
          continue;
        }
        if (COLOUR.matcher(line).find() || ABSOLUTE_TYPE.matcher(line).find()) {
          offending.add(line.trim());
        }
      }
      assertThat(offending).as(file + ": literal colour or type size outside :root").isEmpty();
    }
  }

  /** Every var(--wh-*) used is declared, so a typo cannot silently drop a declaration. */
  @Test
  void everyUsedTokenIsDeclared() throws Exception {
    Set<String> declared = declared();
    for (String file : FILES) {
      Matcher m = TOKEN_USE.matcher(css(file));
      while (m.find()) {
        assertThat(declared).as(file + " uses an undeclared token").contains(m.group(1));
      }
    }
  }

  /** Every declared token is documented in css-tokens.md (the public customisation surface). */
  @Test
  void everyTokenIsDocumented() throws Exception {
    String doc = Files.readString(TOKENS_DOC);
    for (String token : declared()) {
      assertThat(doc).as("css-tokens.md documents " + token).contains("`" + token + "`");
    }
  }

  // ------------------------------------------------------------ dark colour scheme (modern)

  static Map<String, String> declarations(Pattern block) throws Exception {
    Matcher b = block.matcher(css("theme-modern.css"));
    assertThat(b.find()).as("dark block " + block).isTrue();
    Map<String, String> tokens = new LinkedHashMap<>();
    Matcher m = TOKEN_DECL.matcher(b.group(1));
    while (m.find()) {
      tokens.put(m.group(1), m.group(2).trim());
    }
    return tokens;
  }

  /** Light tokens as the modern theme sees them: legacy, then the modern overrides. */
  static Map<String, String> modernLight() throws Exception {
    Map<String, String> t = new LinkedHashMap<>(tokens("site.css"));
    t.putAll(tokens("theme-modern.css"));
    return t;
  }

  static Map<String, String> modernDark() throws Exception {
    Map<String, String> t = modernLight();
    t.putAll(declarations(DARK_CHOSEN));
    return t;
  }

  /** The reader's Dark choice and the system dark preference apply the same tokens. */
  @Test
  void darkBlocksAreIdentical() throws Exception {
    assertThat(declarations(DARK_CHOSEN)).isNotEmpty().isEqualTo(declarations(DARK_SYSTEM));
  }

  /** No light colour survives in dark mode: every colour or icon token has a dark value. */
  @Test
  void darkOverridesEveryColourAndIconToken() throws Exception {
    Map<String, String> dark = declarations(DARK_CHOSEN);
    List<String> missing = new ArrayList<>();
    modernLight().forEach((name, value) -> {
      boolean colourOrIcon = COLOUR.matcher(value).find() || value.startsWith("url(");
      if (colourOrIcon && !dark.containsKey(name)) {
        missing.add(name + " = " + (value.length() > 40 ? value.substring(0, 40) + "..." : value));
      }
    });
    assertThat(missing).as("tokens without a dark value").isEmpty();
  }

  // ---------------------------------------------------------------- contrast (modern theme)

  /** Text pairs need 4.5:1 (WCAG 1.4.3); focus rings and control borders 3:1 (1.4.11). */
  static final String[][] MODERN_PAIRS = {
    {"text", "bg", "4.5"},
    {"text", "header-bg", "4.5"},
    {"muted", "bg", "4.5"},
    {"muted", "header-bg", "4.5"},
    {"separator", "header-bg", "4.5"},
    {"tab-text", "header-bg", "4.5"},
    {"tab-selected-text", "accent", "4.5"},
    {"toc-text", "bg", "4.5"},
    {"toc-text", "selected-bg", "4.5"},
    {"result-group-text", "bg", "4.5"},
    {"link", "bg", "4.5"},
    {"link-visited", "bg", "4.5"},
    {"link-hover", "bg", "4.5"},
    {"link", "table-stripe", "4.5"},
    {"link-visited", "table-stripe", "4.5"},
    {"link", "note-bg", "4.5"},
    {"title-text", "bg", "4.5"},
    {"text", "table-head-bg", "4.5"},
    {"text", "table-stripe", "4.5"},
    {"table-label", "bg", "4.5"},
    {"table-label", "table-stripe", "4.5"},
    {"table-label", "table-head-bg", "4.5"},
    {"text", "code-bg", "4.5"},
    {"text", "highlight", "4.5"},
    {"text", "note-bg", "4.5"},
    {"text", "tip-bg", "4.5"},
    {"text", "important-bg", "4.5"},
    {"text", "warning-bg", "4.5"},
    {"focus", "bg", "3"},
    {"focus", "header-bg", "3"},
    {"input-border", "bg", "3"},
    {"toc-text", "hover-bg", "4.5"},
    {"link", "hover-bg", "4.5"},
  };

  @Test
  void modernColoursMeetWcagAa() throws Exception {
    assertThat(contrastFailures(modernLight())).isEmpty();
  }

  @Test
  void modernDarkColoursMeetWcagAa() throws Exception {
    assertThat(contrastFailures(modernDark())).isEmpty();
  }

  static List<String> contrastFailures(Map<String, String> modern) {
    List<String> failures = new ArrayList<>();
    for (String[] pair : MODERN_PAIRS) {
      double ratio = contrast(colour(modern, "--wh-" + pair[0]), colour(modern, "--wh-" + pair[1]));
      if (ratio < Double.parseDouble(pair[2])) {
        failures.add(String.format("%s on %s: %.2f:1 < %s:1", pair[0], pair[1], ratio, pair[2]));
      }
    }
    return failures;
  }

  /** Resolves a token to an sRGB colour, following var() references. */
  static int[] colour(Map<String, String> tokens, String name) {
    String v = tokens.get(name);
    assertThat(v).as("token " + name).isNotNull();
    Matcher ref = Pattern.compile("var\\((--wh-[a-z0-9-]+)\\)").matcher(v);
    if (ref.matches()) {
      return colour(tokens, ref.group(1));
    }
    if (v.equals("navy")) {
      return new int[] {0, 0, 0x80};
    }
    assertThat(v).as(name + " is a hex colour").matches("#[0-9a-fA-F]{3}|#[0-9a-fA-F]{6}");
    String h = v.length() == 4 ? "" + v.charAt(1) + v.charAt(1) + v.charAt(2) + v.charAt(2) + v.charAt(3) + v.charAt(3) : v.substring(1);
    return new int[] {
      Integer.parseInt(h.substring(0, 2), 16), Integer.parseInt(h.substring(2, 4), 16), Integer.parseInt(h.substring(4, 6), 16)
    };
  }

  static double contrast(int[] a, int[] b) {
    double la = luminance(a);
    double lb = luminance(b);
    return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
  }

  static double luminance(int[] c) {
    double[] l = new double[3];
    for (int i = 0; i < 3; i++) {
      double s = c[i] / 255.0;
      l[i] = s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }
    return 0.2126 * l[0] + 0.7152 * l[1] + 0.0722 * l[2];
  }
}
