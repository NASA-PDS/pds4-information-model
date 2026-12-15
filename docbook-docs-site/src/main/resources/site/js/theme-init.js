/*
 * docbook-webhelp-modern — colour-scheme start-up (modern theme)
 * Copyright 2026 The docbook-webhelp-classic contributors. Apache License 2.0.
 *
 * Loaded without defer from <head>, before the stylesheets, so the reader's stored choice
 * (Light or Dark, set with the header button in webhelp.js) applies before the first paint.
 * No stored choice, or no storage (private mode, file:// restrictions): follow the system.
 */
(function () {
  'use strict';
  try {
    var choice = window.localStorage.getItem('wh:color-scheme');
    if (choice === 'light' || choice === 'dark') {
      document.documentElement.setAttribute('data-wh-color-scheme', choice);
    }
  } catch (e) {
    /* storage unavailable: the system preference applies */
  }
})();
