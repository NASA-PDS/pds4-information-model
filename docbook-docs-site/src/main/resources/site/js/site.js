/*
 * docbook-docs-site — navigation runtime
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
 * Original implementation (no third-party code). Responsibilities:
 *   - redirect legacy URLs of the previous Data Dictionary site (index.html#page.html) to the page itself
 *   - render the table of contents from window.WH_TOC and sync it with the current page
 *   - expand / collapse (per node, all), keyboard navigation of the tree
 *   - breadcrumb, tabs (Content / Search Results), resizable splitter, print
 *   - modern theme: the side pane becomes a drawer on narrow screens (menu button)
 *   - modern theme: colour-scheme button (System / Light / Dark; see also theme-init.js)
 *   - highlight search terms passed as ?hl=... and wire the search form to DocsSiteSearch
 * Works over http(s) and file://. Storage failures are ignored.
 */
(function () {
  'use strict';

  var STORE_PREFIX = 'wh:';
  var body = document.body;
  var currentPage = body.getAttribute('data-wh-page') || '';

  // ------------------------------------------------------------------ storage
  function store(kind) {
    try {
      var s = window[kind];
      var k = STORE_PREFIX + 'probe';
      s.setItem(k, '1');
      s.removeItem(k);
      return s;
    } catch (e) {
      return null;
    }
  }
  var session = store('sessionStorage');
  var local = store('localStorage');
  function get(s, key) {
    try { return s ? s.getItem(STORE_PREFIX + key) : null; } catch (e) { return null; }
  }
  function set(s, key, value) {
    try { if (s) { s.setItem(STORE_PREFIX + key, value); } } catch (e) { /* ignore */ }
  }

  // ---------------------------------------------------- legacy URL redirection
  // The previous Data Dictionary site used index.html#ch03s10.html (optionally followed by #anchor).
  // Only a plain page name in this folder is accepted: no '/', so the target can never be another
  // site (a protocol-relative '//host/...') or another folder; the resolved URL is checked as well.
  (function legacyRedirect() {
    var m = /^#([A-Za-z0-9][A-Za-z0-9._-]*\.html?)(#[A-Za-z0-9._:-]*)?$/.exec(window.location.hash || '');
    if (!m || m[1].indexOf('..') >= 0) { return; }
    var here = window.location.href.split('#')[0];
    var folder = here.substring(0, here.lastIndexOf('/') + 1);
    var target;
    try { target = new URL(m[1] + (m[2] || ''), here).href; } catch (e) { return; }
    if (target.indexOf(folder) === 0 && target.substring(folder.length).indexOf('/') < 0) {
      window.location.replace(target);
    }
  })();

  // ------------------------------------------------------------------ helpers
  function el(tag, attrs, text) {
    var e = document.createElement(tag);
    if (attrs) {
      Object.keys(attrs).forEach(function (k) { e.setAttribute(k, attrs[k]); });
    }
    if (text !== undefined) { e.textContent = text; }
    return e;
  }
  function pageOf(href) {
    var i = href.indexOf('#');
    return i < 0 ? href : href.substring(0, i);
  }

  // ---------------------------------------------------------------- the TOC
  var tocHost = document.getElementById('wh-toc');
  var treeRoot = null;
  var nodeByPage = {};

  function buildToc() {
    var data = window.WH_TOC;
    if (!tocHost || !data) { return; }
    var noscript = tocHost.querySelector('noscript');
    tocHost.textContent = '';
    if (noscript) { tocHost.appendChild(noscript); }
    treeRoot = el('ul', { role: 'tree', 'aria-label': 'Table of contents' });
    var children = data[2] || [];
    var frag = document.createDocumentFragment();
    for (var i = 0; i < children.length; i++) {
      frag.appendChild(buildNode(children[i], 1));
    }
    treeRoot.appendChild(frag);
    tocHost.appendChild(treeRoot);
    nodeByPage[pageOf(data[0])] = null;
  }

  function buildNode(entry, level) {
    var li = el('li', { role: 'treeitem', 'aria-level': String(level) });
    var row = el('span', { 'class': 'wh-toc-item' });
    var kids = entry[2];
    if (kids && kids.length) {
      li.className = 'wh-has-children';
      li.setAttribute('aria-expanded', 'false');
      var btn = el('button', { type: 'button', 'class': 'wh-toggle', tabindex: '-1', 'aria-label': 'Expand ' + entry[1] });
      row.appendChild(btn);
    } else {
      row.appendChild(el('span', { 'class': 'wh-toggle-spacer' }));
    }
    // Roving tabindex (ARIA tree pattern): the tree is one Tab stop, arrow keys move inside it.
    var a = el('a', { href: entry[0], tabindex: '-1' }, entry[1]);
    row.appendChild(a);
    li.appendChild(row);
    if (kids && kids.length) {
      var ul = el('ul', { role: 'group' });
      for (var i = 0; i < kids.length; i++) {
        ul.appendChild(buildNode(kids[i], level + 1));
      }
      li.appendChild(ul);
    }
    var key = pageOf(entry[0]);
    if (!(key in nodeByPage)) { nodeByPage[key] = li; }
    return li;
  }

  function setOpen(li, open) {
    if (!li || !li.classList.contains('wh-has-children')) { return; }
    li.classList.toggle('wh-open', open);
    li.setAttribute('aria-expanded', open ? 'true' : 'false');
    var btn = li.querySelector(':scope > .wh-toc-item > .wh-toggle');
    if (btn) {
      var label = li.querySelector(':scope > .wh-toc-item > a').textContent;
      btn.setAttribute('aria-label', (open ? 'Collapse ' : 'Expand ') + label);
    }
  }

  function openAncestors(li) {
    for (var p = li && li.parentElement; p && p !== treeRoot; p = p.parentElement) {
      if (p.tagName === 'LI') { setOpen(p, true); }
    }
  }

  function saveOpenState() {
    if (!treeRoot) { return; }
    var open = [];
    var items = treeRoot.querySelectorAll('li.wh-open > .wh-toc-item > a');
    for (var i = 0; i < items.length; i++) { open.push(items[i].getAttribute('href')); }
    set(session, 'toc-open', JSON.stringify(open));
  }

  function restoreOpenState() {
    var raw = get(session, 'toc-open');
    if (!raw) { return; }
    try {
      JSON.parse(raw).forEach(function (href) { setOpen(nodeByPage[pageOf(href)], true); });
    } catch (e) { /* ignore */ }
  }

  function markCurrent() {
    var li = nodeByPage[currentPage];
    if (!li) { return null; }
    var a = li.querySelector(':scope > .wh-toc-item > a');
    a.setAttribute('aria-current', 'page');
    li.setAttribute('aria-selected', 'true');
    openAncestors(li);
    setOpen(li, true);
    return a;
  }

  function scrollIntoSidebar(a) {
    var pane = document.getElementById('wh-sidebar');
    if (!a || !pane) { return; }
    var saved = get(session, 'toc-scroll:' + currentPage);
    if (saved !== null) { pane.scrollTop = parseInt(saved, 10) || 0; }
    var r = a.getBoundingClientRect();
    var pr = pane.getBoundingClientRect();
    if (r.top < pr.top || r.bottom > pr.bottom) {
      pane.scrollTop += r.top - pr.top - pr.height / 3;
    }
  }

  // The one TOC link in the Tab order: the current page, or the entry last moved to.
  var rovingLink = null;

  function setRoving(a) {
    if (rovingLink === a) { return; }
    if (rovingLink) { rovingLink.setAttribute('tabindex', '-1'); }
    rovingLink = a;
    if (a) { a.setAttribute('tabindex', '0'); }
  }

  // After a collapse the roving entry may be hidden; move it to its nearest visible ancestor.
  function ensureRovingVisible() {
    if (!treeRoot || (rovingLink && rovingLink.offsetParent !== null)) { return; }
    for (var p = rovingLink && rovingLink.closest('li'); p && p !== treeRoot; p = p.parentElement) {
      if (p.tagName === 'LI') {
        var link = p.querySelector(':scope > .wh-toc-item > a');
        if (link.offsetParent !== null) { setRoving(link); return; }
      }
    }
    var links = visibleLinks();
    if (links.length) { setRoving(links[0]); }
  }

  function visibleLinks() {
    var all = treeRoot.querySelectorAll('.wh-toc-item > a');
    var out = [];
    for (var i = 0; i < all.length; i++) {
      if (all[i].offsetParent !== null) { out.push(all[i]); }
    }
    return out;
  }

  function wireToc() {
    if (!treeRoot) { return; }
    treeRoot.addEventListener('click', function (ev) {
      var btn = ev.target.closest('.wh-toggle');
      if (btn) {
        var li = btn.closest('li');
        setOpen(li, !li.classList.contains('wh-open'));
        saveOpenState();
        ensureRovingVisible();
      }
    });
    treeRoot.addEventListener('focusin', function (ev) {
      var a = ev.target.closest('.wh-toc-item > a');
      if (a) { setRoving(a); }
    });
    // Keyboard: Up/Down move between visible entries, Right expands, Left collapses/moves to parent.
    treeRoot.addEventListener('keydown', function (ev) {
      var a = ev.target.closest('.wh-toc-item > a');
      if (!a) { return; }
      var li = a.closest('li');
      var links;
      var i;
      switch (ev.key) {
        case 'ArrowDown':
        case 'ArrowUp':
          links = visibleLinks();
          i = links.indexOf(a) + (ev.key === 'ArrowDown' ? 1 : -1);
          if (i >= 0 && i < links.length) { links[i].focus(); }
          ev.preventDefault();
          break;
        case 'ArrowRight':
          if (li.classList.contains('wh-has-children') && !li.classList.contains('wh-open')) {
            setOpen(li, true);
            saveOpenState();
          }
          ev.preventDefault();
          break;
        case 'ArrowLeft':
          if (li.classList.contains('wh-open')) {
            setOpen(li, false);
            saveOpenState();
          } else {
            var parent = li.parentElement.closest('li');
            if (parent) { parent.querySelector(':scope > .wh-toc-item > a').focus(); }
          }
          ev.preventDefault();
          break;
        case 'Home':
          visibleLinks()[0].focus();
          ev.preventDefault();
          break;
        case 'End':
          links = visibleLinks();
          links[links.length - 1].focus();
          ev.preventDefault();
          break;
        default:
          break;
      }
    });
    var pane = document.getElementById('wh-sidebar');
    window.addEventListener('pagehide', function () {
      saveOpenState();
      if (pane) { set(session, 'toc-scroll:' + currentPage, String(pane.scrollTop)); }
    });
    var expandAll = document.getElementById('wh-expand-all');
    var collapseAll = document.getElementById('wh-collapse-all');
    if (expandAll) {
      expandAll.addEventListener('click', function () {
        var items = treeRoot.querySelectorAll('li.wh-has-children');
        for (var i = 0; i < items.length; i++) { setOpen(items[i], true); }
        saveOpenState();
      });
    }
    if (collapseAll) {
      collapseAll.addEventListener('click', function () {
        var items = treeRoot.querySelectorAll('li.wh-has-children');
        for (var i = 0; i < items.length; i++) { setOpen(items[i], false); }
        saveOpenState();
        ensureRovingVisible();
      });
    }
  }

  // --------------------------------------------------------------- breadcrumb
  function buildBreadcrumb() {
    var host = document.getElementById('wh-breadcrumb');
    var opts = window.WH_OPTIONS || {};
    if (!host || opts.breadcrumbs === false || !window.WH_TOC) { return; }
    var li = nodeByPage[currentPage];
    var trail = [];
    for (var p = li; p && p !== treeRoot; p = p.parentElement) {
      if (p.tagName === 'LI') {
        var a = p.querySelector(':scope > .wh-toc-item > a');
        trail.unshift([a.getAttribute('href'), a.textContent]);
      }
    }
    if (!trail.length) { return; }
    var ol = el('ol');
    trail.forEach(function (t, idx) {
      var item = el('li');
      if (idx === trail.length - 1) {
        item.appendChild(el('span', { 'aria-current': 'page' }, t[1]));
      } else {
        item.appendChild(el('a', { href: t[0] }, t[1]));
      }
      ol.appendChild(item);
    });
    host.appendChild(ol);
  }

  // --------------------------------------------------------------------- tabs
  var tabContent = document.getElementById('wh-tab-content');
  var tabSearch = document.getElementById('wh-tab-search');
  var panelToc = document.getElementById('wh-toc-panel');
  var panelSearch = document.getElementById('wh-search-panel');

  function showTab(name) {
    var search = name === 'search' && tabSearch && panelSearch;
    // Like the previous Data Dictionary site, the Search Results tab appears once there is a search.
    if (search) { tabSearch.hidden = false; }
    if (tabContent) { tabContent.setAttribute('aria-selected', search ? 'false' : 'true'); }
    if (tabSearch) { tabSearch.setAttribute('aria-selected', search ? 'true' : 'false'); }
    if (panelToc) { panelToc.hidden = !!search; }
    if (panelSearch) { panelSearch.hidden = !search; }
    set(session, 'tab', search ? 'search' : 'content');
  }

  function wireTabs() {
    if (tabContent) { tabContent.addEventListener('click', function () { showTab('content'); }); }
    if (tabSearch) { tabSearch.addEventListener('click', function () { showTab('search'); }); }
    var tablist = document.getElementById('wh-tabs');
    if (tablist) {
      tablist.addEventListener('keydown', function (ev) {
        if (ev.key === 'ArrowRight' || ev.key === 'ArrowLeft') {
          var toSearch = ev.target === tabContent;
          showTab(toSearch ? 'search' : 'content');
          (toSearch ? tabSearch : tabContent).focus();
          ev.preventDefault();
        }
      });
    }
  }

  // ----------------------------------------------------------------- splitter
  function wireSplitter() {
    var splitter = document.getElementById('wh-splitter');
    var sidebar = document.getElementById('wh-sidebar');
    if (!splitter || !sidebar) { return; }
    var saved = get(local, 'sidebar-width');
    if (saved) { sidebar.style.flexBasis = saved; }
    // aria-valuenow: side-pane width in percent of the window (aria-valuemin/max are in the markup)
    function report() {
      var pct = Math.round(sidebar.getBoundingClientRect().width * 100 / Math.max(1, window.innerWidth));
      splitter.setAttribute('aria-valuenow', String(pct));
    }
    function setWidth(px) {
      var max = window.innerWidth * 0.7;
      var w = Math.max(140, Math.min(max, px));
      sidebar.style.flexBasis = w + 'px';
      set(local, 'sidebar-width', w + 'px');
      report();
    }
    report();
    window.addEventListener('resize', report);
    splitter.addEventListener('pointerdown', function (ev) {
      ev.preventDefault();
      splitter.setPointerCapture(ev.pointerId);
      body.classList.add('wh-resizing');
      var left = sidebar.getBoundingClientRect().left;
      function move(e) { setWidth(e.clientX - left); }
      function up() {
        body.classList.remove('wh-resizing');
        splitter.removeEventListener('pointermove', move);
        splitter.removeEventListener('pointerup', up);
      }
      splitter.addEventListener('pointermove', move);
      splitter.addEventListener('pointerup', up);
    });
    splitter.addEventListener('keydown', function (ev) {
      var w = sidebar.getBoundingClientRect().width;
      if (ev.key === 'ArrowLeft') { setWidth(w - 20); ev.preventDefault(); }
      if (ev.key === 'ArrowRight') { setWidth(w + 20); ev.preventDefault(); }
    });
  }

  // ------------------------------------------------------------------- drawer
  // Modern theme only (#wh-menu exists there). The menu button is shown by CSS on narrow screens;
  // while it is visible the side pane is an off-canvas drawer, so the breakpoint lives in CSS only.
  var drawer = { open: function () {} };

  function wireDrawer() {
    var menu = document.getElementById('wh-menu');
    var sidebar = document.getElementById('wh-sidebar');
    var layout = document.getElementById('wh-layout');
    if (!menu || !sidebar || !layout) { return; }
    function isDrawer() { return window.getComputedStyle(menu).display !== 'none'; }
    function isOpen() { return body.classList.contains('wh-drawer-open'); }
    function setOpen(open, moveFocus) {
      body.classList.toggle('wh-drawer-open', open);
      menu.setAttribute('aria-expanded', open ? 'true' : 'false');
      menu.setAttribute('aria-label', open ? 'Hide table of contents' : 'Show table of contents');
      if (!moveFocus) { return; }
      if (open) {
        var current = sidebar.querySelector('#wh-toc a[aria-current=page]');
        var target = current || sidebar.querySelector('[role=tab][aria-selected=true]');
        if (target) { target.focus({ preventScroll: true }); }
        scrollIntoSidebar(current);
      } else {
        menu.focus();
      }
    }
    menu.addEventListener('click', function () { setOpen(!isOpen(), true); });
    document.addEventListener('keydown', function (ev) {
      if (ev.key === 'Escape' && isOpen()) {
        setOpen(false, true);
        ev.preventDefault();
      }
    });
    // A click on the dimmed page beside the drawer closes it.
    layout.addEventListener('click', function (ev) {
      if (isOpen() && !sidebar.contains(ev.target)) { setOpen(false, false); }
    });
    // Leaving the narrow layout (rotation, resizing) drops the drawer state.
    window.addEventListener('resize', function () {
      if (isOpen() && !isDrawer()) { setOpen(false, false); }
    });
    drawer.open = function () {
      if (isDrawer() && !isOpen()) { setOpen(true, false); }
    };
  }

  // ------------------------------------------------------------ colour scheme
  // Modern theme only (#wh-color-scheme exists there). Cycles System -> Light -> Dark. The choice
  // is <html data-wh-color-scheme> (absent = System) and is remembered in localStorage;
  // theme-init.js applies it on the next page before the first paint.
  var SCHEMES = ['system', 'light', 'dark'];
  var SCHEME_NAMES = { system: 'System', light: 'Light', dark: 'Dark' };

  function currentScheme() {
    var v = document.documentElement.getAttribute('data-wh-color-scheme');
    return v === 'light' || v === 'dark' ? v : 'system';
  }

  function applyScheme(scheme) {
    var root = document.documentElement;
    if (scheme === 'light' || scheme === 'dark') {
      root.setAttribute('data-wh-color-scheme', scheme);
    } else {
      root.removeAttribute('data-wh-color-scheme');
    }
    var btn = document.getElementById('wh-color-scheme');
    if (btn) {
      var text = 'Colour scheme: ' + SCHEME_NAMES[currentScheme()];
      btn.setAttribute('aria-label', text);
      btn.title = text;
    }
  }

  function wireColorScheme() {
    var btn = document.getElementById('wh-color-scheme');
    if (!btn) { return; }
    applyScheme(currentScheme());
    btn.addEventListener('click', function () {
      var next = SCHEMES[(SCHEMES.indexOf(currentScheme()) + 1) % SCHEMES.length];
      applyScheme(next);
      if (next === 'system') {
        try { if (local) { local.removeItem(STORE_PREFIX + 'color-scheme'); } } catch (e) { /* ignore */ }
      } else {
        set(local, 'color-scheme', next);
      }
    });
    // Another tab changed the choice.
    window.addEventListener('storage', function (ev) {
      if (ev.key === STORE_PREFIX + 'color-scheme') { applyScheme(ev.newValue || 'system'); }
    });
  }

  // ---------------------------------------------------------- highlighting
  function highlightTerms(words) {
    var main = document.getElementById('wh-content');
    if (!main || !words.length) { return; }
    var escaped = words
      .filter(function (w) { return w.length > 1; })
      .map(function (w) { return w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'); });
    if (!escaped.length) { return; }
    var re = new RegExp('(' + escaped.join('|') + ')', 'gi');
    var skip = { SCRIPT: 1, STYLE: 1, MARK: 1, INPUT: 1, TEXTAREA: 1, BUTTON: 1 };
    var walker = document.createTreeWalker(main, NodeFilter.SHOW_TEXT, {
      acceptNode: function (n) {
        if (!n.nodeValue.trim()) { return NodeFilter.FILTER_REJECT; }
        for (var p = n.parentNode; p && p !== main; p = p.parentNode) {
          if (skip[p.nodeName] || (p.classList && (p.classList.contains('navheader') || p.classList.contains('navfooter')))) {
            return NodeFilter.FILTER_REJECT;
          }
        }
        return NodeFilter.FILTER_ACCEPT;
      }
    });
    var nodes = [];
    while (walker.nextNode()) { nodes.push(walker.currentNode); }
    var first = null;
    nodes.forEach(function (n) {
      // Compare ignoring zero-width spaces, which DocBook source uses as break hints.
      var text = n.nodeValue;
      re.lastIndex = 0;
      if (!re.test(text.replace(/[​-‍﻿]/g, ''))) { return; }
      re.lastIndex = 0;
      var parts = text.split(re);
      if (parts.length < 2) { return; }
      var frag = document.createDocumentFragment();
      parts.forEach(function (part, i) {
        if (i % 2 === 1) {
          var m = el('mark', { 'class': 'wh-highlight' }, part);
          if (!first) { first = m; }
          frag.appendChild(m);
        } else if (part) {
          frag.appendChild(document.createTextNode(part));
        }
      });
      n.parentNode.replaceChild(frag, n);
    });
    if (first && !window.location.hash) { first.scrollIntoView({ block: 'center' }); }
  }

  function highlightFromUrl() {
    var m = /[?&]hl=([^&#]*)/.exec(window.location.search);
    if (!m) { return; }
    var words = decodeURIComponent(m[1].replace(/\+/g, ' ')).split(/\s+/).filter(Boolean);
    highlightTerms(words.slice(0, 20));
  }

  // ------------------------------------------------------------------- search
  function wireSearch() {
    var form = document.getElementById('searchForm');
    var input = document.getElementById('textToSearch');
    if (!form || !input || !window.DocsSiteSearch) { return; }
    var last = get(session, 'search-query');
    if (last) {
      input.value = last;
      if (tabSearch) { tabSearch.hidden = false; }
    }
    form.addEventListener('submit', function (ev) {
      ev.preventDefault();
      var q = input.value.trim();
      if (!q) { return; }
      set(session, 'search-query', q);
      showTab('search');
      drawer.open(); // narrow screens: the results are in the drawer
      window.DocsSiteSearch.run(q, document.getElementById('wh-search-results'),
        document.getElementById('wh-search-status'));
    });
    if (last && get(session, 'tab') === 'search') {
      window.DocsSiteSearch.run(last, document.getElementById('wh-search-results'),
        document.getElementById('wh-search-status'));
    }
  }

  // -------------------------------------------------------------------- misc
  function wirePrint() {
    var p = document.getElementById('wh-print');
    if (p) { p.addEventListener('click', function () { window.print(); }); }
  }

  // --------------------------------------------------------------------- init
  function init() {
    buildToc();
    restoreOpenState();
    var currentLink = markCurrent();
    if (treeRoot) { setRoving(currentLink || treeRoot.querySelector('.wh-toc-item > a')); }
    wireToc();
    buildBreadcrumb();
    wireTabs();
    wireSplitter();
    wireDrawer();
    wireColorScheme();
    wirePrint();
    wireSearch();
    showTab(get(session, 'tab') === 'search' && get(session, 'search-query') ? 'search' : 'content');
    scrollIntoSidebar(currentLink);
    highlightFromUrl();
  }

  window.DocsSite = { highlightTerms: highlightTerms, showTab: showTab };

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
