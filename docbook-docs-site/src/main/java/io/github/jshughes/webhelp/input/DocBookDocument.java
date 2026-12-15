package io.github.jshughes.webhelp.input;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.sf.saxon.s9api.XdmNode;

/**
 * A parsed DocBook document plus facts gathered by {@link ContentAudit}.
 *
 * @param path source file
 * @param node parsed document node
 * @param rootElement local name of the root element (book, article, ...)
 * @param version value of the root {@code version} attribute, or empty
 * @param title document title, or empty
 * @param elementCounts DocBook element name to occurrence count
 * @param resources local files referenced by {@code fileref} (relative to the source directory)
 */
public record DocBookDocument(
    Path path,
    XdmNode node,
    String rootElement,
    String version,
    String title,
    Map<String, Integer> elementCounts,
    List<String> resources) {}
