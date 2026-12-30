package gov.nasa.pds.docsite.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Complete generator configuration. Defaults reproduce the previous, Oxygen-built site (the reference).
 * Instances are built by {@link ConfigLoader} and may be adjusted by CLI options.
 */
public final class SiteConfig {

  // ---- Input / output
  /** DocBook source file. */
  public Path input;

  /** Output directory for the generated site. */
  public Path output = Path.of("build", "site");

  /** Site title; null means use the DocBook book/article title. */
  public String title;

  /** Absolute base URL of the deployed site (used for canonical links); optional. */
  public String baseUrl;

  /** Extra file names that redirect to the home page, for URL compatibility. */
  public List<String> compatibilityAliases = new ArrayList<>(List.of("oxygen-main.html"));

  /** XML catalog files used to resolve approved local entities and DTDs. */
  public List<Path> catalogs = new ArrayList<>();

  /** Chunking options. */
  public final Chunking chunking = new Chunking();

  /** Navigation options. */
  public final Navigation navigation = new Navigation();

  /** Search options. */
  public final Search search = new Search();

  /** Presentation options. */
  public final Presentation presentation = new Presentation();

  /** Validation options. */
  public final Validation validation = new Validation();

  /** Directories (relative to the input file) whose content is copied to the output. */
  public List<Path> imagePaths = new ArrayList<>();

  /** Raw DocBook XSL parameters; applied last and override derived values. */
  public Map<String, String> docbookParams = new LinkedHashMap<>();

  /** Chunking settings, mapped to DocBook XSL chunking parameters. */
  public static final class Chunking {
    /** {@code chunk.first.sections}: give the first section of a chapter its own page. */
    public boolean firstSections = true;

    /** {@code chunk.section.depth}: deepest section level that gets its own page. */
    public int sectionDepth = 1;

    /** {@code use.id.as.filename}: name pages after element IDs instead of chNNsMM. */
    public boolean useIdAsFilename = false;
  }

  /** Navigation settings. */
  public static final class Navigation {
    /** Maximum TOC tree depth in the side pane; 0 means unlimited. */
    public int tocDepth = 0;

    /** {@code navig.showtitles}: show neighbouring page titles in the Prev/Next bars. */
    public boolean showTitles = false;

    /** Number chapters and sections ({@code chapter.autolabel}/{@code section.autolabel}). */
    public boolean autolabel = false;

    /** Show breadcrumbs in the header. */
    public boolean breadcrumbs = true;
  }

  /** Search settings. */
  public static final class Search {
    public boolean enabled = true;

    /** Apply English Porter stemming to indexed and queried words. */
    public boolean stemming = true;

    /** Also index the parts of identifiers such as {@code Array_2D} ({@code array}, {@code 2d}). */
    public boolean splitIdentifiers = true;

    /** Words shorter than this are not indexed. */
    public int minWordLength = 1;

    /** Stop words; null means the built-in English list. */
    public List<String> stopWords;

    /** Weight multiplier for matches in the page title. */
    public int titleBoost = 10;
  }

  /** Presentation settings. */
  public static final class Presentation {
    /** Built-in themes; {@code legacy} reproduces the look of the Oxygen-built reference site. */
    public static final java.util.List<String> THEMES = java.util.List.of("legacy", "modern");

    /** Built-in theme: {@code legacy} (default) or {@code modern}. */
    public String theme = "legacy";

    /** Optional user XSLT that imports the bundled {@code site.xsl} to customise output. */
    public Path stylesheet;

    /** Additional CSS files copied to {@code css/} and linked after the built-in styles. */
    public List<Path> customCss = new ArrayList<>();

    /** Optional logo image copied to {@code images/} and shown in the header. */
    public Path logo;

    /** Trusted HTML fragment inserted at the top of the header; optional. */
    public String headerHtml;

    /** Trusted HTML fragment used as the page footer; optional. */
    public String footerHtml;
  }

  /** Validation settings. */
  public static final class Validation {
    /** Validate against the DocBook 5 RELAX NG schema before transforming. */
    public boolean schema = true;

    /** Treat schema-validation errors as fatal. */
    public boolean schemaErrorsFatal = false;

    /** Treat any warning as fatal (CI strict mode). */
    public boolean failOnWarnings = false;
  }
}
