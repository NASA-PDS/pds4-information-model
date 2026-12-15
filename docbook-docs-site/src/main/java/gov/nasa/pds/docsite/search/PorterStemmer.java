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
package gov.nasa.pds.docsite.search;

/**
 * The Porter (1980) English stemming algorithm.
 *
 * <p>Implemented from M.F. Porter, "An algorithm for suffix stripping", Program 14(3), 1980, and
 * the published algorithm description at https://tartarus.org/martin/PorterStemmer/. The same
 * algorithm is implemented in {@code site/search/search.js}; both are verified against Porter's
 * published vocabulary and output lists so that index-time and query-time stems always agree.
 *
 * <p>Instances are not thread-safe; {@link #stem(String)} is a convenience that allocates one.
 */
public final class PorterStemmer {

  private char[] b;
  private int k; // end of current word (inclusive)
  private int j; // general offset into the word

  /** Stems a lower-case word. Words of length ≤ 2 are returned unchanged. */
  public static String stem(String word) {
    return new PorterStemmer().apply(word);
  }

  /** Stems {@code word} with this instance. */
  public String apply(String word) {
    if (word.length() <= 2) {
      return word;
    }
    b = word.toCharArray();
    k = b.length - 1;
    j = 0;
    step1ab();
    step1c();
    step2();
    step3();
    step4();
    step5();
    return new String(b, 0, k + 1);
  }

  /** True if b[i] is a consonant. 'y' is a consonant at the start or after a vowel. */
  private boolean cons(int i) {
    switch (b[i]) {
      case 'a':
      case 'e':
      case 'i':
      case 'o':
      case 'u':
        return false;
      case 'y':
        return i == 0 || !cons(i - 1);
      default:
        return true;
    }
  }

  /** Number of consonant-vowel sequences between 0 and j: [C](VC)^m[V]. */
  private int m() {
    int n = 0;
    int i = 0;
    while (true) {
      if (i > j) {
        return n;
      }
      if (!cons(i)) {
        break;
      }
      i++;
    }
    i++;
    while (true) {
      while (true) {
        if (i > j) {
          return n;
        }
        if (cons(i)) {
          break;
        }
        i++;
      }
      i++;
      n++;
      while (true) {
        if (i > j) {
          return n;
        }
        if (!cons(i)) {
          break;
        }
        i++;
      }
      i++;
    }
  }

  /** True if 0..j contains a vowel. */
  private boolean vowelInStem() {
    for (int i = 0; i <= j; i++) {
      if (!cons(i)) {
        return true;
      }
    }
    return false;
  }

  /** True if j, j-1 is a double consonant. */
  private boolean doublec(int p) {
    if (p < 1 || b[p] != b[p - 1]) {
      return false;
    }
    return cons(p);
  }

  /** True if i-2, i-1, i is consonant-vowel-consonant and the last is not w, x or y. */
  private boolean cvc(int i) {
    if (i < 2 || !cons(i) || cons(i - 1) || !cons(i - 2)) {
      return false;
    }
    char ch = b[i];
    return ch != 'w' && ch != 'x' && ch != 'y';
  }

  /** True if 0..k ends with s; sets j to the position before the suffix. */
  private boolean ends(String s) {
    int l = s.length();
    int o = k - l + 1;
    if (o < 0) {
      return false;
    }
    for (int i = 0; i < l; i++) {
      if (b[o + i] != s.charAt(i)) {
        return false;
      }
    }
    j = k - l;
    return true;
  }

  /** Replaces j+1..k with s and adjusts k. */
  private void setto(String s) {
    int l = s.length();
    int o = j + 1;
    if (o + l > b.length) {
      char[] nb = new char[o + l];
      System.arraycopy(b, 0, nb, 0, b.length);
      b = nb;
    }
    for (int i = 0; i < l; i++) {
      b[o + i] = s.charAt(i);
    }
    k = j + l;
  }

  private void r(String s) {
    if (m() > 0) {
      setto(s);
    }
  }

  /** Plurals and -ed / -ing. */
  private void step1ab() {
    if (b[k] == 's') {
      if (ends("sses")) {
        k -= 2;
      } else if (ends("ies")) {
        setto("i");
      } else if (b[k - 1] != 's') {
        k--;
      }
    }
    if (ends("eed")) {
      if (m() > 0) {
        k--;
      }
    } else if ((ends("ed") || ends("ing")) && vowelInStem()) {
      k = j;
      if (ends("at")) {
        setto("ate");
      } else if (ends("bl")) {
        setto("ble");
      } else if (ends("iz")) {
        setto("ize");
      } else if (doublec(k)) {
        k--;
        char ch = b[k];
        if (ch == 'l' || ch == 's' || ch == 'z') {
          k++;
        }
      } else if (m() == 1 && cvc(k)) {
        setto("e");
      }
    }
  }

