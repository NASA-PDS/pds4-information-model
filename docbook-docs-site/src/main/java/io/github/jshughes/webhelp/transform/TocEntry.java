package io.github.jshughes.webhelp.transform;

import java.util.ArrayList;
import java.util.List;

/**
 * One node of the generated table of contents: a chunked page (or the site root).
 *
 * <p>Built from the {@code wh-toc.xml} manifest written by {@code webhelp.xsl}.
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
