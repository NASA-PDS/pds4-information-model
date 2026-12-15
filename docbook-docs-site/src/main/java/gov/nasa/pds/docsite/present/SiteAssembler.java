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

import gov.nasa.pds.docsite.config.SiteConfig;
import gov.nasa.pds.docsite.core.Diagnostics;
import gov.nasa.pds.docsite.core.Json;
import gov.nasa.pds.docsite.core.SafePaths;
import gov.nasa.pds.docsite.core.SiteException;
import gov.nasa.pds.docsite.transform.TocEntry;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Assembles the presentation layer around the generated pages: static CSS/JS/images, the TOC data
 * script, compatibility alias pages, user CSS/logo and content resources.
 */
public final class SiteAssembler {

  /** Classpath folder holding the static site files. */
  public static final String SITE_ROOT = "/site/";

  /** Lists the static files under {@link #SITE_ROOT}, one relative path per line. */
  public static final String MANIFEST = SITE_ROOT + "manifest.txt";

  /** Output path of the TOC data script. */
  public static final String TOC_DATA = "js/toc-data.js";

  private final SiteConfig cfg;

  public SiteAssembler(SiteConfig cfg) {
    this.cfg = cfg;
  }

  /** Relative hrefs of user CSS files as they will appear in the output. */
  public static List<String> customCssHrefs(SiteConfig cfg) {
    List<String> out = new ArrayList<>();
    for (Path p : cfg.presentation.customCss) {
      out.add("css/custom/" + SafePaths.fileName(p));
    }
    return out;
  }

  /** Relative href of the logo in the output, or empty. */
  public static String logoHref(SiteConfig cfg) {
    return cfg.presentation.logo == null ? "" : "images/custom/" + SafePaths.fileName(cfg.presentation.logo);
  }

  public void assemble(Path site, TocEntry toc, List<String> resources, Diagnostics diag) {
    try {
      copyStaticFiles(site);
      writeTocData(site, toc);
      writeAliases(site, toc, diag);
      copyUserFiles(site);
      copyResources(site, resources, diag);
    } catch (IOException e) {
      throw new SiteException("Cannot assemble site: " + e.getMessage(), e);
    }
  }

  /** Static files listed in the classpath manifest. */
  public static List<String> staticFiles() throws IOException {
    try (InputStream in = SiteAssembler.class.getResourceAsStream(MANIFEST)) {
      if (in == null) {
        throw new SiteException("Static site manifest missing: " + MANIFEST);
      }
      BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
      return r.lines().map(String::trim).filter(l -> !l.isEmpty() && !l.startsWith("#")).toList();
    }
  }

  private void copyStaticFiles(Path site) throws IOException {
    for (String rel : staticFiles()) {
      try (InputStream in = SiteAssembler.class.getResourceAsStream(SITE_ROOT + rel)) {
        if (in == null) {
          throw new SiteException("Static site file missing from build: " + rel);
        }
        Path target = SafePaths.resolveWithin(site, rel);
        Files.createDirectories(SafePaths.parent(target));
        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
      }
    }
  }

  /**
   * Writes {@code window.WH_TOC = [href, title, [children...]]} where each child has the same
   * shape. Depth is limited by {@code navigation.tocDepth} (0 = unlimited).
   */
  private void writeTocData(Path site, TocEntry toc) throws IOException {
    Path out = site.resolve(TOC_DATA);
    Files.createDirectories(SafePaths.parent(out));
    try (Writer w = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
      w.write("/* Generated by docbook-docs-site. Table of contents. */\n");
      w.write("window.WH_TOC=");
      writeEntry(w, toc, 0);
      w.write(";\nwindow.WH_OPTIONS={\"breadcrumbs\":" + cfg.navigation.breadcrumbs + "};\n");
    }
  }

  private void writeEntry(Writer w, TocEntry e, int depth) throws IOException {
    w.write('[');
    w.write(Json.quote(e.href()));
    w.write(',');
    w.write(Json.quote(e.title() == null ? "" : e.title()));
    int max = cfg.navigation.tocDepth;
    if (!e.children().isEmpty() && (max == 0 || depth < max)) {
      w.write(",[");
      boolean first = true;
      for (TocEntry c : e.children()) {
        if (!first) {
          w.write(",\n");
        }
        first = false;
        writeEntry(w, c, depth + 1);
      }
      w.write(']');
    }
    w.write(']');
  }

  private void writeAliases(Path site, TocEntry toc, Diagnostics diag) throws IOException {
    for (String alias : cfg.compatibilityAliases) {
      if (!alias.matches("[A-Za-z0-9._-]+\\.html?")) {
        throw new SiteException("Invalid compatibility alias name: " + alias);
      }
      Path p = site.resolve(alias);
      if (Files.exists(p)) {
        diag.warn("ALIAS-CONFLICT", "Alias would overwrite a generated page; skipped", alias);
        continue;
      }
      String home = toc.href();
      Files.writeString(
          p,
          "<!DOCTYPE html>\n<html lang=\"en\"><head><meta charset=\"utf-8\">\n"
              + "<title>Redirecting…</title>\n"
              + "<meta http-equiv=\"refresh\" content=\"0; url="
              + home
              + "\">\n<link rel=\"canonical\" href=\""
              + home
              + "\"></head>\n<body><p>This page has moved to <a href=\""
              + home
              + "\">"
              + home
              + "</a>.</p></body></html>\n",
          StandardCharsets.UTF_8);
    }
  }

  private void copyUserFiles(Path site) throws IOException {
    for (Path css : cfg.presentation.customCss) {
      copyFile(css, site.resolve("css/custom").resolve(SafePaths.fileName(css)));
    }
    if (cfg.presentation.logo != null) {
      Path logo = cfg.presentation.logo;
      copyFile(logo, site.resolve("images/custom").resolve(SafePaths.fileName(logo)));
    }
  }

  private void copyResources(Path site, List<String> resources, Diagnostics diag)
      throws IOException {
    Path srcDir = SafePaths.parent(cfg.input);
    for (String rel : resources) {
      copyFile(SafePaths.resolveWithin(srcDir, rel), SafePaths.resolveWithin(site, rel));
    }
    for (Path dir : cfg.imagePaths) {
      if (!SafePaths.isWithin(dir, srcDir)) {
        throw new SiteException("imagePaths entry must be inside the input directory: " + dir);
      }
      if (!Files.isDirectory(dir)) {
        diag.warn("IMAGES-MISSING", "imagePaths directory not found", dir.toString());
        continue;
      }
      Path base = SafePaths.canonical(srcDir);
      try (Stream<Path> files = Files.walk(dir)) {
        for (Path f : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
          String rel = base.relativize(SafePaths.canonical(f)).toString().replace('\\', '/');
          copyFile(f, SafePaths.resolveWithin(site, rel));
        }
      }
    }
  }

  private static void copyFile(Path from, Path to) throws IOException {
    if (!Files.isRegularFile(from)) {
      throw new SiteException("File not found: " + from);
    }
    Files.createDirectories(SafePaths.parent(to));
    Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
  }
}
