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
package gov.nasa.pds.docsite.search;

import gov.nasa.pds.docsite.core.SafePaths;
import gov.nasa.pds.docsite.config.SiteConfig;
import gov.nasa.pds.docsite.core.Diagnostics;
import gov.nasa.pds.docsite.core.Json;
import gov.nasa.pds.docsite.core.SiteException;
import gov.nasa.pds.docsite.transform.TocEntry;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * Builds the client-side full-text index.
 *
 * <p>Output {@code search/index-data.js} assigns {@code window.WH_SEARCH_DATA} (a script, not JSON,
 * so the site works from {@code file://}):
 *
 * <pre>
 * { v: 1, options: {stemming, splitIdentifiers, minWordLength, stopWords},
 *   pages: [[href, title, summary], ...],
 *   terms: { term: [pageIndex, score, pageIndex, score, ...], ... } }
 * </pre>
 *
 * Score = occurrences in the body + {@code titleBoost} × occurrences in the title.
 */
public final class SearchIndexer {

  /** Output file relative to the site root. */
  public static final String INDEX_FILE = "search/index-data.js";

  private static final int SUMMARY_LENGTH = 180;

  private final SiteConfig.Search options;

  public SearchIndexer(SiteConfig.Search options) {
    this.options = options;
  }

  /** Indexes every page in the TOC (including the root page) and writes the index file. */
  public void index(Path siteDir, TocEntry toc, Diagnostics diag) {
    List<String> stop = options.stopWords == null ? Tokenizer.DEFAULT_STOP_WORDS : options.stopWords;
    Tokenizer tokenizer =
        new Tokenizer(
            options.stemming, options.splitIdentifiers, options.minWordLength, Set.copyOf(stop));

    List<TocEntry> entries = new ArrayList<>();
    entries.add(toc);
    entries.addAll(toc.descendants());

    // Deduplicate hrefs (a page appears once even if several entries point to it)
    Set<String> seen = new HashSet<>();
    Index index = new Index(tokenizer, options.titleBoost);
    for (TocEntry e : entries) {
      String file = stripFragment(e.href());
      if (seen.add(file)) {
        addPage(siteDir.resolve(file), file, e.title(), index, diag);
      }
    }

    Path out = siteDir.resolve(INDEX_FILE);
    try {
      Files.createDirectories(SafePaths.parent(out));
      try (Writer w = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
        write(w, stop, index);
      }
    } catch (IOException ex) {
      throw new SiteException("Cannot write search index " + out, ex);
    }
    diag.info(
        "SEARCH",
        "Indexed " + index.pages.size() + " pages, " + index.postings.size() + " terms (" + kb(out) + " KB)");
  }

  /** The index in memory: page rows, and for each term its score per page number. */
  private static final class Index {
    private final Tokenizer tokenizer;
    private final int titleBoost;
    private final List<List<String>> pages = new ArrayList<>();
    private final Map<String, Map<Integer, Integer>> postings = new TreeMap<>();

    Index(Tokenizer tokenizer, int titleBoost) {
      this.tokenizer = tokenizer;
      this.titleBoost = titleBoost;
    }

    void add(String file, String title, String body) {
      int page = pages.size();
      pages.add(List.of(file, title, summary(body, title)));
      addTerms(body, page, 1);
      addTerms(title, page, titleBoost);
    }

    private void addTerms(String text, int page, int score) {
      for (String t : tokenizer.tokenize(text)) {
        postings.computeIfAbsent(t, k -> new TreeMap<>()).merge(page, score, Integer::sum);
      }
    }
  }

  private static void addPage(Path p, String file, String tocTitle, Index index, Diagnostics diag) {
    if (!Files.isRegularFile(p)) {
      diag.warn("SEARCH-MISSING", "Page in TOC not found for indexing", file);
      return;
    }
    Document html;
    try {
      html = Jsoup.parse(p.toFile(), "UTF-8");
    } catch (IOException ex) {
      throw new SiteException("Cannot read " + p + " for indexing", ex);
    }
    Element main = html.selectFirst("#wh-content");
    if (main == null) {
      main = html.body();
    }
    main.select(".navheader, .navfooter, .wh-footer, div.toc, script, style").remove();
    String title = tocTitle == null || tocTitle.isEmpty() ? html.title() : tocTitle;
    index.add(file, title, main.text());
  }

  private void write(Writer w, List<String> stop, Index index) throws IOException {
    w.write("/* Generated by docbook-docs-site. Search index. */\n");
    w.write("window.WH_SEARCH_DATA={\"v\":1,\"options\":{");
    w.write("\"stemming\":" + options.stemming);
    w.write(",\"splitIdentifiers\":" + options.splitIdentifiers);
    w.write(",\"minWordLength\":" + options.minWordLength);
    w.write(",\"stopWords\":");
    Json.writeStringArray(w, stop);
    w.write("},\n\"pages\":[");
    String separator = "";
    for (List<String> page : index.pages) {
      w.write(separator);
      Json.writeStringArray(w, page);
      separator = ",\n";
    }
    w.write("],\n\"terms\":{");
    separator = "";
    for (Map.Entry<String, Map<Integer, Integer>> term : index.postings.entrySet()) {
      w.write(separator);
      writeTerm(w, term.getKey(), term.getValue());
      separator = ",\n";
    }
    w.write("}};\n");
  }

  private static void writeTerm(Writer w, String term, Map<Integer, Integer> scores) throws IOException {
    w.write(Json.quote(term));
    w.write(":[");
    String separator = "";
    for (Map.Entry<Integer, Integer> score : scores.entrySet()) {
      w.write(separator + score.getKey() + "," + score.getValue());
      separator = ",";
    }
    w.write(']');
  }

  private static long kb(Path p) {
    try {
      return Files.size(p) / 1024;
    } catch (IOException _) {
      return -1;
    }
  }

  static String summary(String body, String title) {
    String s = body.replaceAll("[\\u200B-\\u200D\\uFEFF]", "").trim();
    if (!title.isEmpty() && s.startsWith(title)) {
      s = s.substring(title.length()).trim();
    }
    if (s.length() <= SUMMARY_LENGTH) {
      return s;
    }
    int cut = s.lastIndexOf(' ', SUMMARY_LENGTH);
    return s.substring(0, cut > 80 ? cut : SUMMARY_LENGTH) + " …";
  }

  private static String stripFragment(String href) {
    int i = href.indexOf('#');
    return i < 0 ? href : href.substring(0, i);
  }
}
