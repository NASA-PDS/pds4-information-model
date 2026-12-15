package io.github.jshughes.webhelp.cli;

import io.github.jshughes.webhelp.core.WebHelpException;
import io.github.jshughes.webhelp.verify.Baseline;
import io.github.jshughes.webhelp.verify.TocBaseline;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 * {@code webhelp-classic baseline}: structural regression baselines (maintenance command).
 *
 * <pre>
 * baseline extract --site sources/webhelp --out tests/regression/baseline/pds4-dd
 * baseline compare --site build/webhelp   --baseline tests/regression/baseline/pds4-dd
 * </pre>
 *
 * A baseline is two files: {@code <name>.pages.tsv} and {@code <name>.toc.tsv}.
 */
@Command(
    mixinStandardHelpOptions = true,
    name = "baseline",
    description = "Extract or compare structural regression baselines.",
    subcommands = {BaselineCommand.Extract.class, BaselineCommand.Compare.class})
public final class BaselineCommand implements Runnable {

  @Override
  public void run() {
    throw new picocli.CommandLine.ParameterException(
        new picocli.CommandLine(this), "Specify a subcommand: extract or compare");
  }

  static Path pagesFile(Path base) {
    return Path.of(base.toString() + ".pages.tsv");
  }

  static Path tocFile(Path base) {
    return Path.of(base.toString() + ".toc.tsv");
  }

  static List<String> siteToc(Path site) {
    Path data = site.resolve("js/toc-data.js");
    if (Files.isRegularFile(data)) {
      return TocBaseline.fromTocData(data);
    }
    Path index = site.resolve("index.html");
    if (Files.isRegularFile(index)) {
      return TocBaseline.fromReferenceIndex(index);
    }
    throw new WebHelpException("No TOC found in " + site + " (js/toc-data.js or index.html #tree)");
  }

  /** Writes a baseline from a site (generated or reference). */
  @Command(
    mixinStandardHelpOptions = true,
    name = "extract", description = "Write a structural baseline from a site directory.")
  static final class Extract implements Callable<Integer> {
    @Option(names = "--site", required = true, description = "Site directory.")
    Path site;

    @Option(names = "--out", required = true, description = "Baseline path prefix.")
    Path out;

    @Override
    public Integer call() {
      Map<String, Baseline.Page> pages = Baseline.extract(site);
      Baseline.write(pages, pagesFile(out));
      List<String> toc = siteToc(site);
      TocBaseline.write(toc, tocFile(out));
      System.out.printf(
          "Wrote %s (%d pages) and %s (%d entries)%n",
          pagesFile(out), pages.size(), tocFile(out), toc.size());
      return WebHelpClassic.OK;
    }
  }

  /** Compares a generated site with a baseline. */
  @Command(
    mixinStandardHelpOptions = true,
    name = "compare", description = "Compare a site with a structural baseline.")
  static final class Compare implements Callable<Integer> {
    @Option(names = "--site", required = true, description = "Generated site directory.")
    Path site;

    @Option(names = "--baseline", required = true, description = "Baseline path prefix.")
    Path baseline;

    @Option(names = "--max", defaultValue = "50", description = "Maximum differences to print.")
    int max;

    @Override
    public Integer call() {
      List<String> report = new ArrayList<>();
      List<Baseline.Difference> diffs =
          Baseline.compare(Baseline.read(pagesFile(baseline)), Baseline.extract(site));
      diffs.forEach(d -> report.add(d.toString()));

      List<String> expectedToc = TocBaseline.read(tocFile(baseline));
      List<String> actualToc = siteToc(site);
      int n = Math.max(expectedToc.size(), actualToc.size());
      for (int i = 0; i < n; i++) {
        String e = i < expectedToc.size() ? expectedToc.get(i) : "<none>";
        String a = i < actualToc.size() ? actualToc.get(i) : "<none>";
        if (!e.equals(a)) {
          report.add("TOC entry " + (i + 1) + ": expected [" + e + "] got [" + a + "]");
        }
      }
      report.stream().limit(max).forEach(System.out::println);
      if (report.size() > max) {
        System.out.println("... " + (report.size() - max) + " more");
      }
      System.out.printf(
          "Compared %d pages and %d TOC entries: %d difference(s)%n",
          Baseline.read(pagesFile(baseline)).size(), expectedToc.size(), report.size());
      return report.isEmpty() ? WebHelpClassic.OK : WebHelpClassic.FAILED;
    }
  }
}
