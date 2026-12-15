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
package gov.nasa.pds.docsite.transform;

import gov.nasa.pds.docsite.core.Diagnostics;
import gov.nasa.pds.docsite.core.SafePaths;
import gov.nasa.pds.docsite.core.SiteException;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import javax.xml.transform.Source;
import javax.xml.transform.stream.StreamSource;
import net.sf.saxon.lib.Feature;
import net.sf.saxon.lib.ResourceRequest;
import net.sf.saxon.lib.ResourceResolver;
import net.sf.saxon.s9api.Destination;
import net.sf.saxon.s9api.ItemType;
import net.sf.saxon.s9api.Message;
import net.sf.saxon.s9api.NullDestination;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.QName;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XdmAtomicValue;
import net.sf.saxon.s9api.XdmNode;
import net.sf.saxon.s9api.XdmNodeKind;
import net.sf.saxon.s9api.XdmValue;
import net.sf.saxon.s9api.Xslt30Transformer;
import net.sf.saxon.s9api.XsltCompiler;
import net.sf.saxon.s9api.XsltExecutable;
import net.sf.saxon.trans.XPathException;

/**
 * Runs the DocBook XSL pipeline ({@code xslt/site.xsl}, which imports the bundled DocBook XSL
 * 1.79.2) with Saxon-HE, writing chunked pages into the output directory.
 *
 * <p>Sandboxing: stylesheets may read only the bundled stylesheet tree, the directory of a user
 * stylesheet, and the approved input directories; only {@code file:} and {@code jar:} URIs are
 * permitted (no network). Every {@code xsl:result-document} target must lie inside the output
 * directory.
 */
public final class DocBookTransformer {

  /** Classpath location of the main stylesheet. */
  public static final String STYLESHEET = "/xslt/site.xsl";

  /** URI a customisation stylesheet uses to import the bundled stylesheet. */
  public static final String BUNDLED_ALIAS = "urn:x-docbook-docs-site:site.xsl";

  /** Manifest written by the stylesheet next to the pages and removed after reading. */
  public static final String TOC_MANIFEST = "wh-toc.xml";

  private static final String WH_NS = "urn:x-docbook-docs-site";

  private final Processor processor;
  private final List<String> allowedPrefixes = new ArrayList<>();
  private final List<Path> approvedRoots;
  private final XsltExecutable executable;

  /**
   * Compiles the stylesheet.
   *
   * @param processor Saxon processor (shared with the loader)
   * @param userStylesheet optional customisation stylesheet that imports site.xsl
   * @param approvedRoots directories the transformation may read
   */
  public DocBookTransformer(Processor processor, Path userStylesheet, List<Path> approvedRoots) {
    this.processor = processor;
    this.approvedRoots = List.copyOf(approvedRoots);
    // Saxon-HE has no reflexive Java extension functions. ALLOW_EXTERNAL_FUNCTIONS is left at its
    // default because disabling it also disables xsl:result-document; writes are instead confined
    // by the result-document handler in transform().
    processor.setConfigurationProperty(Feature.ALLOWED_PROTOCOLS, "file,jar");

    URL bundled = DocBookTransformer.class.getResource(STYLESHEET);
    if (bundled == null) {
      throw new SiteException("Bundled stylesheet missing: " + STYLESHEET);
    }
    String bundledUri = bundled.toExternalForm();
    allowedPrefixes.add(bundledUri.substring(0, bundledUri.length() - STYLESHEET.length() + 1));

    String mainUri = bundledUri;
    if (userStylesheet != null) {
      if (!Files.isRegularFile(userStylesheet)) {
        throw new SiteException("Custom stylesheet not found: " + userStylesheet);
      }
      Path dir = SafePaths.parent(SafePaths.canonical(userStylesheet));
      allowedPrefixes.add(dir.toUri().toString());
      mainUri = SafePaths.canonical(userStylesheet).toUri().toString();
    }

    XsltCompiler compiler = processor.newXsltCompiler();
    compiler.setResourceResolver(new SandboxResolver());
    List<String> compileErrors = new ArrayList<>();
    compiler.setErrorReporter(
        err -> {
          if (!err.isWarning()) {
            compileErrors.add(err.getMessage());
          }
        });
    try {
      executable = compiler.compile(new StreamSource(mainUri));
    } catch (SaxonApiException e) {
      throw new SiteException(
          "Cannot compile stylesheet " + mainUri + ": " + e.getMessage() + " " + compileErrors, e);
    }
  }

