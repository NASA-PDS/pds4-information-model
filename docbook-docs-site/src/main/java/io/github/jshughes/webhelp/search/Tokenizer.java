package io.github.jshughes.webhelp.search;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Splits text into normalised search terms. The rules are mirrored exactly by {@code tokenize()} in
 * {@code site/search/search.js}:
 *
 * <ol>
 *   <li>remove zero-width characters (U+200B..U+200D, U+FEFF) and lower-case;
 *   <li>a word is a maximal run of letters, digits and underscores;
 *   <li>leading/trailing underscores are trimmed;
 *   <li>when {@code splitIdentifiers} is on, a word containing underscores also yields its parts
 *       ({@code array_2d} → {@code array_2d}, {@code array}, {@code 2d});
 *   <li>stop words and words shorter than {@code minLength} are dropped;
 *   <li>when {@code stemming} is on, each term is reduced with the Porter stemmer.
 * </ol>
 */
public final class Tokenizer {

  /** Default English stop words (also used by the client). */
  public static final List<String> DEFAULT_STOP_WORDS =
      List.of(
          "a", "an", "and", "are", "as", "at", "be", "but", "by", "for", "if", "in", "into", "is",
          "it", "no", "not", "of", "on", "or", "such", "that", "the", "their", "then", "there",
          "these", "they", "this", "to", "was", "will", "with");

  private static final Pattern ZERO_WIDTH = Pattern.compile("[\\u200B-\\u200D\\uFEFF]");
  private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}_]+");

  private final boolean stemming;
  private final boolean splitIdentifiers;
  private final int minLength;
  private final Set<String> stopWords;
  private final PorterStemmer stemmer = new PorterStemmer();

  public Tokenizer(boolean stemming, boolean splitIdentifiers, int minLength, Set<String> stopWords) {
    this.stemming = stemming;
    this.splitIdentifiers = splitIdentifiers;
    this.minLength = minLength;
    this.stopWords = Set.copyOf(stopWords);
  }

  /** Returns the terms of {@code text} in order (duplicates retained). */
  public List<String> tokenize(String text) {
    List<String> out = new ArrayList<>();
    String norm = ZERO_WIDTH.matcher(text).replaceAll("").toLowerCase(Locale.ROOT);
    Matcher m = WORD.matcher(norm);
    while (m.find()) {
      String w = trimUnderscores(m.group());
      if (w.isEmpty()) {
        continue;
      }
      add(w, out);
      if (splitIdentifiers && w.indexOf('_') > 0) {
        for (String part : w.split("_+")) {
          if (!part.isEmpty()) {
            add(part, out);
          }
        }
      }
    }
    return out;
  }

  private void add(String w, List<String> out) {
    if (w.length() < minLength || stopWords.contains(w)) {
      return;
    }
    out.add(stemming ? stemmer.apply(w) : w);
  }

  private static String trimUnderscores(String w) {
    int s = 0;
    int e = w.length();
    while (s < e && w.charAt(s) == '_') {
      s++;
    }
    while (e > s && w.charAt(e - 1) == '_') {
      e--;
    }
    return w.substring(s, e);
  }
}
