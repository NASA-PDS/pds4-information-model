package io.github.jshughes.webhelp.input;

import io.github.jshughes.webhelp.core.SafePaths;
import io.github.jshughes.webhelp.core.WebHelpException;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.catalog.CatalogFeatures;
import javax.xml.catalog.CatalogManager;
import javax.xml.catalog.CatalogResolver;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXNotRecognizedException;
import org.xml.sax.SAXNotSupportedException;
import org.xml.sax.XMLReader;
import org.xml.sax.ext.EntityResolver2;

/**
 * Factory for hardened SAX parsers.
 *
 * <p>Protections against XML External Entity (XXE) and related attacks:
 *
 * <ul>
 *   <li>JAXP secure processing (entity expansion, depth and size limits);
 *   <li>external DTDs and entities are resolved only through configured XML catalogs or as
 *       {@code file:} URIs inside the approved roots; anything else (including any network URI)
 *       is refused with an error;
 *   <li>XInclude is not processed.
 * </ul>
 */
public final class SecureXml {

  private final List<Path> approvedRoots;
  private final CatalogResolver catalog;

  /**
   * @param approvedRoots directories from which external entities may be read
   * @param catalogs XML catalog files (may be empty)
   */
  public SecureXml(List<Path> approvedRoots, List<Path> catalogs) {
    this.approvedRoots = List.copyOf(approvedRoots);
    if (catalogs.isEmpty()) {
      this.catalog = null;
    } else {
      CatalogFeatures features =
          CatalogFeatures.builder()
              .with(CatalogFeatures.Feature.PREFER, "public")
              .with(CatalogFeatures.Feature.RESOLVE, "continue")
              .build();
      URI[] uris = catalogs.stream().map(p -> p.toAbsolutePath().toUri()).toArray(URI[]::new);
      this.catalog = CatalogManager.catalogResolver(features, uris);
    }
  }

  /** Creates a namespace-aware, hardened XMLReader. */
  public XMLReader newReader() {
    try {
      SAXParserFactory f = SAXParserFactory.newInstance();
      f.setNamespaceAware(true);
      f.setValidating(false);
      f.setXIncludeAware(false);
      f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      trySet(f, "http://apache.org/xml/features/nonvalidating/load-external-dtd", true);
      XMLReader reader = f.newSAXParser().getXMLReader();
      reader.setEntityResolver(new GuardedResolver());
      return reader;
    } catch (ParserConfigurationException | SAXException e) {
      throw new WebHelpException("Cannot create secure XML parser: " + e.getMessage(), e);
    }
  }

  private static void trySet(SAXParserFactory f, String feature, boolean value) {
    try {
      f.setFeature(feature, value);
    } catch (ParserConfigurationException | SAXNotRecognizedException | SAXNotSupportedException e) {
      // Feature unsupported by this parser implementation; the GuardedResolver still applies.
    }
  }

  /** Resolves external entities through the catalog and the approved roots only. */
  private final class GuardedResolver implements EntityResolver2 {

    @Override
    public InputSource getExternalSubset(String name, String baseUri) {
      return null;
    }

    @Override
    public InputSource resolveEntity(String publicId, String systemId) throws SAXException {
      return resolveEntity(null, publicId, null, systemId);
    }

    @Override
    public InputSource resolveEntity(String name, String publicId, String baseUri, String systemId)
        throws SAXException {
      if (catalog != null) {
        InputSource fromCatalog = catalog.resolveEntity(publicId, systemId);
        if (fromCatalog != null && fromCatalog.getSystemId() != null) {
          return approve(fromCatalog.getSystemId(), publicId, systemId);
        }
      }
      if (systemId == null) {
        throw new SAXException("External entity without system identifier is not permitted");
      }
      URI resolved;
      try {
        resolved = baseUri == null ? URI.create(systemId) : URI.create(baseUri).resolve(systemId);
      } catch (IllegalArgumentException e) {
        throw new SAXException("Invalid entity URI: " + systemId, e);
      }
      return approve(resolved.toString(), publicId, systemId);
    }

    private InputSource approve(String uri, String publicId, String original) throws SAXException {
      Path p;
      try {
        p = SafePaths.fileUriToPath(URI.create(uri));
      } catch (IllegalArgumentException e) {
        p = null;
      }
      if (p == null || !SafePaths.isWithinAny(p, approvedRoots)) {
        throw new SAXException(
            "External entity not permitted (outside approved directories or not a local file): "
                + original
                + " — add an XML catalog entry mapping it to a local copy");
      }
      InputSource in = new InputSource(p.toUri().toString());
      in.setPublicId(publicId);
      return in;
    }
  }
}
