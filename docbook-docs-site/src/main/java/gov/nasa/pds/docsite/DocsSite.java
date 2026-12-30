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
package gov.nasa.pds.docsite;

import gov.nasa.pds.docsite.config.SiteConfig;
import gov.nasa.pds.docsite.core.Diagnostics;
import gov.nasa.pds.docsite.core.OutputMarker;
import gov.nasa.pds.docsite.core.SiteException;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Library entry point for programs that build a site in-process, such as LDDTool's {@code --docs}
 * option. It uses only this class and its nested types, so callers don't depend on the CLI,
 * picocli or the internal configuration classes.
 *
 * <pre>{@code
 * DocsSite.Result r = DocsSite.builder()
 *     .input(Path.of("export/PDS4_PDS_DD_1R00.xml"))
 *     .output(Path.of("export/docs"))
 *     .title("PDS4 Data Dictionary 1.27.0.0")
 *     .theme("modern")
 *     .messages(m -> log(m.severity(), m.text()))
 *     .build()
 *     .generate();
 * }</pre>
 *
 * <p>The settings are the defaults of {@code config/site.yaml} (the PDS4 Data Dictionary site).
 * The site is built in a temporary folder next to the output folder and moved into place only
 * when it is complete and has no errors, so a failed run never leaves a site that looks complete.
 * An existing output folder is replaced only if it is empty or was made by this generator.
 *
 * <p>The class never calls {@code System.exit}, writes nothing to standard output, keeps no
 * state between runs, and reads its stylesheets and site files from the jar, not from the
 * working directory. One instance can be run more than once.
 */
public final class DocsSite {

  /** Message severity. */
  public enum Severity {
    INFO,
    WARNING,
    ERROR
  }

  /**
   * A message from the run. {@code code} is a short identifier such as {@code SCHEMA} or {@code
   * LINK}; {@code location} may be null.
   */
  public record Message(Severity severity, String code, String text, String location) {}

  /** Outcome of a successful run. */
  public record Result(Path output, int pages, long millis, long warnings) {}

  /** Message code of an error that stops the run. */
  private static final String FATAL = "FATAL";

  private final Path input;
  private final Path output;
  private final String title;
  private final String theme;
  private final Consumer<Message> messages;

  private DocsSite(Builder b) {
    this.input = b.input;
    this.output = b.output;
    this.title = b.title;
    this.theme = b.theme;
    this.messages = b.messages;
  }

  /** Starts a builder. {@code input} and {@code output} are required. */
  public static Builder builder() {
    return new Builder();
  }

  /**
   * Builds the site. Every message is passed to the {@link Builder#messages message handler},
   * in order, whether the run succeeds or fails; a failure always ends with at least one {@link
   * Severity#ERROR} message.
   *
   * @throws DocsSiteException if the input can't be read, has errors, or the site can't be
   *     written; the output folder is then left as it was
   */
  public Result generate() throws DocsSiteException {
    Path out = output.toAbsolutePath().normalize();
    Diagnostics diag = new Diagnostics();
    Path work = null;
    try {
      Path parent = out.getParent();
      if (parent == null) {
        throw new DocsSiteException("Output folder must not be a filesystem root: " + out);
      }
      checkReplaceable(out);
      Files.createDirectories(parent);
      work = Files.createTempDirectory(parent, "." + out.getFileName() + ".tmp-");
      SiteConfig cfg = new SiteConfig();
      cfg.input = input.toAbsolutePath().normalize();
      cfg.output = work;
      cfg.title = title;
      cfg.presentation.theme = theme;
      Generator.Result r = new Generator(cfg).generate(diag);
      if (diag.hasErrors()) {
        throw new DocsSiteException(
            "Site not written: " + diag.count(Diagnostics.Severity.ERROR) + " error(s)");
      }
      replace(work, out);
      work = null;
      return new Result(out, r.pages(), r.millis(), diag.count(Diagnostics.Severity.WARNING));
    } catch (DocsSiteException e) {
      if (!diag.hasErrors()) {
        diag.error(FATAL, e.getMessage(), null);
      }
      throw e;
    } catch (SiteException e) {
      diag.error(FATAL, e.getMessage(), null);
      throw new DocsSiteException(e.getMessage(), e);
    } catch (IOException e) {
      String text = "Cannot write the site to " + out + ": " + e.getMessage();
      diag.error(FATAL, text, null);
      throw new DocsSiteException(text, e);
    } finally {
      report(diag);
      if (work != null) {
        deleteQuietly(work);
      }
    }
  }

