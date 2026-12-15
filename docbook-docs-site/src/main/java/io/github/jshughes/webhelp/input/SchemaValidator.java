package io.github.jshughes.webhelp.input;

import io.github.jshughes.webhelp.core.SafePaths;
import com.thaiopensource.util.PropertyMapBuilder;
import com.thaiopensource.validate.ValidateProperty;
import com.thaiopensource.validate.ValidationDriver;
import io.github.jshughes.webhelp.core.Diagnostics;
import io.github.jshughes.webhelp.core.WebHelpException;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Path;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/** Validates DocBook 5 documents against the bundled DocBook 5.0 RELAX NG schema using Jing. */
public final class SchemaValidator {

  /** Classpath location of the bundled schema. */
  public static final String SCHEMA = "/schema/docbook-5.0/docbook.rng";

  private static final int MAX_REPORTS = 50;

  private final SecureXml secureXml;

  public SchemaValidator(SecureXml secureXml) {
    this.secureXml = secureXml;
  }

  /**
   * Validates {@code file}; schema violations are reported as errors when {@code fatal} is true and
   * as warnings otherwise.
   *
   * @return true if the document is valid
   */
  public boolean validate(Path file, Diagnostics diag, boolean fatal) {
    URL schema = SchemaValidator.class.getResource(SCHEMA);
    if (schema == null) {
      throw new WebHelpException("Bundled DocBook schema missing: " + SCHEMA);
    }
    int[] count = {0};
    ErrorHandler handler =
        new ErrorHandler() {
          @Override
          public void warning(SAXParseException e) {
            report(e, false);
          }

          @Override
          public void error(SAXParseException e) {
            report(e, true);
          }

          @Override
          public void fatalError(SAXParseException e) {
            report(e, true);
          }

          private void report(SAXParseException e, boolean isError) {
            if (++count[0] > MAX_REPORTS) {
              return;
            }
            String loc = SafePaths.fileName(file) + ":" + e.getLineNumber() + ":" + e.getColumnNumber();
            if (isError && fatal) {
              diag.error("SCHEMA", e.getMessage(), loc);
            } else {
              diag.warn("SCHEMA", e.getMessage(), loc);
            }
          }
        };
    PropertyMapBuilder props = new PropertyMapBuilder();
    props.put(ValidateProperty.ERROR_HANDLER, handler);
    props.put(ValidateProperty.XML_READER_CREATOR, secureXml::newReader);
    ValidationDriver driver = new ValidationDriver(props.toPropertyMap());
    try {
      if (!driver.loadSchema(new InputSource(schema.toExternalForm()))) {
        throw new WebHelpException("Bundled DocBook schema could not be loaded");
      }
      boolean valid = driver.validate(new InputSource(file.toAbsolutePath().toUri().toString()));
      if (count[0] > MAX_REPORTS) {
        diag.add(
            fatal ? Diagnostics.Severity.ERROR : Diagnostics.Severity.WARNING,
            "SCHEMA",
            (count[0] - MAX_REPORTS) + " further schema message(s) not listed",
            null);
      }
      diag.info("SCHEMA-RESULT", valid ? "Valid DocBook 5.0" : "Not valid against DocBook 5.0");
      return valid;
    } catch (IOException | SAXException e) {
      throw new WebHelpException("Schema validation failed: " + e.getMessage(), e);
    }
  }
}