  /** Terminal y to i when there is another vowel in the stem. */
  private void step1c() {
    if (ends("y") && vowelInStem()) {
      b[k] = 'i';
    }
  }

  /** Double suffixes to single ones (-ization to -ize, ...), when m() > 0. */
  private void step2() {
    if (k == 0) {
      return;
    }
    switch (b[k - 1]) {
      case 'a':
        if (ends("ational")) {
          r("ate");
        } else if (ends("tional")) {
          r("tion");
        }
        break;
      case 'c':
        if (ends("enci")) {
          r("ence");
        } else if (ends("anci")) {
          r("ance");
        }
        break;
      case 'e':
        if (ends("izer")) {
          r("ize");
        }
        break;
      case 'l':
        if (ends("bli")) {
          r("ble");
        } else if (ends("alli")) {
          r("al");
        } else if (ends("entli")) {
          r("ent");
        } else if (ends("eli")) {
          r("e");
        } else if (ends("ousli")) {
          r("ous");
        }
        break;
      case 'o':
        if (ends("ization")) {
          r("ize");
        } else if (ends("ation")) {
          r("ate");
        } else if (ends("ator")) {
          r("ate");
        }
        break;
      case 's':
        if (ends("alism")) {
          r("al");
        } else if (ends("iveness")) {
          r("ive");
        } else if (ends("fulness")) {
          r("ful");
        } else if (ends("ousness")) {
          r("ous");
        }
        break;
      case 't':
        if (ends("aliti")) {
          r("al");
        } else if (ends("iviti")) {
          r("ive");
        } else if (ends("biliti")) {
          r("ble");
        }
        break;
      case 'g':
        if (ends("logi")) {
          r("log");
        }
        break;
      default:
        break;
    }
  }

  /** -ic-, -full, -ness etc. */
  private void step3() {
    switch (b[k]) {
      case 'e':
        if (ends("icate")) {
          r("ic");
        } else if (ends("ative")) {
          r("");
        } else if (ends("alize")) {
          r("al");
        }
        break;
      case 'i':
        if (ends("iciti")) {
          r("ic");
        }
        break;
      case 'l':
        if (ends("ical")) {
          r("ic");
        } else if (ends("ful")) {
          r("");
        }
        break;
      case 's':
        if (ends("ness")) {
          r("");
        }
        break;
      default:
        break;
    }
  }

  /** -ant, -ence etc. in context <c>vcvc<v>. */
  private void step4() {
    if (k == 0) {
      return;
    }
    switch (b[k - 1]) {
      case 'a':
        if (ends("al")) {
          break;
        }
        return;
      case 'c':
        if (ends("ance") || ends("ence")) {
          break;
        }
        return;
      case 'e':
        if (ends("er")) {
          break;
        }
        return;
      case 'i':
        if (ends("ic")) {
          break;
        }
        return;
      case 'l':
        if (ends("able") || ends("ible")) {
          break;
        }
        return;
      case 'n':
        if (ends("ant") || ends("ement") || ends("ment") || ends("ent")) {
          break;
        }
        return;
      case 'o':
        if (ends("ion") && j >= 0 && (b[j] == 's' || b[j] == 't')) {
          break;
        }
        if (ends("ou")) {
          break;
        }
        return;
      case 's':
        if (ends("ism")) {
          break;
        }
        return;
      case 't':
        if (ends("ate") || ends("iti")) {
          break;
        }
        return;
      case 'u':
        if (ends("ous")) {
          break;
        }
        return;
      case 'v':
        if (ends("ive")) {
          break;
        }
        return;
      case 'z':
        if (ends("ize")) {
          break;
        }
        return;
      default:
        return;
    }
    if (m() > 1) {
      k = j;
    }
  }

  /** Removes a final -e if m() > 1, and changes -ll to -l if m() > 1. */
  private void step5() {
    j = k;
    if (b[k] == 'e') {
      int a = m();
      if (a > 1 || (a == 1 && !cvc(k - 1))) {
        k--;
      }
    }
    if (b[k] == 'l' && doublec(k) && m() > 1) {
      k--;
    }
  }
}