  private static void checkReplaceable(Path out) throws DocsSiteException {
    if (!Files.exists(out)) {
      return;
    }
    if (!Files.isDirectory(out)) {
      throw new DocsSiteException("Output path exists and is not a folder: " + out);
    }
    if (!OutputMarker.isGenerated(out) && !isEmpty(out)) {
      throw new DocsSiteException(
          "Refusing to replace a non-empty folder not made by this generator: " + out);
    }
  }

  private static boolean isEmpty(Path dir) throws DocsSiteException {
    try (var s = Files.list(dir)) {
      return s.findAny().isEmpty();
    } catch (IOException e) {
      throw new DocsSiteException("Cannot read the output folder " + dir, e);
    }
  }

  /** Moves the finished site from {@code work} to {@code out}, replacing an earlier site. */
  private static void replace(Path work, Path out) throws IOException, DocsSiteException {
    checkReplaceable(out);
    if (Files.exists(out)) {
      deleteTree(out);
    }
    try {
      Files.move(work, out, StandardCopyOption.ATOMIC_MOVE);
    } catch (AtomicMoveNotSupportedException _) {
      Files.move(work, out);
    }
  }

  private void report(Diagnostics diag) {
    if (messages == null) {
      return;
    }
    for (Diagnostics.Message m : diag.messages()) {
      messages.accept(
          new Message(Severity.valueOf(m.severity().name()), m.code(), m.text(), m.location()));
    }
  }

  private static void deleteQuietly(Path dir) {
    try {
      deleteTree(dir);
    } catch (IOException _) {
      // Best effort: a leftover temporary folder is harmless and starts with a dot.
    }
  }

  private static void deleteTree(Path root) throws IOException {
    Files.walkFileTree(
        root,
        new SimpleFileVisitor<>() {
          @Override
          public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
              throws IOException {
            Files.delete(file);
            return FileVisitResult.CONTINUE;
          }

          @Override
          public FileVisitResult postVisitDirectory(Path d, IOException exc) throws IOException {
            if (exc != null) {
              throw exc;
            }
            Files.delete(d);
            return FileVisitResult.CONTINUE;
          }
        });
  }

  /** Builder for {@link DocsSite}. */
  public static final class Builder {
    private Path input;
    private Path output;
    private String title;
    private String theme = new SiteConfig().presentation.theme;
    private Consumer<Message> messages;

    private Builder() {}

    /** The DocBook 5 file to publish. Required. */
    public Builder input(Path input) {
      this.input = input;
      return this;
    }

    /** The folder the site is written to. Required. */
    public Builder output(Path output) {
      this.output = output;
      return this;
    }

    /** Site title in the page header; null (the default) uses the DocBook title. */
    public Builder title(String title) {
      this.title = title;
      return this;
    }

    /** Theme: {@code legacy} (the default) or {@code modern}. */
    public Builder theme(String theme) {
      this.theme = theme;
      return this;
    }

    /** Receives every message of a run; null (the default) discards them. */
    public Builder messages(Consumer<Message> messages) {
      this.messages = messages;
      return this;
    }

    /**
     * Checks the settings and creates the generator.
     *
     * @throws IllegalArgumentException if {@code input} or {@code output} is missing or the theme
     *     is unknown
     */
    public DocsSite build() {
      if (input == null) {
        throw new IllegalArgumentException("input is required");
      }
      if (output == null) {
        throw new IllegalArgumentException("output is required");
      }
      Objects.requireNonNull(theme, "theme");
      if (!SiteConfig.Presentation.THEMES.contains(theme)) {
        throw new IllegalArgumentException(
            "Unknown theme '" + theme + "'; expected one of " + SiteConfig.Presentation.THEMES);
      }
      return new DocsSite(this);
    }
  }
}
