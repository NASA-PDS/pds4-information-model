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
package gov.nasa.pds.docsite.cli;

import gov.nasa.pds.docsite.core.SiteException;
import gov.nasa.pds.docsite.verify.Baseline;
import gov.nasa.pds.docsite.verify.TocBaseline;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 * {@code docs-site baseline}: structural regression baselines (maintenance command).
 *
 * <pre>
 * baseline extract --site sources/oxygen-reference --out tests/regression/baseline/pds4-dd
 * baseline compare --site build/site   --baseline tests/regression/baseline/pds4-dd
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
    throw new SiteException("No TOC found in " + site + " (js/toc-data.js or index.html #tree)");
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
      return DocsSiteCli.OK;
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
      return report.isEmpty() ? DocsSiteCli.OK : DocsSiteCli.FAILED;
    }
  }
}
