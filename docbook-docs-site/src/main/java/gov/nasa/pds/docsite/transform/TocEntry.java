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

import java.util.ArrayList;
import java.util.List;

/**
 * One node of the generated table of contents: a chunked page (or the site root).
 *
 * <p>Built from the {@code wh-toc.xml} manifest written by {@code site.xsl}.
 */
public final class TocEntry {
  private final String href;
  private final String title;
  private final String kind;
  private final String id;
  private final TocEntry parent;
  private final List<TocEntry> children = new ArrayList<>();

  public TocEntry(String href, String title, String kind, String id, TocEntry parent) {
    this.href = href;
    this.title = title;
    this.kind = kind;
    this.id = id;
    this.parent = parent;
  }

  public String href() {
    return href;
  }

  public String title() {
    return title;
  }

  /** DocBook element name (chapter, sect1, ...); "root" for the site root. */
  public String kind() {
    return kind;
  }

  /** The element's {@code xml:id}, or null. */
  public String id() {
    return id;
  }

  public TocEntry parent() {
    return parent;
  }

  public List<TocEntry> children() {
    return children;
  }

  /** Depth below the root (root = 0, chapters = 1, ...). */
  public int depth() {
    int d = 0;
    for (TocEntry p = parent; p != null; p = p.parent) {
      d++;
    }
    return d;
  }

  /** All entries in document order, excluding this one. */
  public List<TocEntry> descendants() {
    List<TocEntry> out = new ArrayList<>();
    collect(this, out);
    return out;
  }

  private static void collect(TocEntry e, List<TocEntry> out) {
    for (TocEntry c : e.children) {
      out.add(c);
      collect(c, out);
    }
  }
}
