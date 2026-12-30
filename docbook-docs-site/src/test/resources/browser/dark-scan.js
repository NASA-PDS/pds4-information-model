() => {
  // Dark-mode audit: returns a list of problems (empty = every visible element is themed).
  const parse = (c) => {
    const m = /rgba?\(([^)]+)\)/.exec(c || '');
    if (!m) { return null; }
    const p = m[1].split(/[ ,/]+/).filter(Boolean).map(parseFloat);
    return { r: p[0], g: p[1], b: p[2], a: p.length > 3 ? p[3] : 1 };
  };
  const lin = (v) => { v /= 255; return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); };
  const lum = (c) => 0.2126 * lin(c.r) + 0.7152 * lin(c.g) + 0.0722 * lin(c.b);
  const over = (top, under) => ({
    r: top.r * top.a + under.r * (1 - top.a), g: top.g * top.a + under.g * (1 - top.a),
    b: top.b * top.a + under.b * (1 - top.a), a: 1 });
  const effectiveBg = (el) => {
    const stack = [];
    for (let e = el; e; e = e.parentElement) {
      const c = parse(getComputedStyle(e).backgroundColor);
      if (c && c.a > 0) { stack.push(c); if (c.a >= 1) { break; } }
    }
    let bg = { r: 255, g: 255, b: 255, a: 1 }; // canvas default if nothing is painted
    for (let i = stack.length - 1; i >= 0; i--) { bg = over(stack[i], bg); }
    return bg;
  };
  const LIGHT_ICON = /%23(ffffff|fff['")]|336699|778['"]|5b7fb3|667['"]|818b98|0b5cad|59636e|eff2f5)/i;
  const visible = (el) => {
    const cs = getComputedStyle(el);
    if (cs.visibility !== 'visible' || cs.display === 'none') { return false; }
    const r = el.getBoundingClientRect();
    return r.width > 0 && r.height > 0;
  };
  const name = (el) => el.tagName.toLowerCase() + (el.id ? '#' + el.id : '') +
    (typeof el.className === 'string' && el.className.trim() ? '.' + el.className.trim().split(/\s+/).join('.') : '');
  const problems = [];
  const canvas = parse(getComputedStyle(document.documentElement).backgroundColor) ||
    parse(getComputedStyle(document.body).backgroundColor);
  if (!canvas || lum(canvas) > 0.2) { problems.push('page background is light'); }
  for (const el of document.querySelectorAll('body *')) {
    if (!visible(el) || el.closest('svg') || el.tagName === 'IMG') { continue; }
    const cs = getComputedStyle(el);
    const bg = parse(cs.backgroundColor);
    if (bg && bg.a > 0.5 && lum(bg) > 0.2) { problems.push('light background: ' + name(el) + ' ' + cs.backgroundColor); }
    for (const side of ['Top', 'Right', 'Bottom', 'Left']) {
      const w = parseFloat(cs['border' + side + 'Width']);
      const st = cs['border' + side + 'Style'];
      const c = parse(cs['border' + side + 'Color']);
      const grey = c && Math.max(c.r, c.g, c.b) - Math.min(c.r, c.g, c.b) < 40; // accent rules are saturated by design
      if (w > 0 && st !== 'none' && st !== 'hidden' && c && c.a > 0.5 && grey && lum(c) > 0.3) {
        problems.push('light border-' + side.toLowerCase() + ': ' + name(el) + ' ' + cs['border' + side + 'Color']);
      }
    }
    for (const pseudo of [null, '::before', '::after']) {
      const img = getComputedStyle(el, pseudo).backgroundImage;
      if (img && img !== 'none' && LIGHT_ICON.test(img)) { problems.push('light-scheme icon: ' + name(el) + (pseudo || '')); }
    }
    // Browser-default link colours (light and dark UA styles) mean a link the theme does not style.
    if (el.tagName === 'A' && /^rgb\((0, 0, 238|85, 26, 139|158, 158, 255|208, 173, 240|255, 0, 0)\)$/.test(cs.color)) {
      problems.push('browser-default link colour: ' + name(el) + ' ' + cs.color);
    }
    if (el.tagName === 'HR' && parse(cs.borderTopColor) && lum(parse(cs.borderTopColor)) > 0.3) {
      problems.push('light rule: ' + name(el) + ' ' + cs.borderTopColor);
    }
    const hasText = [...el.childNodes].some((n) => n.nodeType === 3 && n.nodeValue.replace(/[​-‍﻿]/g, '').trim());
    if (hasText) {
      const fg = parse(cs.color);
      const back = effectiveBg(el);
      const fgc = fg.a < 1 ? over(fg, back) : fg;
      const l1 = lum(fgc); const l2 = lum(back);
      const ratio = (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
      const size = parseFloat(cs.fontSize);
      const large = size >= 24 || (size >= 18.66 && parseInt(cs.fontWeight, 10) >= 600);
      if (ratio < (large ? 3 : 4.5)) { problems.push('low contrast ' + ratio.toFixed(2) + ': ' + name(el) + ' ' + cs.color + ' on ' + JSON.stringify(back)); }
    }
  }
  return [...new Set(problems)];
}