  /** Bundled stylesheet URI, so a user stylesheet can import it via the catalog-free URI. */
  public static String bundledStylesheetUri() {
    URL u = DocBookTransformer.class.getResource(STYLESHEET);
    return u == null ? null : u.toExternalForm();
  }

  /**
   * Transforms {@code source} into {@code outputDir}.
   *
   * <p>The source is passed unparsed (a {@code SAXSource} over the hardened reader) so that Saxon
   * builds the tree itself, applying the stylesheet's {@code xsl:strip-space} rules. This is about
   * twice as fast for DocBook XSL as transforming a tree pre-built with a DocumentBuilder.
   *
   * @param params stylesheet parameters (DocBook and {@code wh.*})
   * @return the table of contents read from the manifest
   */
  public TocEntry transform(
      Source source, Path outputDir, Map<String, String> params, Diagnostics diag) {
    Path out = SafePaths.canonical(outputDir);
    Xslt30Transformer t = executable.load30();
    t.setResourceResolver(new SandboxResolver());
    t.setBaseOutputURI(out.resolve("_principal.out").toUri().toString());
    AtomicInteger pages = new AtomicInteger();
    t.setResultDocumentHandler(
        uri -> {
          Path target = SafePaths.fileUriToPath(uri);
          if (target == null || !SafePaths.isWithin(target, out)) {
            throw new SiteException("Refusing to write outside the output directory: " + uri);
          }
          try {
            Files.createDirectories(SafePaths.parent(target));
          } catch (IOException e) {
            throw new SiteException("Cannot create " + SafePaths.parent(target), e);
          }
          pages.incrementAndGet();
          return processor.newSerializer(target.toFile());
        });
    t.setMessageHandler(m -> onMessage(m, diag));

    try {
      Map<QName, XdmValue> p = new HashMap<>();
      for (Map.Entry<String, String> e : params.entrySet()) {
        p.put(new QName(e.getKey()), new XdmAtomicValue(e.getValue(), ItemType.UNTYPED_ATOMIC));
      }
      t.setStylesheetParameters(p);
      Destination none = new NullDestination();
      t.transform(source, none);
    } catch (SaxonApiException e) {
      throw new SiteException("Transformation failed: " + e.getMessage(), e);
    } catch (net.sf.saxon.s9api.SaxonApiUncheckedException e) {
      throw new SiteException("Transformation failed: " + e.getMessage(), e);
    }
    diag.info("TRANSFORM", "Wrote " + (pages.get() - 1) + " pages");
    return readManifest(out.resolve(TOC_MANIFEST));
  }

  private static void onMessage(Message m, Diagnostics diag) {
    String text = m.getStringValue().trim();
    if (text.isEmpty()) {
      return;
    }
    String loc = null;
    if (m.getLocation() != null && m.getLocation().getSystemId() != null) {
      String sys = m.getLocation().getSystemId();
      loc = sys.substring(sys.lastIndexOf('/') + 1) + ":" + m.getLocation().getLineNumber();
    }
    if (m.isTerminate()) {
      diag.error("XSL", text, loc);
    } else if (text.startsWith("Note:") || text.startsWith("Computing chunks")) {
      diag.info("XSL", text);
    } else {
      diag.warn("XSL", text, loc);
    }
  }

