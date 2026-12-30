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
package gov.nasa.pds.docsite.config;

import gov.nasa.pds.docsite.core.SiteException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;

/**
 * Loads {@link SiteConfig} from YAML. The YAML is parsed into plain maps/lists/scalars by
 * SnakeYAML Engine (which never instantiates arbitrary classes) and then mapped field by field.
 * Unknown keys are rejected so typos do not silently fall back to defaults. Relative paths are
 * resolved against the directory containing the configuration file.
 */
public final class ConfigLoader {

  private static final String DOCBOOK_PARAMS = "docbookParams";

  private ConfigLoader() {}

  /** Returns a configuration with all defaults. */
  public static SiteConfig defaults() {
    return new SiteConfig();
  }

  /** Loads a configuration file. */
  public static SiteConfig load(Path file) {
    if (!Files.isRegularFile(file)) {
      throw new SiteException("Configuration file not found: " + file);
    }
    try (InputStream in = Files.newInputStream(file)) {
      Path base = gov.nasa.pds.docsite.core.SafePaths.parent(file);
      return fromYaml(in, base, file.toString());
    } catch (IOException e) {
      throw new SiteException("Cannot read configuration " + file + ": " + e.getMessage(), e);
    }
  }

  /** Parses YAML from a stream; {@code base} resolves relative paths. */
  public static SiteConfig fromYaml(InputStream in, Path base, String sourceName) {
    LoadSettings settings =
        LoadSettings.builder()
            .setLabel(sourceName)
            .setAllowDuplicateKeys(false)
            .setMaxAliasesForCollections(10)
            .setCodePointLimit(1_000_000)
            .build();
    Object doc;
    try {
      doc = new Load(settings).loadFromInputStream(in);
    } catch (RuntimeException e) {
      throw new SiteException("Invalid YAML in " + sourceName + ": " + e.getMessage(), e);
    }
    SiteConfig cfg = new SiteConfig();
    if (doc == null) {
      return cfg;
    }
    Node root = new Node(asMap(doc, ""), "", base);
    root.allow(
        "input",
        "output",
        "title",
        "baseUrl",
        "compatibilityAliases",
        "catalogs",
        "chunking",
        "navigation",
        "search",
        "presentation",
        "validation",
        "imagePaths",
        DOCBOOK_PARAMS);
    cfg.input = root.path("input", cfg.input);
    cfg.output = root.path("output", cfg.output);
    cfg.title = root.string("title", cfg.title);
    cfg.baseUrl = root.string("baseUrl", cfg.baseUrl);
    cfg.compatibilityAliases = root.strings("compatibilityAliases", cfg.compatibilityAliases);
    cfg.catalogs = root.paths("catalogs", cfg.catalogs);
    cfg.imagePaths = root.paths("imagePaths", cfg.imagePaths);

    Node c = root.child("chunking");
    c.allow("firstSections", "sectionDepth", "useIdAsFilename");
    cfg.chunking.firstSections = c.bool("firstSections", cfg.chunking.firstSections);
    cfg.chunking.sectionDepth = c.integer("sectionDepth", cfg.chunking.sectionDepth, 0, 5);
    cfg.chunking.useIdAsFilename = c.bool("useIdAsFilename", cfg.chunking.useIdAsFilename);

    Node n = root.child("navigation");
    n.allow("tocDepth", "showTitles", "autolabel", "breadcrumbs");
    cfg.navigation.tocDepth = n.integer("tocDepth", cfg.navigation.tocDepth, 0, 10);
    cfg.navigation.showTitles = n.bool("showTitles", cfg.navigation.showTitles);
    cfg.navigation.autolabel = n.bool("autolabel", cfg.navigation.autolabel);
    cfg.navigation.breadcrumbs = n.bool("breadcrumbs", cfg.navigation.breadcrumbs);

    Node s = root.child("search");
    s.allow("enabled", "stemming", "splitIdentifiers", "minWordLength", "stopWords", "titleBoost");
    cfg.search.enabled = s.bool("enabled", cfg.search.enabled);
    cfg.search.stemming = s.bool("stemming", cfg.search.stemming);
    cfg.search.splitIdentifiers = s.bool("splitIdentifiers", cfg.search.splitIdentifiers);
    cfg.search.minWordLength = s.integer("minWordLength", cfg.search.minWordLength, 1, 20);
    cfg.search.stopWords = s.strings("stopWords", cfg.search.stopWords);
    cfg.search.titleBoost = s.integer("titleBoost", cfg.search.titleBoost, 1, 1000);

    Node p = root.child("presentation");
    p.allow("theme", "stylesheet", "customCss", "logo", "headerHtml", "footerHtml");
    cfg.presentation.theme = p.string("theme", cfg.presentation.theme);
    if (!SiteConfig.Presentation.THEMES.contains(cfg.presentation.theme)) {
      throw new SiteException(
          "Configuration key 'presentation.theme' must be one of "
              + String.join(", ", SiteConfig.Presentation.THEMES));
    }
    cfg.presentation.stylesheet = p.path("stylesheet", cfg.presentation.stylesheet);
    cfg.presentation.customCss = p.paths("customCss", cfg.presentation.customCss);
    cfg.presentation.logo = p.path("logo", cfg.presentation.logo);
    cfg.presentation.headerHtml = p.string("headerHtml", cfg.presentation.headerHtml);
    cfg.presentation.footerHtml = p.string("footerHtml", cfg.presentation.footerHtml);

    Node v = root.child("validation");
    v.allow("schema", "schemaErrorsFatal", "failOnWarnings");
    cfg.validation.schema = v.bool("schema", cfg.validation.schema);
    cfg.validation.schemaErrorsFatal = v.bool("schemaErrorsFatal", cfg.validation.schemaErrorsFatal);
    cfg.validation.failOnWarnings = v.bool("failOnWarnings", cfg.validation.failOnWarnings);

    Map<String, Object> params = asMap(root.raw(DOCBOOK_PARAMS), DOCBOOK_PARAMS);
    for (Map.Entry<String, Object> e : params.entrySet()) {
      if (!e.getKey().matches("[A-Za-z][A-Za-z0-9._-]*")) {
        throw new SiteException("Invalid DocBook parameter name: " + e.getKey());
      }
      cfg.docbookParams.put(e.getKey(), String.valueOf(e.getValue()));
    }
    return cfg;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> asMap(Object o, String key) {
    if (o == null) {
      return Map.of();
    }
    if (o instanceof Map<?, ?> m) {
      return (Map<String, Object>) m;
    }
    throw new SiteException("Configuration key '" + key + "' must be a mapping");
  }

  /** A mapping node with typed accessors and unknown-key detection. */
  private static final class Node {
    private final Map<String, Object> map;
    private final String prefix;
    private final Path base;

    Node(Map<String, Object> map, String prefix, Path base) {
      this.map = map;
      this.prefix = prefix;
      this.base = base;
    }

    void allow(String... keys) {
      Set<String> unknown = new TreeSet<>(map.keySet());
      unknown.removeAll(Set.of(keys));
      if (!unknown.isEmpty()) {
        throw new SiteException(
            "Unknown configuration key(s): "
                + unknown.stream().map(k -> prefix + k).toList()
                + "; allowed: "
                + List.of(keys));
      }
    }

    Object raw(String key) {
      return map.get(key);
    }

    Node child(String key) {
      return new Node(asMap(map.get(key), prefix + key), prefix + key + ".", base);
    }

    String string(String key, String def) {
      Object o = map.get(key);
      return o == null ? def : String.valueOf(o);
    }

    boolean bool(String key, boolean def) {
      Object o = map.get(key);
      if (o == null) {
        return def;
      }
      if (o instanceof Boolean b) {
        return b;
      }
      throw new SiteException("Configuration key '" + prefix + key + "' must be true or false");
    }

    int integer(String key, int def, int min, int max) {
      Object o = map.get(key);
      if (o == null) {
        return def;
      }
      if (o instanceof Number num) {
        int v = num.intValue();
        if (v < min || v > max) {
          throw new SiteException(
              "Configuration key '" + prefix + key + "' must be between " + min + " and " + max);
        }
        return v;
      }
      throw new SiteException("Configuration key '" + prefix + key + "' must be a number");
    }

    Path path(String key, Path def) {
      String s = string(key, null);
      return s == null ? def : base.resolve(s).normalize();
    }

    List<String> strings(String key, List<String> def) {
      Object o = map.get(key);
      if (o == null) {
        return def;
      }
      if (o instanceof List<?> l) {
        List<String> out = new ArrayList<>();
        for (Object item : l) {
          out.add(String.valueOf(item));
        }
        return out;
      }
      throw new SiteException("Configuration key '" + prefix + key + "' must be a list");
    }

    List<Path> paths(String key, List<Path> def) {
      List<String> s = strings(key, null);
      if (s == null) {
        return def;
      }
      List<Path> out = new ArrayList<>();
      for (String item : s) {
        out.add(base.resolve(item).normalize());
      }
      return out;
    }
  }
}
