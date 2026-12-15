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
package gov.nasa.pds.docsite.browser;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * Pixel comparison for visual regression. Two pixels differ when their perceptual (YIQ) colour
 * distance exceeds {@code threshold} (0–1, relative to the maximum distance), following the
 * approach popularised by pixelmatch. Images of different size are compared over their common
 * top-left area and the size difference is reported separately.
 */
final class ImageDiff {

  /** Comparison result. */
  record Result(int width, int height, long differing, BufferedImage diff, int widthDelta, int heightDelta) {
    double ratio() {
      return width * (double) height == 0 ? 1.0 : differing / (width * (double) height);
    }

    String summary() {
      return String.format(
          "%.2f%% of %dx%d pixels differ (size delta %+d x %+d)",
          ratio() * 100, width, height, widthDelta, heightDelta);
    }
  }

  private static final double MAX_YIQ = 35215.0;

  private ImageDiff() {}

  static BufferedImage read(byte[] png) throws IOException {
    return ImageIO.read(new ByteArrayInputStream(png));
  }

  /** Result of an aligned comparison: the best offset (dx, dy) of b relative to a. */
  record Aligned(Result result, int dx, int dy) {
    String summary() {
      return result.summary() + String.format(" at best alignment dx=%+d dy=%+d", dx, dy);
    }
  }

  /**
   * Compares after searching offsets within ±{@code maxShift} px for the alignment with the fewest
   * differing pixels, so a uniform shift of a few pixels (checked separately as a layout
   * tolerance) does not mask or exaggerate rendering differences.
   */
  static Aligned compareAligned(BufferedImage a, BufferedImage b, double threshold, int maxShift) {
    Aligned best = null;
    for (int dy = -maxShift; dy <= maxShift; dy++) {
      for (int dx = -maxShift; dx <= maxShift; dx++) {
        BufferedImage sa = crop(a, Math.max(0, -dx), Math.max(0, -dy));
        BufferedImage sb = crop(b, Math.max(0, dx), Math.max(0, dy));
        Result r = compare(sa, sb, threshold);
        if (best == null || r.ratio() < best.result().ratio()) {
          best = new Aligned(r, dx, dy);
        }
      }
    }
    return best;
  }

  private static BufferedImage crop(BufferedImage img, int x, int y) {
    return img.getSubimage(x, y, Math.max(1, img.getWidth() - x), Math.max(1, img.getHeight() - y));
  }

  static Result compare(BufferedImage a, BufferedImage b, double threshold) {
    int w = Math.min(a.getWidth(), b.getWidth());
    int h = Math.min(a.getHeight(), b.getHeight());
    BufferedImage diff = new BufferedImage(Math.max(w, 1), Math.max(h, 1), BufferedImage.TYPE_INT_RGB);
    long count = 0;
    double limit = MAX_YIQ * threshold * threshold;
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        int p = a.getRGB(x, y);
        int q = b.getRGB(x, y);
        double d = yiqDistance(p, q);
        if (d > limit && (antialiased(a, b, x, y, w, h) || antialiased(b, a, x, y, w, h))) {
          diff.setRGB(x, y, 0xf0c000); // anti-aliasing difference: shown in amber, not counted
        } else if (d > limit) {
          count++;
          diff.setRGB(x, y, 0xff2020);
        } else {
          int g = 255 - (int) ((255 - gray(p)) * 0.25);
          diff.setRGB(x, y, (g << 16) | (g << 8) | g);
        }
      }
    }
    return new Result(w, h, count, diff, b.getWidth() - a.getWidth(), b.getHeight() - a.getHeight());
  }

  static void write(BufferedImage img, Path file) throws IOException {
    Files.createDirectories(file.getParent());
    ImageIO.write(img, "png", file.toFile());
  }

  /**
   * Anti-aliasing heuristic (after Vysniauskas, "Anti-aliased pixel and intensity slope detector",
   * 2009, as used by pixelmatch): a pixel is anti-aliased when, among its 8 neighbours in {@code
   * img}, there are both darker and brighter pixels, at most two neighbours of equal brightness,
   * and the darkest or brightest neighbour sits in a flat area (≥3 identical siblings) in both
   * images — i.e. the pixel lies on an edge that exists in both renderings.
   */
  private static boolean antialiased(BufferedImage img, BufferedImage other, int x, int y, int w, int h) {
    int x0 = Math.max(x - 1, 0);
    int y0 = Math.max(y - 1, 0);
    int x2 = Math.min(x + 1, w - 1);
    int y2 = Math.min(y + 1, h - 1);
    int zeroes = (x == x0 || x == x2 || y == y0 || y == y2) ? 1 : 0;
    double min = 0;
    double max = 0;
    int minX = 0;
    int minY = 0;
    int maxX = 0;
    int maxY = 0;
    double center = gray(img.getRGB(x, y));
    for (int nx = x0; nx <= x2; nx++) {
      for (int ny = y0; ny <= y2; ny++) {
        if (nx == x && ny == y) {
          continue;
        }
        double delta = gray(img.getRGB(nx, ny)) - center;
        if (delta == 0) {
          if (++zeroes > 2) {
            return false;
          }
        } else if (delta < min) {
          min = delta;
          minX = nx;
          minY = ny;
        } else if (delta > max) {
          max = delta;
          maxX = nx;
          maxY = ny;
        }
      }
    }
    if (min == 0 || max == 0) {
      return false;
    }
    return (manySiblings(img, minX, minY, w, h) && manySiblings(other, minX, minY, w, h))
        || (manySiblings(img, maxX, maxY, w, h) && manySiblings(other, maxX, maxY, w, h));
  }

  private static boolean manySiblings(BufferedImage img, int x, int y, int w, int h) {
    int x0 = Math.max(x - 1, 0);
    int y0 = Math.max(y - 1, 0);
    int x2 = Math.min(x + 1, w - 1);
    int y2 = Math.min(y + 1, h - 1);
    int c = img.getRGB(x, y);
    int zeroes = (x == x0 || x == x2 || y == y0 || y == y2) ? 1 : 0;
    for (int nx = x0; nx <= x2; nx++) {
      for (int ny = y0; ny <= y2; ny++) {
        if ((nx != x || ny != y) && img.getRGB(nx, ny) == c && ++zeroes > 2) {
          return true;
        }
      }
    }
    return false;
  }

  private static int gray(int rgb) {
    return (int) (0.299 * ((rgb >> 16) & 255) + 0.587 * ((rgb >> 8) & 255) + 0.114 * (rgb & 255));
  }

  private static double yiqDistance(int p, int q) {
    double r1 = (p >> 16) & 255;
    double g1 = (p >> 8) & 255;
    double b1 = p & 255;
    double r2 = (q >> 16) & 255;
    double g2 = (q >> 8) & 255;
    double b2 = q & 255;
    double y = (r1 - r2) * 0.29889531 + (g1 - g2) * 0.58662247 + (b1 - b2) * 0.11448223;
    double i = (r1 - r2) * 0.59597799 - (g1 - g2) * 0.27417610 - (b1 - b2) * 0.32180189;
    double qq = (r1 - r2) * 0.21147017 - (g1 - g2) * 0.52261711 + (b1 - b2) * 0.31114694;
    return 0.5053 * y * y + 0.299 * i * i + 0.1957 * qq * qq;
  }
}
