package gov.nasa.pds.docsite.core;

import java.io.IOException;
import java.io.Writer;
import java.util.List;

/**
 * Minimal JSON string encoding for generated data files. Output is also safe to embed in a
 * {@code <script>} file: {@code <}, {@code >}, {@code &}, U+2028 and U+2029 are escaped.
 */
public final class Json {

  private Json() {}

  /** Returns {@code s} as a quoted JSON string literal. */
  public static String quote(String s) {
    StringBuilder sb = new StringBuilder(s.length() + 2);
    sb.append('"');
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case '"' -> sb.append("\\\"");
        case '\\' -> sb.append("\\\\");
        case '\n' -> sb.append("\\n");
        case '\r' -> sb.append("\\r");
        case '\t' -> sb.append("\\t");
        case '<' -> sb.append("\\u003c");
        case '>' -> sb.append("\\u003e");
        case '&' -> sb.append("\\u0026");
        case '\u2028' -> sb.append("\\u2028");
        case '\u2029' -> sb.append("\\u2029");
        default -> {
          if (c < 0x20) {
            sb.append(String.format("\\u%04x", (int) c));
          } else {
            sb.append(c);
          }
        }
      }
    }
    return sb.append('"').toString();
  }

  /** Writes a JSON array of strings. */
  public static void writeStringArray(Writer w, List<String> values) throws IOException {
    w.write('[');
    for (int i = 0; i < values.size(); i++) {
      if (i > 0) {
        w.write(',');
      }
      w.write(quote(values.get(i)));
    }
    w.write(']');
  }
}
