/*
 * docbook-docs-site — client-side search
 * Copyright 2026, California Institute of Technology ("Caltech").
 * U.S. Government sponsorship acknowledged.
 *
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * * Redistributions of source code must retain the above copyright notice,
 * this list of conditions and the following disclaimer.
 * * Redistributions must reproduce the above copyright notice, this list of
 * conditions and the following disclaimer in the documentation and/or other
 * materials provided with the distribution.
 * * Neither the name of Caltech nor its operating division, the Jet Propulsion
 * Laboratory, nor the names of its contributors may be used to endorse or
 * promote products derived from this software without specific prior written
 * permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * Original implementation. The tokenizer and Porter stemmer mirror
 * gov.nasa.pds.docsite.search.Tokenizer / PorterStemmer exactly, so query terms match
 * index terms. The index (search/index-data.js) is loaded lazily with a <script> element, which
 * works from file:// as well as http(s).
 *
 * Query language:
 *   word word      pages containing any word; ranked by number of matched words, then score
 *   a AND b        both required (also: +b)          a OR b   either (default)
 *   NOT a          exclude (also: -a)                "a b"    phrase (all words; exact
 *   prefix*        words starting with prefix                  adjacency checked over http)
 */
(function () {
  'use strict';

  // ------------------------------------------------------------ Porter stemmer
  var PorterStemmer = (function () {
    var b, k, j;
    function cons(i) {
      switch (b[i]) {
        case 'a': case 'e': case 'i': case 'o': case 'u': return false;
        case 'y': return i === 0 ? true : !cons(i - 1);
        default: return true;
      }
    }
    function m() {
      var n = 0, i = 0;
      for (;;) { if (i > j) { return n; } if (!cons(i)) { break; } i++; }
      i++;
      for (;;) {
        for (;;) { if (i > j) { return n; } if (cons(i)) { break; } i++; }
        i++; n++;
        for (;;) { if (i > j) { return n; } if (!cons(i)) { break; } i++; }
        i++;
      }
    }
    function vowelInStem() { for (var i = 0; i <= j; i++) { if (!cons(i)) { return true; } } return false; }
    function doublec(p) { return p >= 1 && b[p] === b[p - 1] && cons(p); }
    function cvc(i) {
      if (i < 2 || !cons(i) || cons(i - 1) || !cons(i - 2)) { return false; }
      var ch = b[i];
      return ch !== 'w' && ch !== 'x' && ch !== 'y';
    }
    function ends(s) {
      var l = s.length, o = k - l + 1;
      if (o < 0) { return false; }
      for (var i = 0; i < l; i++) { if (b[o + i] !== s.charAt(i)) { return false; } }
      j = k - l;
      return true;
    }
    function setto(s) {
      var l = s.length, o = j + 1;
      for (var i = 0; i < l; i++) { b[o + i] = s.charAt(i); }
      k = j + l;
    }
    function r(s) { if (m() > 0) { setto(s); } }
    function step1ab() {
      if (b[k] === 's') {
        if (ends('sses')) { k -= 2; } else if (ends('ies')) { setto('i'); } else if (b[k - 1] !== 's') { k--; }
      }
      if (ends('eed')) { if (m() > 0) { k--; } } else if ((ends('ed') || ends('ing')) && vowelInStem()) {
        k = j;
        if (ends('at')) { setto('ate'); } else if (ends('bl')) { setto('ble'); } else if (ends('iz')) { setto('ize'); } else if (doublec(k)) {
          k--;
          var ch = b[k];
          if (ch === 'l' || ch === 's' || ch === 'z') { k++; }
        } else if (m() === 1 && cvc(k)) { setto('e'); }
      }
    }
    function step1c() { if (ends('y') && vowelInStem()) { b[k] = 'i'; } }
    var STEP2 = {
      a: [['ational', 'ate'], ['tional', 'tion']],
      c: [['enci', 'ence'], ['anci', 'ance']],
      e: [['izer', 'ize']],
      l: [['bli', 'ble'], ['alli', 'al'], ['entli', 'ent'], ['eli', 'e'], ['ousli', 'ous']],
      o: [['ization', 'ize'], ['ation', 'ate'], ['ator', 'ate']],
      s: [['alism', 'al'], ['iveness', 'ive'], ['fulness', 'ful'], ['ousness', 'ous']],
      t: [['aliti', 'al'], ['iviti', 'ive'], ['biliti', 'ble']],
      g: [['logi', 'log']]
    };
    var STEP3 = {
      e: [['icate', 'ic'], ['ative', ''], ['alize', 'al']],
      i: [['iciti', 'ic']],
      l: [['ical', 'ic'], ['ful', '']],
      s: [['ness', '']]
    };
    function table(rules) {
      if (!rules) { return; }
      for (var rule of rules) {
        if (ends(rule[0])) { r(rule[1]); return; }
      }
    }
    function step2() { if (k !== 0) { table(STEP2[b[k - 1]]); } }
    function step3() { table(STEP3[b[k]]); }
    var STEP4 = {
      a: ['al'], c: ['ance', 'ence'], e: ['er'], i: ['ic'], l: ['able', 'ible'],
      n: ['ant', 'ement', 'ment', 'ent'], s: ['ism'], t: ['ate', 'iti'], u: ['ous'], v: ['ive'], z: ['ize']
    };
    function step4() {
      if (k === 0) { return; }
      var c = b[k - 1], hit = false;
      if (c === 'o') {
        hit = (ends('ion') && j >= 0 && (b[j] === 's' || b[j] === 't')) || ends('ou');
      } else {
        var list = STEP4[c] || [];
        for (var i = 0; i < list.length && !hit; i++) { hit = ends(list[i]); }
      }
      if (hit && m() > 1) { k = j; }
    }
    function step5() {
      j = k;
      if (b[k] === 'e') {
        var a = m();
        if (a > 1 || (a === 1 && !cvc(k - 1))) { k--; }
      }
      if (b[k] === 'l' && doublec(k) && m() > 1) { k--; }
    }
    return function stem(word) {
      if (word.length <= 2) { return word; }
      b = word.split('');
      k = b.length - 1;
      j = 0;
      step1ab(); step1c(); step2(); step3(); step4(); step5();
      return b.slice(0, k + 1).join('');
    };
  })();

  // ---------------------------------------------------------------- tokenizer
  var ZERO_WIDTH = /[\u200B-\u200D\uFEFF]/g;
  var WORD = /[\p{L}\p{N}_]+/gu;

  /** Mirrors Tokenizer.trimUnderscores: a loop, not a regular expression, so long runs of '_' stay linear. */
  function trimUnderscores(w) {
    var s = 0;
    var e = w.length;
    while (s < e && w.charAt(s) === '_') { s++; }
    while (e > s && w.charAt(e - 1) === '_') { e--; }
    return w.substring(s, e);
  }

  /** Mirrors Tokenizer.java. Returns {raw, term} pairs so highlighting can use surface forms. */
  function tokenize(text, opts, keepStopWords) {
    var out = [];
    var stop = opts.stopSet;
    function add(w) {
      if (w.length < opts.minWordLength || (!keepStopWords && stop[w])) { return; }
      out.push({ raw: w, term: opts.stemming ? PorterStemmer(w) : w });
    }
    var norm = text.replace(ZERO_WIDTH, '').toLowerCase();
    var m;
    WORD.lastIndex = 0;
    while ((m = WORD.exec(norm)) !== null) {
      var w = trimUnderscores(m[0]);
      if (!w) { continue; }
      add(w);
      if (opts.splitIdentifiers && w.includes('_')) {
        w.split(/_+/).forEach(function (part) { if (part) { add(part); } });
      }
    }
    return out;
  }

  // ------------------------------------------------------------- index loading
  var data = null;
  var loading = null;

  function scriptBase() {
    var s = document.querySelector('script[src*="search/search.js"]');
    return s ? s.getAttribute('src').replace(/search\/search\.js.*$/, '') : '';
  }

  function loadIndex() {
    if (data) { return Promise.resolve(data); }
    if (loading) { return loading; }
    loading = new Promise(function (resolve, reject) {
      if (window.WH_SEARCH_DATA) { resolve(); return; }
      var s = document.createElement('script');
      s.src = scriptBase() + 'search/index-data.js';
      s.onload = function () { resolve(); };
      s.onerror = function () { reject(new Error('Search index could not be loaded')); };
      document.head.appendChild(s);
    }).then(function () {
      data = window.WH_SEARCH_DATA;
      var o = data.options;
      o.stopSet = {};
      o.stopWords.forEach(function (w) { o.stopSet[w] = true; });
      data.keys = Object.keys(data.terms);
      return data;
    });
    return loading;
  }

  // -------------------------------------------------------------- query parser
  function clauseOp(sign, pendingOp) {
    if (sign === '-' || pendingOp === 'NOT') { return 'not'; }
    if (sign === '+' || pendingOp === 'AND') { return 'must'; }
    return 'should';
  }

  /** Splits a query word into its sign (+ or -), text and trailing * (prefix search). */
  function parseWord(word) {
    var sign = '';
    if (word.startsWith('+') || word.startsWith('-')) {
      sign = word.charAt(0);
      word = word.substring(1);
    }
    var prefix = word.length > 1 && word.endsWith('*');
    return { sign: sign, text: prefix ? word.substring(0, word.length - 1) : word, prefix: prefix };
  }

  function phraseClause(op, text, toks) {
    return {
      op: mustIfShould(op),
      terms: toks.map(function (t) { return t.term; }),
      raws: toks.map(function (t) { return t.raw; }),
      phrase: text.replace(ZERO_WIDTH, '').toLowerCase().replace(/\s+/g, ' ').trim(),
      prefix: false
    };
  }

  function wordClauses(op, prefix, toks) {
    return toks.map(function (t, i) {
      return { op: op, terms: [t.term], raws: [t.raw], phrase: null, prefix: prefix && i === toks.length - 1, prefixRaw: t.raw };
    });
  }

  /**
   * Parses the query into clauses: {op: 'should'|'must'|'not', terms: [...], phrase: str|null,
   * raws: [...], prefix: bool}.
   */
  function parse(query, opts) {
    var clauses = [];
    var re = /([+-]?)"([^"]*)"|(\S+)/g;
    var m;
    var pendingOp = null;
    while ((m = re.exec(query)) !== null) {
      var word = m[3];
      if (word === 'AND' || word === 'OR' || word === 'NOT') {
        pendingOp = word;
        if (word === 'AND' && clauses.length) {
          var previous = clauses.at(-1);
          previous.op = mustIfShould(previous.op);
        }
        continue;
      }
      var isPhrase = word === undefined;
      var part = isPhrase ? { sign: m[1], text: m[2], prefix: false } : parseWord(word);
      var op = clauseOp(part.sign, pendingOp);
      pendingOp = null;
      var toks = tokenize(part.text, opts, false);
      if (toks.length && isPhrase) {
        clauses.push(phraseClause(op, part.text, toks));
      } else {
        clauses.push(...wordClauses(op, part.prefix, toks));
      }
    }
    return clauses;
  }
  function mustIfShould(op) { return op === 'should' ? 'must' : op; }

  // ----------------------------------------------------------------- matching
  function postingsFor(term, prefix) {
    var result = {};
    function addList(list) {
      for (var i = 0; i < list.length; i += 2) {
        result[list[i]] = (result[list[i]] || 0) + list[i + 1];
      }
    }
    if (prefix) {
      for (var key of data.keys) {
        if (key.startsWith(term)) { addList(data.terms[key]); }
      }
    } else if (Object.hasOwn(data.terms, term)) {
      addList(data.terms[term]);
    }
    return result;
  }

  /** Returns per-page {score, matched} for one clause (all its terms must occur). */
  function evalClause(c) {
    var acc = null;
    c.terms.forEach(function (t) {
      // A prefix is matched unstemmed: stemming a partial word would distort it.
      var term = c.prefix ? c.prefixRaw : t;
      var p = postingsFor(term, c.prefix);
      if (acc === null) {
        acc = p;
      } else {
        var next = {};
        Object.keys(acc).forEach(function (page) { if (p[page]) { next[page] = acc[page] + p[page]; } });
        acc = next;
      }
    });
    return acc || {};
  }

  function search(query) {
    var opts = data.options;
    var clauses = parse(query, opts);
    var scores = {};
    var matched = {};
    var required = null;
    var excluded = {};
    var positive = clauses.filter(function (c) { return c.op !== 'not'; });
    clauses.forEach(function (c) {
      var hits = evalClause(c);
      if (c.op === 'not') {
        Object.keys(hits).forEach(function (p) { excluded[p] = true; });
        return;
      }
      if (c.op === 'must') {
        var set = {};
        Object.keys(hits).forEach(function (p) { set[p] = true; });
        if (required === null) {
          required = set;
        } else {
          Object.keys(required).forEach(function (p) { if (!set[p]) { delete required[p]; } });
        }
      }
      Object.keys(hits).forEach(function (p) {
        scores[p] = (scores[p] || 0) + hits[p];
        matched[p] = (matched[p] || 0) + 1;
      });
    });
    var pages = Object.keys(scores).filter(function (p) {
      return !excluded[p] && (required === null || required[p]);
    });
    pages.sort(function (a, b) {
      return (matched[b] - matched[a]) || (scores[b] - scores[a]) || (a - b);
    });
    var highlight = [];
    positive.forEach(function (c) { c.raws.forEach(function (r) { highlight.push(r); }); });
    var phrases = positive.filter(function (c) { return c.phrase && c.terms.length > 1; })
      .map(function (c) { return c.phrase; });
    return {
      hits: pages.map(function (p) {
        var row = data.pages[p];
        return { href: row[0], title: row[1], summary: row[2], matched: matched[p], total: positive.length };
      }),
      highlight: highlight,
      phrases: phrases
    };
  }

  /** Over http(s), keep only pages that contain each phrase verbatim. */
  function filterPhrases(result) {
    if (!result.phrases.length || window.location.protocol === 'file:' || !window.fetch) {
      return Promise.resolve(result);
    }
    var base = scriptBase();
    var candidates = result.hits.slice(0, 100);
    return Promise.all(candidates.map(function (hit) {
      return fetch(base + hit.href).then(function (r) { return r.ok ? r.text() : ''; }).then(function (html) {
        var doc = new DOMParser().parseFromString(html, 'text/html');
        var main = doc.getElementById('wh-content') || doc.body;
        var text = (main ? main.textContent : '').replace(ZERO_WIDTH, '').toLowerCase().replace(/\s+/g, ' ');
        return result.phrases.every(function (ph) { return text.includes(ph); }) ? hit : null;
      }).catch(function () { return hit; });
    })).then(function (hits) {
      result.hits = hits.filter(Boolean);
      return result;
    });
  }

  // ---------------------------------------------------------------- rendering
  function render(result, query, list, status) {
    list.textContent = '';
    var n = result.hits.length;
    var count = 'No results';
    if (n > 0) { count = n + (n === 1 ? ' result' : ' results'); }
    status.textContent = count + ' for “' + query + '”.';
    var hl = encodeURIComponent(result.highlight.join(' '));
    var base = scriptBase();
    var lastGroup = -1;
    result.hits.forEach(function (hit) {
      if (hit.total > 1 && hit.matched !== lastGroup) {
        lastGroup = hit.matched;
        var g = document.createElement('li');
        g.className = 'wh-result-group';
        g.setAttribute('aria-hidden', 'true');
        g.textContent = hit.matched === hit.total
          ? 'Results containing all search terms'
          : 'Results containing ' + hit.matched + ' of ' + hit.total + ' search terms';
        list.appendChild(g);
      }
      var li = document.createElement('li');
      var a = document.createElement('a');
      a.href = base + hit.href + (hl ? '?hl=' + hl : '');
      a.textContent = hit.title || hit.href;
      li.appendChild(a);
      if (hit.summary) {
        var p = document.createElement('p');
        p.className = 'wh-result-summary';
        p.textContent = hit.summary;
        li.appendChild(p);
      }
      list.appendChild(li);
    });
  }

  function run(query, list, status) {
    if (!list || !status) { return Promise.resolve(null); }
    status.textContent = 'Searching…';
    return loadIndex().then(function () {
      return filterPhrases(search(query));
    }).then(function (result) {
      render(result, query, list, status);
      return result;
    }).catch(function (e) {
      status.textContent = e.message;
      return null;
    });
  }

  window.DocsSiteSearch = {
    run: run,
    /** Exposed for tests. */
    stem: PorterStemmer,
    tokenize: function (text, opts) {
      var o = opts || { stemming: true, splitIdentifiers: true, minWordLength: 1, stopSet: {} };
      return tokenize(text, o, false).map(function (t) { return t.term; });
    },
    query: function (q) { return loadIndex().then(function () { return search(q); }); }
  };
})();
