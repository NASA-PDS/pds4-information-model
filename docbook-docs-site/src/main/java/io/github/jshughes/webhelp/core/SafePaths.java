package io.github.jshughes.webhelp.core;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;

/** Path-containment checks used to keep reads and writes inside approved directories. */
public final class SafePaths {

  private SafePaths() {}

  /** Absolute, normalised form of {@code p}, resolving symlinks for the existing prefix. */
  public static Path canonical(Path p) {
    Path abs = p.toAbsolutePath().normalize();
    try {
      // Resolve symlinks on the longest existing ancestor so links cannot escape a root.
      Path existing = abs;
      Path rest = null;
      while (existing != null && !Files.exists(existing)) {
        Path name = existing.getFileName();
        rest = rest == null ? name : name.resolve(rest);
        existing = existing.getParent();
      }
      if (existing == null) {
        return abs;
      }
      Path real = existing.toRealPath();
      return rest == null ? real : real.resolve(rest).normalize();
    } catch (IOException e) {
      return abs;
    }
  }

  /** True if {@code candidate} is {@code root} or lies beneath it. */
  public static boolean isWithin(Path candidate, Path root) {
    return canonical(candidate).startsWith(canonical(root));
  }

  /** True if {@code candidate} lies within any of {@code roots}. */
  public static boolean isWithinAny(Path candidate, Collection<Path> roots) {
    Path c = canonical(candidate);
    for (Path r : roots) {
      if (c.startsWith(canonical(r))) {
        return true;
      }
    }
    return false;
  }

  /**
   * Resolves {@code relative} against {@code root} and fails if the result escapes the root
   * (for example through {@code ..} segments or an absolute path).
   */
  public static Path resolveWithin(Path root, String relative) {
    Path resolved = canonical(root.resolve(relative));
    if (!resolved.startsWith(canonical(root))) {
      throw new WebHelpException("Path escapes approved directory: " + relative);
    }
    return resolved;
  }

  /** Parent directory of the absolute form of {@code p}; fails clearly for filesystem roots. */
  public static Path parent(Path p) {
    Path parent = p.toAbsolutePath().getParent();
    if (parent == null) {
      throw new WebHelpException("Path has no parent directory: " + p);
    }
    return parent;
  }

  /** File name of {@code p} as a string; fails clearly for filesystem roots. */
  public static String fileName(Path p) {
    Path name = p.getFileName();
    if (name == null) {
      throw new WebHelpException("Path has no file name: " + p);
    }
    return name.toString();
  }

  /** Converts a file: URI to a path, or returns null for any other scheme. */
  public static Path fileUriToPath(URI uri) {
    if (uri == null || !"file".equalsIgnoreCase(uri.getScheme())) {
      return null;
    }
    return Path.of(uri);
  }
}
