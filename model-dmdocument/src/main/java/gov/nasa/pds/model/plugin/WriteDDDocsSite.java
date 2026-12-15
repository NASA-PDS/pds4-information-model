// Copyright 2019, California Institute of Technology ("Caltech").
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
package gov.nasa.pds.model.plugin;

import java.nio.file.Path;
import gov.nasa.pds.model.plugin.util.Utility;
import gov.nasa.pds.docsite.DocsSite;
import gov.nasa.pds.docsite.DocsSiteException;

/**
 * Generates the browsable Data Dictionary documentation site (--docs) from the Data Dictionary
 * DocBook file, using the docbook-docs-site module in-process, with its modern theme. The site is
 * written to export/docs.
 *
 * <p>A failure is reported as an error and never stops LDDTool: every other artifact is still
 * written, and the library leaves no half-written site behind.
 */
class WriteDDDocsSite {

  static final String SITE_DIR = "export/docs";

  /** The site's look: the docbook-docs-site modern theme. */
  static final String THEME = "modern";

  private boolean errorReported = false;

  /**
   * Writes the site.
   *
   * @param lDocBookFileSpec the Data Dictionary DocBook file just written by WriteDOMDocBook
   */
  public void write(String lDocBookFileSpec) {
    String lSiteDir = DMDocument.getOutputDirPath() + SITE_DIR;
    try {
      DocsSite.Result lResult = DocsSite.builder()
          .input(Path.of(lDocBookFileSpec))
          .output(Path.of(lSiteDir))
          .theme(THEME)
          .messages(this::register)
          .build()
          .generate();
      DMDocument.dmProcessState.setRelativeFileSpecDDDocsSite(lSiteDir + "/index.html");
      Utility.registerMessage("1>info " + "Data Dictionary documentation site written to "
          + lSiteDir + ": " + lResult.pages() + " pages");
    } catch (DocsSiteException | RuntimeException e) {
      reportFailure(e.getMessage());
    } catch (LinkageError e) {
      // the library or one of its dependencies is missing from lib/
      reportFailure("the documentation site generator could not be loaded (" + e + ")");
    }
  }

  private void register(DocsSite.Message lMessage) {
    String lLevel;
    switch (lMessage.severity()) {
      case ERROR:
        lLevel = "1>error ";
        errorReported = true;
        break;
      case WARNING:
        lLevel = "1>warning ";
        break;
      default:
        lLevel = "0>info ";
        break;
    }
    String lLocation = lMessage.location() == null ? "" : " [" + lMessage.location() + "]";
    Utility.registerMessage(lLevel + "Data Dictionary documentation site: " + lMessage.code() + ": "
        + lMessage.text() + lLocation);
  }

  private void reportFailure(String lReason) {
    if (!errorReported) {
      Utility.registerMessage(
          "1>error " + "Data Dictionary documentation site not written: " + lReason);
    }
  }
}
