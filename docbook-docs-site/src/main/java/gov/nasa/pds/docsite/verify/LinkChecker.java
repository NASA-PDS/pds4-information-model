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

import gov.nasa.pds.docsite.core.Diagnostics;
import gov.nasa.pds.docsite.core.SafePaths;
import gov.nasa.pds.docsite.core.SiteException;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * Verifies that every internal link in a generated site resolves: the target file exists and, when
 * a fragment is given, the target page contains an element with that {@code id} (or a legacy
 * {@code <a name>}). External links (with a URI scheme) are not fetched.
 */
public final class LinkChecker {

  /** Result counts. */
  public record Result(int pages, int links, int broken) {}

  private static final int MAX_REPORTS = 50;

  /** A link with a URI scheme (http:, mailto:; javascript: is not generated). */
  private static final Pattern EXTERNAL = Pattern.compile("^[a-zA-Z][a-zA-Z0-9+.-]*:.*");

  private static String target(Element e) {
    if (e.hasAttr("href")) {
      return e.attr("href");
    }
    return e.attr(e.hasAttr("src") ? "src" : "data");
  }

  public Result check(Path site, Diagnostics diag) {
    return new Run(site, diag).check();
  }

  /** One check of one site: the pages read, and the counts so far. */
  private static final class Run {
    private final Path site;
    private final Diagnostics diag;
    private final Map<String, Set<String>> idsByPage = new HashMap<>();
    private final Map<String, List<String>> linksByPage = new HashMap<>();
    private int links;
    private int broken;

    Run(Path site, Diagnostics diag) {
      this.site = site;
      this.diag = diag;
    }

    Result check() {
      readPages();
      linksByPage.forEach((from, hrefs) -> hrefs.forEach(href -> checkLink(from, href)));
      if (broken > MAX_REPORTS) {
        diag.error("LINK", (broken - MAX_REPORTS) + " further broken link(s) not listed", null);
      }
      diag.info(
          "LINKS", "Checked " + links + " internal links in " + linksByPage.size() + " pages, " + broken + " broken");
      return new Result(linksByPage.size(), links, broken);
    }

    private void readPages() {
      try (Stream<Path> s = Files.walk(site)) {
        for (Path p : (Iterable<Path>) s.filter(f -> f.toString().endsWith(".html"))::iterator) {
          readPage(p);
        }
      } catch (IOException e) {
        throw new SiteException("Link check failed: " + e.getMessage(), e);
      }
    }

    private void readPage(Path p) throws IOException {
      String rel = relative(p);
      Document doc = Jsoup.parse(p.toFile(), "UTF-8");
      Set<String> ids = new HashSet<>();
      for (Element e : doc.select("[id]")) {
        ids.add(e.id());
      }
      for (Element e : doc.select("a[name]")) {
        ids.add(e.attr("name"));
      }
      idsByPage.put(rel, ids);
      linksByPage.put(
          rel,
          doc.select("a[href], link[href], script[src], img[src], object[data]").stream()
              .map(LinkChecker::target)
              .toList());
    }

    private void checkLink(String from, String href) {
      if (href.isEmpty() || href.equals("#") || EXTERNAL.matcher(href).matches()) {
        return;
      }
      links++;
      int hash = href.indexOf('#');
      String file = hash < 0 ? href : href.substring(0, hash);
      String frag = hash < 0 ? "" : decode(href.substring(hash + 1));
      String page = targetPage(from, file);
      if (page == null) {
        reportBroken("LINK-404", "Broken link to " + href, from);
      } else if (!frag.isEmpty() && page.endsWith(".html") && !hasAnchor(page, frag)) {
        reportBroken("LINK-ANCHOR", "Missing anchor #" + frag + " in " + page, from);
      }
    }

    /** The site-relative target of a link without its fragment, or null if it is not in the site. */
    private String targetPage(String from, String file) {
      int q = file.indexOf('?');
      String path = q < 0 ? file : file.substring(0, q);
      if (path.isEmpty()) {
        return from;
      }
      Path target = SafePaths.parent(site.resolve(from)).resolve(decode(path)).normalize();
      return target.startsWith(site) && Files.exists(target) ? relative(target) : null;
    }

    private boolean hasAnchor(String page, String id) {
      return idsByPage.getOrDefault(page, Set.of()).contains(id);
    }

    private void reportBroken(String code, String text, String from) {
      broken++;
      if (broken <= MAX_REPORTS) {
        diag.error(code, text, from);
      }
    }

    private String relative(Path p) {
      return site.relativize(p).toString().replace('\\', '/');
    }

    private static String decode(String s) {
      return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }
  }
}
