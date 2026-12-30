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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * Structural fingerprint of a generated documentation site, used as the regression baseline.
 *
 * <p>The fingerprint is a tab-separated text file (one line per content page, sorted by file
 * name) so it can be committed and diffed without redistributing the reference output:
 *
 * <pre>
 * file  title  sha256(normalised text)  sha256(internal hrefs, in order)  sha256(sorted ids)  #hrefs  #ids
 * </pre>
 *
 * The content region is the topic body without navigation bars and footers: in a generated site
 * {@code main#wh-content}; in the Oxygen-built reference site the page body. Processor-
 * generated IDs ({@code d5e123}) and the Oxygen search form IDs are ignored, and {@code
 * oxygen-main.html} is treated as {@code index.html}.
 */
public final class Baseline {

  /** One page's fingerprint. */
  public record Page(
      String file, String title, String text, String hrefs, String ids, int hrefCount, int idCount) {
    String toLine() {
      return String.join(
          "\t", file, title, text, hrefs, ids, Integer.toString(hrefCount), Integer.toString(idCount));
    }

    static Page fromLine(String line) {
      String[] f = line.split("\t", -1);
      if (f.length != 7) {
        throw new SiteException("Malformed baseline line: " + line);
      }
      return new Page(f[0], f[1], f[2], f[3], f[4], Integer.parseInt(f[5]), Integer.parseInt(f[6]));
    }
  }

  /** A difference between two fingerprints. */
  public record Difference(String file, String aspect, String detail) {
    @Override
    public String toString() {
      return file + ": " + aspect + (detail.isEmpty() ? "" : " (" + detail + ")");
    }
  }

  private static final Pattern CONTENT_PAGE = Pattern.compile("ch\\d+(s\\d+)?\\.html|ap[a-z]*\\d*(s\\d+)?\\.html");
  private static final Pattern GENERATED_ID = Pattern.compile("d\\d+e\\d+");
  private static final List<String> IGNORED_IDS = List.of("searchForm", "textToSearch");
  private static final String HEADER = "# docbook-docs-site structural baseline v1";

  private Baseline() {}

  /** Fingerprints every content page ({@code chN.html}, {@code chNsM.html}, ...) of a site. */
  public static Map<String, Page> extract(Path site) {
    Map<String, Page> pages = new LinkedHashMap<>();
    try (Stream<Path> s = Files.list(site)) {
      List<Path> files =
          s.filter(p -> CONTENT_PAGE.matcher(SafePaths.fileName(p)).matches()).sorted().toList();
      for (Path p : files) {
        Page page = fingerprint(p);
        pages.put(page.file(), page);
      }
    } catch (IOException e) {
      throw new SiteException("Cannot read site " + site + ": " + e.getMessage(), e);
    }
    return pages;
  }

  static Page fingerprint(Path file) throws IOException {
    Document doc = Jsoup.parse(file.toFile(), "UTF-8");
    Element region = doc.selectFirst("main#wh-content");
    if (region == null) {
      region = doc.body();
    }
    region = region.clone();
    region.select(".navheader, .navfooter, div.footer, footer.wh-footer, script, style, form").remove();
    String text = region.text().replaceAll("\\s+", "");
    List<String> hrefs = new ArrayList<>();
    for (Element a : region.select("a[href]")) {
      String h = a.attr("href");
      if (!h.matches("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")) {
        hrefs.add(h.replace("oxygen-main.html", "index.html"));
      }
    }
    TreeSet<String> ids = new TreeSet<>();
    for (Element e : region.select("[id]")) {
      if (e == region) {
        continue; // the content region element itself (main#wh-content)
      }
      String id = e.id();
      if (!GENERATED_ID.matcher(id).matches() && !IGNORED_IDS.contains(id)) {
        ids.add(id);
      }
    }
    return new Page(
        SafePaths.fileName(file),
        doc.title().replace('\t', ' ').trim(),
        sha256(text),
        sha256(String.join("\n", hrefs)),
        sha256(String.join("\n", ids)),
        hrefs.size(),
        ids.size());
  }

  public static void write(Map<String, Page> pages, Path out) {
    List<String> lines = new ArrayList<>();
    lines.add(HEADER);
    lines.add("# file\ttitle\ttext-sha256\threfs-sha256\tids-sha256\threfs\tids");
    for (Page p : pages.values()) {
      lines.add(p.toLine());
    }
    try {
      Files.createDirectories(SafePaths.parent(out));
      // Always LF, so baselines are identical on every platform.
      Files.writeString(out, String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new SiteException("Cannot write baseline " + out, e);
    }
  }

  public static Map<String, Page> read(Path in) {
    Map<String, Page> pages = new LinkedHashMap<>();
    try {
      for (String line : Files.readAllLines(in, StandardCharsets.UTF_8)) {
        if (!line.isBlank() && !line.startsWith("#")) {
          Page p = Page.fromLine(line);
          pages.put(p.file(), p);
        }
      }
    } catch (IOException e) {
      throw new SiteException("Cannot read baseline " + in, e);
    }
    return pages;
  }

  /** Compares {@code actual} with {@code expected}; returns all differences. */
  public static List<Difference> compare(Map<String, Page> expected, Map<String, Page> actual) {
    List<Difference> diffs = new ArrayList<>();
    for (String f : expected.keySet()) {
      if (!actual.containsKey(f)) {
        diffs.add(new Difference(f, "missing page", ""));
      }
    }
    for (String f : actual.keySet()) {
      if (!expected.containsKey(f)) {
        diffs.add(new Difference(f, "unexpected page", ""));
      }
    }
    expected.forEach(
        (file, page) -> {
          if (actual.containsKey(file)) {
            comparePage(page, actual.get(file), diffs);
          }
        });
    return diffs;
  }

  private static void comparePage(Page expected, Page actual, List<Difference> diffs) {
    String file = expected.file();
    if (!expected.title().equals(actual.title())) {
      diffs.add(
          new Difference(
              file, "title", "expected '" + expected.title() + "', got '" + actual.title() + "'"));
    }
    if (!expected.text().equals(actual.text())) {
      diffs.add(new Difference(file, "text", ""));
    }
    if (!expected.hrefs().equals(actual.hrefs())) {
      diffs.add(new Difference(file, "links", counts(expected.hrefCount(), actual.hrefCount())));
    }
    if (!expected.ids().equals(actual.ids())) {
      diffs.add(new Difference(file, "anchors", counts(expected.idCount(), actual.idCount())));
    }
  }

  private static String counts(int expected, int actual) {
    return expected + " expected, " + actual + " found";
  }

  static String sha256(String s) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(md.digest(s.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
