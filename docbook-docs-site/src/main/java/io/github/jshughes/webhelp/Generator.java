package io.github.jshughes.webhelp;

import io.github.jshughes.webhelp.cli.VersionCommand;
import io.github.jshughes.webhelp.config.WebHelpConfig;
import io.github.jshughes.webhelp.core.Diagnostics;
import io.github.jshughes.webhelp.core.OutputMarker;
import io.github.jshughes.webhelp.core.SafePaths;
import io.github.jshughes.webhelp.core.WebHelpException;
import io.github.jshughes.webhelp.input.DocBookDocument;
import io.github.jshughes.webhelp.input.DocBookLoader;
import io.github.jshughes.webhelp.input.SchemaValidator;
import io.github.jshughes.webhelp.input.SecureXml;
import io.github.jshughes.webhelp.present.SiteAssembler;
import io.github.jshughes.webhelp.search.SearchIndexer;
import io.github.jshughes.webhelp.transform.DocBookTransformer;
import io.github.jshughes.webhelp.transform.TocEntry;
import io.github.jshughes.webhelp.verify.LinkChecker;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.xml.transform.sax.SAXSource;
import net.sf.saxon.s9api.Processor;
import org.xml.sax.InputSource;

/**
 * Runs the complete pipeline: input → validation → DocBook XSL transformation → presentation
 * assembly → search index → link verification. All functions are deterministic and run locally;
 * no network or AI service is used.
 */
public final class Generator {

  /** Outcome of a run. */
  public record Result(Path output, TocEntry toc, int pages, long millis) {}

  private final WebHelpConfig cfg;
  private boolean verifyLinks = true;

  public Generator(WebHelpConfig cfg) {
    this.cfg = cfg;
  }

  public Generator verifyLinks(boolean v) {
    this.verifyLinks = v;
    return this;
  }

  /** Validates the input only (well-formedness, content audit, schema). */
  public DocBookDocument validate(Diagnostics diag) {
    requireInput();
    Processor processor = new Processor(false);
    SecureXml secure = new SecureXml(approvedRoots(), cfg.catalogs);
    DocBookDocument doc = new DocBookLoader(processor, secure).load(cfg.input, diag);
    if (cfg.validation.schema) {
      new SchemaValidator(secure).validate(cfg.input, diag, cfg.validation.schemaErrorsFatal);
    }
    return doc;
  }

  /** Generates the website. Throws {@link WebHelpException} when input errors prevent output. */
  public Result generate(Diagnostics diag) {
    long start = System.nanoTime();
    requireInput();
    if (cfg.output == null) {
      throw new WebHelpException("No output directory configured");
    }
    Path out = SafePaths.canonical(cfg.output);
    if (SafePaths.isWithin(SafePaths.parent(cfg.input), out)) {
      throw new WebHelpException("Output directory must not contain the input directory: " + out);
    }

    Processor processor = new Processor(false);
    SecureXml secure = new SecureXml(approvedRoots(), cfg.catalogs);
    StageTimer timer = new StageTimer();
    DocBookDocument doc = new DocBookLoader(processor, secure).load(cfg.input, diag);
    timer.lap("load");
    if (cfg.validation.schema) {
      new SchemaValidator(secure).validate(cfg.input, diag, cfg.validation.schemaErrorsFatal);
      timer.lap("schema");
    }
    stopOnErrors(diag, "input");

    try {
      OutputMarker.prepareOutputDirectory(out);
    } catch (IOException e) {
      throw new WebHelpException("Cannot prepare output directory " + out, e);
    }

    DocBookTransformer transformer =
        new DocBookTransformer(processor, cfg.presentation.stylesheet, approvedRoots());
    timer.lap("compile");
    SAXSource source =
        new SAXSource(
            secure.newReader(), new InputSource(cfg.input.toAbsolutePath().toUri().toString()));
    TocEntry toc = transformer.transform(source, out, stylesheetParams(doc), diag);
    timer.lap("transform");

    new SiteAssembler(cfg).assemble(out, toc, doc.resources(), diag);
    timer.lap("assemble");
    if (cfg.search.enabled) {
      new SearchIndexer(cfg.search).index(out, toc, diag);
      timer.lap("search");
    }
    try {
      OutputMarker.write(out, VersionCommand.generatorVersion());
    } catch (IOException e) {
      throw new WebHelpException("Cannot write output marker", e);
    }
    if (verifyLinks) {
      new LinkChecker().check(out, diag);
      timer.lap("links");
    }
    diag.info("TIMING", timer.toString());
    if (cfg.validation.failOnWarnings && diag.count(Diagnostics.Severity.WARNING) > 0) {
      diag.error("STRICT", "Warnings present and validation.failOnWarnings is true", null);
    }
    long ms = (System.nanoTime() - start) / 1_000_000;
    int pages = 1 + toc.descendants().size();
    diag.info("DONE", "Generated " + pages + " pages in " + ms + " ms");
    return new Result(out, toc, pages, ms);
  }

