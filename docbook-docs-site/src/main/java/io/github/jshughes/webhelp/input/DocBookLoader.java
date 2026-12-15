package io.github.jshughes.webhelp.input;

import io.github.jshughes.webhelp.core.Diagnostics;
import io.github.jshughes.webhelp.core.WebHelpException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.xml.transform.sax.SAXSource;
import net.sf.saxon.s9api.DocumentBuilder;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XdmNode;
import org.xml.sax.InputSource;

/** Loads DocBook XML through the hardened parser and runs the content audit. */
public final class DocBookLoader {

  private final Processor processor;
  private final SecureXml secureXml;

  public DocBookLoader(Processor processor, SecureXml secureXml) {
    this.processor = processor;
    this.secureXml = secureXml;
  }

  /** Parses {@code file}; throws {@link WebHelpException} if it is missing or malformed. */
  public DocBookDocument load(Path file, Diagnostics diag) {
    if (!Files.isRegularFile(file)) {
      throw new WebHelpException("Input file not found: " + file);
    }
    DocumentBuilder builder = processor.newDocumentBuilder();
    builder.setLineNumbering(true);
    builder.setDTDValidation(false);
    SAXSource source =
        new SAXSource(secureXml.newReader(), new InputSource(file.toAbsolutePath().toUri().toString()));
    XdmNode doc;
    try {
      doc = builder.build(source);
    } catch (SaxonApiException e) {
      throw new WebHelpException("Malformed XML in " + file + ": " + e.getMessage(), e);
    }
    return new ContentAudit(diag).audit(file, doc);
  }
}
