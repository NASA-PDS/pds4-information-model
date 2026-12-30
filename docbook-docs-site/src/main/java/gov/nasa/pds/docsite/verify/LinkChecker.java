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

  private static String target(Element e) {
    if (e.hasAttr("href")) {
      return e.attr("href");
    }
    return e.attr(e.hasAttr("src") ? "src" : "data");
  }

  public Result check(Path site, Diagnostics diag) {
    Map<String, Set<String>> idsByPage = new HashMap<>();
    Map<String, List<String[]>> linksByPage = new HashMap<>();
    try (Stream<Path> s = Files.walk(site)) {
      for (Path p : (Iterable<Path>) s.filter(f -> f.toString().endsWith(".html"))::iterator) {
        String rel = site.relativize(p).toString().replace('\\', '/');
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
                .map(e -> new String[] {target(e), e.tagName()})
                .toList());
      }
    } catch (IOException e) {
      throw new SiteException("Link check failed: " + e.getMessage(), e);
    }

    int links = 0;
    int broken = 0;
    for (Map.Entry<String, List<String[]>> page : linksByPage.entrySet()) {
      String from = page.getKey();
      Path fromDir = gov.nasa.pds.docsite.core.SafePaths.parent(site.resolve(from));
      for (String[] link : page.getValue()) {
        String href = link[0];
        if (href.isEmpty() || href.startsWith("#") && href.length() == 1) {
          continue;
        }
        if (href.matches("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")) {
          continue; // external (http:, mailto:, javascript: is not generated)
        }
        links++;
        String file = href;
        String frag = null;
        int hash = href.indexOf('#');
        if (hash >= 0) {
          file = href.substring(0, hash);
          frag = URLDecoder.decode(href.substring(hash + 1), StandardCharsets.UTF_8);
        }
        int q = file.indexOf('?');
        if (q >= 0) {
          file = file.substring(0, q);
        }
        String targetRel;
        if (file.isEmpty()) {
          targetRel = from;
        } else {
          Path target = fromDir.resolve(URLDecoder.decode(file, StandardCharsets.UTF_8)).normalize();
          if (!target.startsWith(site) || !Files.exists(target)) {
            if (++broken <= MAX_REPORTS) {
              diag.error("LINK-404", "Broken link to " + href, from);
            }
            continue;
          }
          targetRel = site.relativize(target).toString().replace('\\', '/');
        }
        if (frag != null && !frag.isEmpty() && targetRel.endsWith(".html")) {
          Set<String> ids = idsByPage.get(targetRel);
          if (ids == null || !ids.contains(frag)) {
            broken++;
            if (broken <= MAX_REPORTS) {
              diag.error("LINK-ANCHOR", "Missing anchor #" + frag + " in " + targetRel, from);
            }
          }
        }
      }
    }
    if (broken > MAX_REPORTS) {
      diag.error("LINK", (broken - MAX_REPORTS) + " further broken link(s) not listed", null);
    }
    diag.info(
        "LINKS", "Checked " + links + " internal links in " + linksByPage.size() + " pages, " + broken + " broken");
    return new Result(linksByPage.size(), links, broken);
  }
}
