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
package gov.nasa.pds.docsite.verify;

import gov.nasa.pds.docsite.core.SafePaths;
import gov.nasa.pds.docsite.core.SiteException;
import gov.nasa.pds.docsite.transform.TocEntry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * Table-of-contents fingerprint: one line per entry, {@code depth<TAB>href<TAB>title}, in
 * document order. Extracted from the Oxygen-built reference site's {@code index.html} ({@code #tree})
 * or from a generated {@link TocEntry} tree.
 */
public final class TocBaseline {

  private TocBaseline() {}

  /** Reads the TOC tree from the Oxygen-built reference site's index.html. */
  public static List<String> fromReferenceIndex(Path indexHtml) {
    try {
      Document doc = Jsoup.parse(indexHtml.toFile(), "UTF-8");
      Element tree = doc.selectFirst("#tree > ul");
      if (tree == null) {
        throw new SiteException("No #tree in " + indexHtml);
      }
      List<String> out = new ArrayList<>();
      walk(tree, 1, out);
      return out;
    } catch (IOException e) {
      throw new SiteException("Cannot read " + indexHtml, e);
    }
  }

  private static void walk(Element ul, int depth, List<String> out) {
    for (Element li : ul.children()) {
      if (!"li".equals(li.tagName())) {
        continue;
      }
      Element a = li.selectFirst(":scope > span > a");
      if (a != null) {
        out.add(line(depth, a.attr("href"), a.text()));
      }
      Element sub = li.selectFirst(":scope > ul");
      if (sub != null) {
        walk(sub, depth + 1, out);
      }
    }
  }

  /** Flattens a generated TOC (excluding the root). */
  public static List<String> fromToc(TocEntry root) {
    List<String> out = new ArrayList<>();
    for (TocEntry e : root.descendants()) {
      out.add(line(e.depth(), e.href(), e.title()));
    }
    return out;
  }

  /** Reads {@code js/toc-data.js} of a generated site. */
  public static List<String> fromTocData(Path tocDataJs) {
    try {
      String js = Files.readString(tocDataJs, StandardCharsets.UTF_8);
      int start = js.indexOf("window.WH_TOC=");
      int end = js.indexOf(";\nwindow.WH_OPTIONS");
      if (start < 0 || end < 0) {
        throw new SiteException("Unrecognised toc-data.js");
      }
      return MiniJson.flattenToc(js.substring(start + "window.WH_TOC=".length(), end));
    } catch (IOException e) {
      throw new SiteException("Cannot read " + tocDataJs, e);
    }
  }

  static String line(int depth, String href, String title) {
    return depth + "\t" + href + "\t" + title.replace('\u200B', ' ').replaceAll("\\s+", " ").trim();
  }

  public static void write(List<String> lines, Path out) {
    try {
      Files.createDirectories(SafePaths.parent(out));
      List<String> all = new ArrayList<>();
      all.add("# docbook-docs-site TOC baseline v1: depth<TAB>href<TAB>title");
      all.addAll(lines);
      // Always LF, so baselines are identical on every platform.
      Files.writeString(out, String.join("\n", all) + "\n", StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new SiteException("Cannot write " + out, e);
    }
  }

  public static List<String> read(Path in) {
    try {
      return Files.readAllLines(in, StandardCharsets.UTF_8).stream()
          .filter(l -> !l.isBlank() && !l.startsWith("#"))
          .toList();
    } catch (IOException e) {
      throw new SiteException("Cannot read " + in, e);
    }
  }

  /** Minimal parser for the nested-array TOC literal written by SiteAssembler. */
  static final class MiniJson {
    private final String s;
    private int i;

    private MiniJson(String s) {
      this.s = s;
    }

    static List<String> flattenToc(String literal) {
      MiniJson p = new MiniJson(literal.trim());
      List<String> out = new ArrayList<>();
      p.entry(0, out);
      return out;
    }

    private void entry(int depth, List<String> out) {
      expect('[');
      String href = string();
      expect(',');
      String title = string();
      if (depth > 0) {
        out.add(line(depth, href, title));
      }
      skipWs();
      if (s.charAt(i) == ',') {
        i++;
        expect('[');
        skipWs();
        while (s.charAt(i) != ']') {
          entry(depth + 1, out);
          skipWs();
          if (s.charAt(i) == ',') {
            i++;
          }
          skipWs();
        }
        i++;
      }
      expect(']');
    }

    private String string() {
      skipWs();
      expect('"');
      StringBuilder sb = new StringBuilder();
      while (s.charAt(i) != '"') {
        char c = s.charAt(i++);
        if (c == '\\') {
          char n = s.charAt(i++);
          switch (n) {
            case 'n' -> sb.append('\n');
            case 't' -> sb.append('\t');
            case 'r' -> sb.append('\r');
            case 'u' -> {
              sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
              i += 4;
            }
            default -> sb.append(n);
          }
        } else {
          sb.append(c);
        }
      }
      i++;
      return sb.toString();
    }

    private void expect(char c) {
      skipWs();
      if (s.charAt(i) != c) {
        throw new SiteException("toc-data.js: expected '" + c + "' at " + i);
      }
      i++;
    }

    private void skipWs() {
      while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
        i++;
      }
    }
  }
}