  /** Stylesheet parameters derived from the configuration. Raw docbookParams win. */
  Map<String, String> stylesheetParams(DocBookDocument doc) {
    Map<String, String> p = new LinkedHashMap<>();
    p.put("chunk.first.sections", flag(cfg.chunking.firstSections));
    p.put("chunk.section.depth", Integer.toString(cfg.chunking.sectionDepth));
    p.put("use.id.as.filename", flag(cfg.chunking.useIdAsFilename));
    p.put("navig.showtitles", flag(cfg.navigation.showTitles));
    p.put("chapter.autolabel", flag(cfg.navigation.autolabel));
    p.put("appendix.autolabel", cfg.navigation.autolabel ? "A" : "0");
    p.put("section.autolabel", flag(cfg.navigation.autolabel));
    p.put("section.label.includes.component.label", flag(cfg.navigation.autolabel));
    p.put("root.filename", "index");
    p.put("base.dir", "");
    p.put("wh.site.title", cfg.title == null ? doc.title() : cfg.title);
    p.put("wh.search.enabled", flag(cfg.search.enabled));
    p.put("wh.breadcrumbs", flag(cfg.navigation.breadcrumbs));
    p.put("wh.theme", cfg.presentation.theme);
    p.put("wh.custom.css", String.join(" ", SiteAssembler.customCssHrefs(cfg)));
    p.put("wh.logo", SiteAssembler.logoHref(cfg));
    p.put("wh.header.html", nullToEmpty(cfg.presentation.headerHtml));
    p.put("wh.footer.html", nullToEmpty(cfg.presentation.footerHtml));
    p.put("wh.base.url", nullToEmpty(cfg.baseUrl));
    p.put("wh.generator", "docbook-webhelp-modern " + VersionCommand.generatorVersion());
    p.put("wh.asset.version", VersionCommand.generatorVersion().replaceAll("[^A-Za-z0-9.-]", ""));
    p.putAll(cfg.docbookParams);
    return p;
  }

  private List<Path> approvedRoots() {
    List<Path> roots = new ArrayList<>();
    roots.add(SafePaths.parent(cfg.input));
    for (Path c : cfg.catalogs) {
      roots.add(SafePaths.parent(c));
    }
    return roots;
  }

  private void requireInput() {
    if (cfg.input == null) {
      throw new WebHelpException("No input file given (use --input or 'input:' in the config)");
    }
    if (!Files.isRegularFile(cfg.input)) {
      throw new WebHelpException("Input file not found: " + cfg.input);
    }
  }

  private static void stopOnErrors(Diagnostics diag, String stage) {
    if (diag.hasErrors()) {
      throw new WebHelpException(
          "Stopping: " + diag.count(Diagnostics.Severity.ERROR) + " error(s) in " + stage);
    }
  }

  private static String flag(boolean b) {
    return b ? "1" : "0";
  }

  private static String nullToEmpty(String s) {
    return s == null ? "" : s;
  }

  /** Records elapsed time per pipeline stage for the verbose report. */
  private static final class StageTimer {
    private final StringBuilder sb = new StringBuilder();
    private long last = System.nanoTime();

    void lap(String stage) {
      long now = System.nanoTime();
      if (sb.length() > 0) {
        sb.append(", ");
      }
      sb.append(stage).append('=').append((now - last) / 1_000_000).append("ms");
      last = now;
    }

    @Override
    public String toString() {
      return sb.toString();
    }
  }
}
