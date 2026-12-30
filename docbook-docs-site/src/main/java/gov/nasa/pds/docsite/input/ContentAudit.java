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
import gov.nasa.pds.docsite.core.Diagnostics;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.sf.saxon.s9api.QName;
import net.sf.saxon.s9api.XdmNode;
import net.sf.saxon.s9api.XdmNodeKind;

/**
 * Static checks over a parsed DocBook document. Problems are reported, never silently dropped:
 *
 * <ul>
 *   <li>root element must be a DocBook 5 division/component (error otherwise);
 *   <li>duplicate {@code xml:id} values (error);
 *   <li>{@code linkend}/{@code endterm}/{@code linkends} targets that do not exist (error);
 *   <li>elements outside the DocBook namespace that DocBook XSL will not render (warning);
 *   <li>{@code xi:include} that was not expanded (warning);
 *   <li>{@code fileref} resources that do not exist (warning) or escape the source directory
 *       (error).
 * </ul>
 */
public final class ContentAudit {

  /** DocBook 5 namespace. */
  public static final String DB = "http://docbook.org/ns/docbook";

  private static final String XML_NS = "http://www.w3.org/XML/1998/namespace";
  private static final String XI = "http://www.w3.org/2001/XInclude";
  private static final QName XML_ID = new QName(XML_NS, "id");
  private static final Set<String> ROOTS =
      Set.of("book", "article", "set", "part", "chapter", "appendix", "reference", "refentry");

  /** Foreign namespaces that DocBook allows inside specific wrappers. */
  private static final Set<String> FOREIGN_OK =
      Set.of(
          "http://www.w3.org/1998/Math/MathML",
          "http://www.w3.org/2000/svg",
          "http://www.w3.org/1999/xhtml");

  /** Maximum individual messages of one kind before summarising. */
  private static final int MAX_REPORTS = 25;

  private final Diagnostics diag;

  public ContentAudit(Diagnostics diag) {
    this.diag = diag;
  }

  public DocBookDocument audit(Path file, XdmNode doc) {
    XdmNode root = firstElement(doc);
    if (root == null) {
      diag.error("INPUT-EMPTY", "Document has no root element", file.toString());
      return new DocBookDocument(file, doc, "", "", "", Map.of(), List.of());
    }
    String rootName = root.getNodeName().getLocalName();
    if (!DB.equals(root.getNodeName().getNamespace())) {
      diag.error(
          "INPUT-NOT-DB5",
          "Root element <"
              + root.getNodeName()
              + "> is not in the DocBook 5 namespace "
              + DB
              + " (DocBook 4 documents must be converted to DocBook 5)",
          file.toString());
    } else if (!ROOTS.contains(rootName)) {
      diag.warn("INPUT-ROOT", "Unusual root element <" + rootName + ">", file.toString());
    }

    Walk walk = new Walk(file, diag);
    walk.run(root);
    walk.reportBrokenLinks();

    String version = root.getAttributeValue(new QName("version"));
    String title = findTitle(root);
    int total = walk.counts.values().stream().mapToInt(Integer::intValue).sum();
    diag.info(
        "INPUT-SUMMARY",
        "DocBook "
            + (version == null ? "?" : version)
            + " <"
            + rootName
            + ">: "
            + total
            + " elements, "
            + walk.ids.size()
            + " IDs, "
            + walk.refs.size()
            + " links");
    return new DocBookDocument(
        file,
        doc,
        rootName,
        version == null ? "" : version,
        title,
        Map.copyOf(walk.counts),
        List.copyOf(walk.resources));
  }

  private record Ref(XdmNode node, String element, String attribute, String targets) {}

  /** One pass over a document: what was found so far, and the checks of each element. */
  private static final class Walk {
    private static final List<String> LINK_ATTRIBUTES = List.of("linkend", "endterm", "linkends");
    private static final QName FILEREF = new QName("fileref");

    private final Path file;
    private final Path baseDir;
    private final Diagnostics diag;
    private final Map<String, Integer> counts = new TreeMap<>();
    private final Set<String> ids = new HashSet<>();
    private final List<Ref> refs = new ArrayList<>();
    private final Set<String> resources = new LinkedHashSet<>();
    private final Set<String> foreignReported = new HashSet<>();
    private int duplicates;

    Walk(Path file, Diagnostics diag) {
      this.file = file;
      this.baseDir = SafePaths.parent(file);
      this.diag = diag;
    }