  private TocEntry readManifest(Path manifest) {
    if (!Files.isRegularFile(manifest)) {
      throw new SiteException("Stylesheet did not produce the TOC manifest " + manifest);
    }
    try {
      XdmNode doc = processor.newDocumentBuilder().build(manifest.toFile());
      XdmNode root = null;
      for (XdmNode c : doc.children()) {
        if (c.getNodeKind() == XdmNodeKind.ELEMENT) {
          root = c;
        }
      }
      if (root == null) {
        throw new SiteException("Empty TOC manifest");
      }
      TocEntry top =
          new TocEntry(
              root.getAttributeValue(new QName("href")),
              root.getAttributeValue(new QName("title")),
              "root",
              null,
              null);
      addChildren(root, top);
      Files.delete(manifest);
      return top;
    } catch (SaxonApiException | IOException e) {
      throw new SiteException("Cannot read TOC manifest: " + e.getMessage(), e);
    }
  }

  private static void addChildren(XdmNode el, TocEntry parent) {
    QName entry = new QName(WH_NS, "entry");
    QName xmlId = new QName("http://www.w3.org/XML/1998/namespace", "id");
    for (XdmNode c : el.children()) {
      if (c.getNodeKind() == XdmNodeKind.ELEMENT && c.getNodeName().equals(entry)) {
        TocEntry e =
            new TocEntry(
                c.getAttributeValue(new QName("href")),
                c.getAttributeValue(new QName("title")),
                c.getAttributeValue(new QName("kind")),
                c.getAttributeValue(xmlId),
                parent);
        parent.children().add(e);
        addChildren(c, e);
      }
    }
  }

  private static boolean isAbsolute(String uri) {
    return uri.matches("^[a-zA-Z][a-zA-Z0-9+.-]*:.*");
  }

  /**
   * Resolves {@code rel} against {@code base}. {@code java.net.URI} cannot resolve against opaque
   * {@code jar:} URIs, so the path inside the archive is resolved separately.
   */
  static String resolveAgainst(String base, String rel) throws XPathException {
    try {
      if (isAbsolute(rel)) {
        return new URI(rel).toString();
      }
      int bang = base.indexOf("!/");
      if (base.startsWith("jar:") && bang > 0) {
        String inner = new URI(base.substring(bang + 1)).resolve(rel).normalize().toString();
        if (inner.startsWith("/..")) {
          throw new XPathException("Path escapes archive: " + rel);
        }
        return base.substring(0, bang + 1) + inner;
      }
      return new URI(base).resolve(rel).normalize().toString();
    } catch (URISyntaxException | IllegalArgumentException e) {
      throw new XPathException("Invalid URI: " + rel);
    }
  }

  /** Permits reads from the bundled stylesheets, the user stylesheet dir and approved roots. */
  private final class SandboxResolver implements ResourceResolver {
    @Override
    public Source resolve(ResourceRequest request) throws XPathException {
      String uri = request.uri;
      if ((uri == null || !isAbsolute(uri))
          && request.relativeUri != null
          && request.baseUri != null) {
        uri = resolveAgainst(request.baseUri, request.relativeUri);
      }
      if (uri == null) {
        return null;
      }
      if (BUNDLED_ALIAS.equals(uri)) {
        return new StreamSource(bundledStylesheetUri());
      }
      // Return the fully resolved Source ourselves: Saxon's default resolution cannot resolve
      // relative references against jar: base URIs (as used when running from the packaged jar).
      for (String prefix : allowedPrefixes) {
        if (uri.startsWith(prefix)) {
          return new StreamSource(uri);
        }
      }
      try {
        Path p = SafePaths.fileUriToPath(new URI(uri));
        if (p != null && SafePaths.isWithinAny(p, approvedRoots)) {
          return new StreamSource(uri);
        }
      } catch (URISyntaxException | IllegalArgumentException e) {
        // fall through to denial
      }
      throw new XPathException("Access denied by sandbox: " + uri);
    }
  }
}
