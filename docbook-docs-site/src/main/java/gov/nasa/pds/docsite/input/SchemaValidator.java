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
package gov.nasa.pds.docsite.input;

import gov.nasa.pds.docsite.core.SafePaths;
import com.thaiopensource.util.PropertyMapBuilder;
import com.thaiopensource.validate.ValidateProperty;
import com.thaiopensource.validate.ValidationDriver;
import gov.nasa.pds.docsite.core.Diagnostics;
import gov.nasa.pds.docsite.core.SiteException;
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

  private static final String MESSAGE_CODE = "SCHEMA";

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
      throw new SiteException("Bundled DocBook schema missing: " + SCHEMA);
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
              diag.error(MESSAGE_CODE, e.getMessage(), loc);
            } else {
              diag.warn(MESSAGE_CODE, e.getMessage(), loc);
            }
          }
        };
    PropertyMapBuilder props = new PropertyMapBuilder();
    props.put(ValidateProperty.ERROR_HANDLER, handler);
    props.put(ValidateProperty.XML_READER_CREATOR, secureXml::newReader);
    ValidationDriver driver = new ValidationDriver(props.toPropertyMap());
    try {
      if (!driver.loadSchema(new InputSource(schema.toExternalForm()))) {
        throw new SiteException("Bundled DocBook schema could not be loaded");
      }
      boolean valid = driver.validate(new InputSource(file.toAbsolutePath().toUri().toString()));
      if (count[0] > MAX_REPORTS) {
        diag.add(
            fatal ? Diagnostics.Severity.ERROR : Diagnostics.Severity.WARNING,
            MESSAGE_CODE,
            (count[0] - MAX_REPORTS) + " further schema message(s) not listed",
            null);
      }
      diag.info("SCHEMA-RESULT", valid ? "Valid DocBook 5.0" : "Not valid against DocBook 5.0");
      return valid;
    } catch (IOException | SAXException e) {
      throw new SiteException("Schema validation failed: " + e.getMessage(), e);
    }
  }
}