    /** Visits every element in document order. Iterative: documents can be deep and large. */
    void run(XdmNode root) {
      Deque<XdmNode> stack = new ArrayDeque<>();
      stack.push(root);
      while (!stack.isEmpty()) {
        XdmNode n = stack.pop();
        checkName(n);
        checkId(n);
        collectLinks(n);
        checkFileref(n);
        for (XdmNode child : childElements(n).reversed()) {
          stack.push(child);
        }
      }
    }

    private void checkName(XdmNode n) {
      QName name = n.getNodeName();
      String ns = name.getNamespace();
      if (DB.equals(ns)) {
        counts.merge(name.getLocalName(), 1, Integer::sum);
      } else if (XI.equals(ns)) {
        diag.warn(
            "INPUT-XINCLUDE",
            "Unexpanded xi:include (XInclude is not processed; pre-assemble the document)",
            location(file, n));
      } else if (!FOREIGN_OK.contains(ns) && foreignReported.add(name.getClarkName())) {
        diag.warn(
            "INPUT-FOREIGN",
            "Element <" + name + "> is not DocBook and will not be rendered",
            location(file, n));
      }
    }

    private void checkId(XdmNode n) {
      String id = n.getAttributeValue(XML_ID);
      if (id != null && !ids.add(id)) {
        duplicates++;
        if (duplicates <= MAX_REPORTS) {
          diag.error("ID-DUPLICATE", "Duplicate xml:id \"" + id + "\"", location(file, n));
        }
      }
    }

    private void collectLinks(XdmNode n) {
      for (String attr : LINK_ATTRIBUTES) {
        String v = n.getAttributeValue(new QName(attr));
        if (v != null) {
          refs.add(new Ref(n, n.getNodeName().getLocalName(), attr, v));
        }
      }
    }

    private void checkFileref(XdmNode n) {
      String fileref = n.getAttributeValue(FILEREF);
      if (fileref == null || fileref.contains(":")) {
        return;
      }
      Path target = baseDir.resolve(fileref).normalize();
      if (!target.startsWith(baseDir)) {
        diag.error(
            "RESOURCE-ESCAPE",
            "fileref \"" + fileref + "\" points outside the source directory",
            location(file, n));
      } else if (!Files.isRegularFile(target)) {
        diag.warn("RESOURCE-MISSING", "fileref \"" + fileref + "\" not found", location(file, n));
      } else {
        resources.add(baseDir.relativize(target).toString().replace('\\', '/'));
      }
    }

    /** Reports links to IDs that do not exist; call it after {@link #run}. */
    void reportBrokenLinks() {
      int broken = 0;
      for (Ref r : refs) {
        for (String target : r.targets.trim().split("\\s+")) {
          if (!target.isEmpty() && !ids.contains(target)) {
            broken++;
            if (broken <= MAX_REPORTS) {
              diag.error(
                  "LINK-BROKEN",
                  "<" + r.element + " " + r.attribute + "=\"" + target + "\"> has no matching xml:id",
                  location(file, r.node));
            }
          }
        }
      }
      if (broken > MAX_REPORTS) {
        diag.error(
            "LINK-BROKEN", (broken - MAX_REPORTS) + " further broken link(s) not listed", null);
      }
    }
  }

  private static List<XdmNode> childElements(XdmNode n) {
    List<XdmNode> children = new ArrayList<>();
    for (XdmNode c : n.children()) {
      if (c.getNodeKind() == XdmNodeKind.ELEMENT) {
        children.add(c);
      }
    }
    return children;
  }

  private static XdmNode firstElement(XdmNode doc) {
    for (XdmNode c : doc.children()) {
      if (c.getNodeKind() == XdmNodeKind.ELEMENT) {
        return c;
      }
    }
    return null;
  }

  private static String findTitle(XdmNode root) {
    for (XdmNode c : root.children()) {
      if (c.getNodeKind() != XdmNodeKind.ELEMENT) {
        continue;
      }
      String local = c.getNodeName().getLocalName();
      if ("title".equals(local)) {
        return c.getStringValue().trim();
      }
      if ("info".equals(local)) {
        for (XdmNode t : c.children()) {
          if (t.getNodeKind() == XdmNodeKind.ELEMENT
              && "title".equals(t.getNodeName().getLocalName())) {
            return t.getStringValue().trim();
          }
        }
      }
    }
    return "";
  }

  static String location(Path file, XdmNode n) {
    int line = n.getLineNumber();
    return SafePaths.fileName(file) + (line > 0 ? ":" + line : "");
  }
}
