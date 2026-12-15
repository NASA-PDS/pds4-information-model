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
package gov.nasa.pds.docsite.core;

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
      throw new SiteException("Path escapes approved directory: " + relative);
    }
    return resolved;
  }

  /** Parent directory of the absolute form of {@code p}; fails clearly for filesystem roots. */
  public static Path parent(Path p) {
    Path parent = p.toAbsolutePath().getParent();
    if (parent == null) {
      throw new SiteException("Path has no parent directory: " + p);
    }
    return parent;
  }

  /** File name of {@code p} as a string; fails clearly for filesystem roots. */
  public static String fileName(Path p) {
    Path name = p.getFileName();
    if (name == null) {
      throw new SiteException("Path has no file name: " + p);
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
