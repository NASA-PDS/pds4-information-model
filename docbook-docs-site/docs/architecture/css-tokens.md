# Site CSS: inventory and design tokens

**Status:** phases 1 (tokens), 2 (modern typography, colour and tables), 3 (modern page frame
and narrow-screen drawer), 4 (dark mode and colour-scheme button), 5 (print and
accessibility) and 6 (tests and docs) of [modern-ui-plan.md](modern-ui-plan.md), 2026-11-30.

The site stylesheet `src/main/resources/site/css/webhelp.css` is driven by **design tokens**:
CSS custom properties named `--wh-*`, declared once in the `:root` block at the top of the file.
The values there are the **`classic`** theme, which reproduces the WebHelp Classic reference. Every
rule below that block takes its colours, fonts, type sizes and frame metrics from a token, so
a theme or a site's `customCss` can change the look by overriding tokens, without touching
selectors.

`presentation.theme: modern` links `css/theme-modern.css` after `webhelp.css`. Its `:root` block
overrides classic tokens and declares a few modern-only ones; its rules add what the classic look
does not have (see [Modern theme](#modern-theme)). The default, `classic`, links nothing extra, so
classic output is unchanged.

`CssTokensTest` enforces this:

- outside `:root`, `webhelp.css`, `print.css` and `theme-modern.css` contain no literal colours
  and no `px`/`pt` font sizes or line heights;
- every `var(--wh-*)` used is declared, so a typo cannot silently drop a declaration;
- every declared token is listed in this document;
- the modern theme's text colours reach WCAG AA contrast (4.5:1) on their backgrounds, and focus
  rings and control borders reach 3:1, in both the light and the dark scheme (see
  [Contrast](#contrast));
- the two dark blocks (reader's choice, system preference) are identical, and the dark scheme
  gives every colour and icon token a dark value, so no light colour can leak through.

## How phase 1 was verified

The exit criterion is that the old look is reproduced through tokens alone. It was checked
directly rather than through `VisualRegressionIT`, which skips itself when the reference output
`sources/webhelp/` is not present:

1. Generated the PDS4 1Q00 core site and the synthetic fixture site with the old CSS.
2. Recorded, in Chromium, every computed style property of every element and `::before` /
   `::after` pseudo-element, plus element boxes and a full-page screenshot. This covered 6 PDS4
   pages (the `VisualRegressionIT` set), all 9 synthetic pages and a search-results state, at
   1280 px and 600 px (narrow layout) on screen, and at 1280 px in print media: 51 page states in all.
3. Swapped in the tokenised CSS and recorded again.
4. Result: all 51 style dumps and all 51 screenshots are **byte-identical**. As a control, changing
   one token by one hex digit made both the dump and the screenshot differ.

## Token reference

### Typography

| Token | Classic value | Used by |
|---|---|---|
| `--wh-font` | Arial, Helvetica, "Lucida Grande", Verdana, sans-serif | page |
| `--wh-font-size` | 10pt | page, side pane, print body |
| `--wh-font-size-block` | 10pt | topic `div` blocks |
| `--wh-font-size-cell` | 10pt | topic table cells (`td`, `th`) |
| `--wh-font-size-small` | 9pt | breadcrumb, search summaries and group headings, code blocks |
| `--wh-font-size-content` | 12px | topic pane base |
| `--wh-line-height-content` | 18px | topic pane |
| `--wh-font-size-product` | 24px | product title |
| `--wh-line-height-product` | 26px | product title |
| `--wh-font-size-product-narrow` | 1.3em | product title, narrow screens |
| `--wh-line-height-toc` | 14px | TOC links |
| `--wh-line-height-code` | 1.35 | code blocks, search summaries |
| `--wh-line-height-footer` | 24px | footer |
| `--wh-line-height-input` | 16px | search field |
| `--wh-font-size-footer` | 0.9em | footer, footnotes |

Heading sizes and margins (`h1`–`h5`) are browser defaults in the classic look. The modern
theme's heading scale has its own tokens (`--wh-h1-size` and so on, below).

### Colour: surfaces and text

| Token | Classic | Used by |
|---|---|---|
| `--wh-bg` | #fff | page, side pane, skip link, hovered icon button |
| `--wh-text` | #000 | page text, product title |
| `--wh-muted` | #444 | breadcrumb, search status and summaries, footer, no-script note |
| `--wh-header-bg` | #eee | header, tabs, splitter |
| `--wh-accent` | #d3e1f1 | selected tab |
| `--wh-header-rule-color` | `var(--wh-accent)` | header rule, narrow-screen pane rule |
| `--wh-border` | #ccc | tabs, icon-button hover, splitter right edge |
| `--wh-separator` | #888 | breadcrumb `›` |
| `--wh-rule` | #aaa | DocBook navigation-bar rules (no-CSS fallback bars) |
| `--wh-focus` | #1a5fb4 | `:focus-visible` outline |
| `--wh-highlight` | #ffef7a | `mark.wh-highlight` search terms |

### Colour: navigation

| Token | Classic | Used by |
|---|---|---|
| `--wh-tab-text` | #336699 | tabs, breadcrumb links, Prev/Up/Next |
| `--wh-tab-selected-text` | #333 | selected tab |
| `--wh-toc-text` | navy | TOC |
| `--wh-selected-bg` | #e8eef7 | current page in the TOC |
| `--wh-splitter-edge` | #eee | splitter left edge |
| `--wh-splitter-grip` | #999 | splitter grip dots |
| `--wh-input-border` | #999 | search field |
| `--wh-result-group-text` | #666 | search result group heading |
| `--wh-result-group-rule` | #ddd | search result group rule |

### Colour: topic content

| Token | Classic | Used by |
|---|---|---|
| `--wh-link` / `--wh-link-visited` / `--wh-link-hover` | #0000ee / #660066 / #cc0000 | topic links (hover also tabs, TOC, Prev/Up/Next) |
| `--wh-title-bg` | #ececec | `h1.title`, `h2.title` bar |
| `--wh-title-text` | #333 | `h1`–`h5.title` |
| `--wh-title-emboss` | #fff | title text shadow |
| `--wh-title-shadow` | #999 | title bar box shadow |
| `--wh-table-border` | #000 | `table[border="1"]` cells (every PDS4 data-dictionary table) |
| `--wh-code-bg` / `--wh-code-border` | #f7f7f7 / #ddd | `pre.programlisting`, `pre.screen` |
| `--wh-note-rule` / `--wh-note-bg` | #7a9cc6 / #f4f7fb | note (default for all admonitions) |
| `--wh-tip-rule` / `--wh-tip-bg` | #2e8b57 / #f2faf5 | tip |
| `--wh-important-rule` / `--wh-important-bg` | #d68910 / #fef9f0 | important |
| `--wh-warning-rule` / `--wh-warning-bg` | #c0392b / #fdf3f2 | warning, caution |

### Frame metrics

| Token | Classic | Used by |
|---|---|---|
| `--wh-sidebar-width` | 25% | side pane initial width (the splitter overrides it inline and remembers it) |
| `--wh-sidebar-min-width` / `--wh-sidebar-max-width` | 140px / 70% | side pane limits |
| `--wh-splitter` | 7px | splitter width |
| `--wh-header-rule` | 2px | header bottom rule, narrow-screen pane rule |
| `--wh-toolbar-height` | 22px | toolbar row (part of the 74 px header) |
| `--wh-content-padding` | 0 12px 0 8px | topic pane |
| `--wh-icon-button-size` / `--wh-icon-size` | 18px / 16px | print, expand/collapse buttons |
| `--wh-nav-icon-size` | 14px | Prev/Up/Next and TOC icons |
| `--wh-toc-indent` | 10px | TOC nesting |
| `--wh-toc-icon-position` | 2px 3px | page/book icon inside a TOC row |
| `--wh-toc-toggle-height` | 18px | expand/collapse arrow box (TOC line height + 4 px) |
| `--wh-cell-padding` | 1px | topic table cells |
| `--wh-title-padding` | 0.4em | `h1.title`, `h2.title` |
| `--wh-radius-small` / `--wh-radius` / `--wh-radius-large` | 2px / 3px / 4px | TOC row / icon buttons / tabs and search field |
| `--wh-admonition-rule` | 4px | admonition left rule |
| `--wh-search-width` | 160px | search field |
| `--wh-narrow-pane-height` | 40vh | side pane height on narrow screens |

### Icons

`--wh-icon-toggle-closed`, `--wh-icon-toggle-open`, `--wh-icon-page`, `--wh-icon-book-closed`,
`--wh-icon-book-open`, `--wh-icon-prev`, `--wh-icon-next`, `--wh-icon-up`,
`--wh-icon-expand-all`, `--wh-icon-collapse-all`, `--wh-icon-print`: original inline SVG data
URIs. Their colours (#336699, #778, #5b7fb3, #667, #ddd, #fff) are fixed inside the URIs, because
custom properties cannot reach into a `url()`. Phase 4 (dark mode) needs either per-theme icon
tokens or `mask-image` with `background-color: currentColor`.

## What tokens cannot reach

Recorded here so later phases plan for them:

| Item | Where | Note |
|---|---|---|
| Breakpoints | `@media` in `webhelp.css` (classic: 700px) and `theme-modern.css` (modern: 900px, 600px) | Custom properties do not work in media queries; see [Breakpoints](#breakpoints). |
| Spacing literals (paddings, margins, gaps in px/em) | frame and TOC rules | Left as literals: they are whole-pixel metrics tied to the 74 px classic header and the visual tests. The modern frame tokenises the heights it depends on (`--wh-header-height`, `--wh-bar-height`). |
| `<col width="N">` and `align="left"` | DocBook output: about 5,600 `col` and 36,000 `td` elements in PDS4 | Fixed column widths from `adjustColumnWidths`. Phase 2 table work must override them in CSS (`table-layout`, `width`) rather than in markup. |
| `table border="1"` | DocBook output: every PDS4 `informaltable` | Styled through `--wh-table-border`. |
| `style="clear: both"`, `list-style-type: disc`, `margin-left: …in` | DocBook output | Layout only; no colour. |
| Footnote `<hr style="width:…; text-align:left; margin-left:…">` | DocBook output | Inherits `currentColor`; phase 4 checks it in dark mode. |
| Heading sizes `h1`–`h5` | browser defaults | Phase 2 adds heading-scale tokens. |

## Selector inventory

`webhelp.css` by section, with the tokens each section uses.

| Section | Selectors | Tokens |
|---|---|---|
| Page frame | `html, body`, `body.wh-page`, `.wh-visually-hidden`, `.wh-skip`, `:focus-visible` | font, font-size, text, bg, focus |
| Header | `#wh-header`, `#wh-title-bar`, `#wh-logo`, `#wh-product-title` (+ `a`), `#wh-tools`, `.wh-icon-button`, `#wh-print`, `#wh-expand-all`, `#wh-collapse-all`, `.wh-nav-prev/-next/-up` | header-bg, accent, header-rule, font-size-product, line-height-product, icon-button-size, icon-size, radius, border, bg, icons |
| Toolbar and tabs | `#wh-toolbar`, `#wh-tabs [role="tab"]` (hover, selected), `#wh-product-toolbar` | toolbar-height, tab-text, tab-selected-text, header-bg, accent, border, radius-large, link-hover |
| Breadcrumb and Prev/Up/Next | `#wh-breadcrumb` (+ `ol`, `li`, `li + li::before`, `a`), `#wh-navigation-links a.wh-nav*` | muted, font-size-small, separator, tab-text, link-hover, nav-icon-size, icons |
| Layout | `#wh-layout`, `#wh-sidebar`, `#wh-splitter` (+ `::after`), `body.wh-resizing`, `#wh-content` | sidebar-width/min/max, splitter, splitter-edge, splitter-grip, border, bg, content-padding, font-size-content, line-height-content |
| TOC | `#wh-toc-panel`, `#wh-toc-tools`, `#wh-toc` (+ `ul`, `li`), `.wh-toc-item` (+ `a`, `[aria-current]`), `li.wh-has-children`, `.wh-toggle`, `.wh-toggle-spacer`, `.wh-noscript` | toc-text, toc-indent, radius-small, line-height-toc, nav-icon-size, selected-bg, link-hover, muted, icons |
| Search | `#wh-search-panel`, `#wh-search-status`, `#wh-search-results` (+ `li`, `a`, `.wh-result-summary`, `.wh-result-group`), `.wh-search-form`, `.textToSearch` | muted, font-size-small, line-height-code, result-group-text, result-group-rule, input-border, radius-large, line-height-input, search-width |
| DocBook nav bars | `.navheader`, `.navfooter`, `.wh-navbar` (+ children), `.navprev/.navnext/.navup a` | rule, nav-icon-size, icons |
| Topic content | `.wh-footer`, `#wh-content a` (+ states), `#wh-content div/td/th`, `h1–h5.title`, `#wh-content table`, `div.informaltable`, `div.table` | link, link-visited, link-hover, font-size, title-*, table-border, line-height-footer, font-size-footer |
| Admonitions | `div.note/.tip/.important/.caution/.warning` (+ `> .title`) | admonition-rule, note-*, tip-*, important-*, warning-* |
| Lists, code, media | `div.toc ul.toc`, `ul.wh-dl`, `pre.programlisting`, `pre.screen`, `div.figure`, `div.mediaobject`, `div.footnotes`, `mark.wh-highlight` | code-bg, code-border, font-size-small, line-height-code, font-size-footer, highlight |
| Narrow screens | `@media (max-width: 700px)`: body, layout, sidebar, splitter, content, tabs, product title | narrow-pane-height, header-rule, accent, font-size-product-narrow |

`print.css` hides the frame, unclips the content pane and uses `--wh-font-size` for print text.

## Modern theme

`src/main/resources/site/css/theme-modern.css`, linked only when `presentation.theme: modern`.
The plan's §5(a) applies: `classic` stays the default and the `VisualRegressionIT` target, which
skips itself under `-Dbrowser.theme=modern`.

### Overridden tokens

| Group | Modern values |
|---|---|
| Fonts | `--wh-font`: system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif |
| Sizes | UI 14px, topic text 16px / 24px, table cells 14px, small 13px, product title 18px, TOC lines 20px, code lines 20px, search-field lines 20px, footer 14px |
| Surfaces and text | bg #ffffff, text #1f2328, muted #59636e, header #f6f8fa, borders and rules #d1d9e0, selected tab and current TOC page #ddf4ff, focus #0969da, highlight #fff1a8 |
| Navigation | tabs and breadcrumb links #0b5cad, selected tab text #0a3069, TOC text #1f2328, splitter grip and search-field border #818b98 |
| Content | links #0969da / visited #8250df / hover #0550ae; titles #1f2328 with no shaded bar; table borders #d1d9e0; code #f6f8fa; note #0969da on #ddf4ff, tip #1a7f37 on #dafbe1, important #9a6700 on #fff8c5, warning and caution #d1242f on #ffebe9 |
| Metrics | header rule 1px, content padding 0 32px 0 24px, cell padding 6px 10px, large radius 6px, search field 200px, TOC icon at 2px 5px and toggle box 24px (for the 20px TOC lines) |

### Modern-only tokens

| Token | Value | Used by |
|---|---|---|
| `--wh-font-mono` | ui-monospace, "Cascadia Mono", "SF Mono", Menlo, Consolas, "Liberation Mono", monospace | `code`, `pre`, `kbd`, `samp`, `tt` |
| `--wh-font-size-code-inline` | 14px | inline code |
| `--wh-line-height-cell` | 20px | table cells |
| `--wh-measure` | 75ch | maximum width of paragraphs, list items and admonitions (not inside tables) |
| `--wh-h1-size` / `--wh-h1-line` | 28px / 36px | `h1.title` (chapters) |
| `--wh-h2-size` / `--wh-h2-line` | 22px / 30px | `h2.title` (sections, PDS4 entries) |
| `--wh-h3-size` / `--wh-h3-line` | 18px / 26px | `h3.title`, `h2.subtitle` |
| `--wh-h4-size` / `--wh-h4-line` | 16px / 24px | `h4.title`, `h5.title`, admonition titles |
| `--wh-heading-weight` | 600 | titles, table header cells, admonition titles |
| `--wh-heading-rule` | #d1d9e0 | hairline under `h1.title` and `h2.title` |
| `--wh-table-head-bg` | #f6f8fa | table header cells |
| `--wh-table-stripe` | #f6f8fa | even body rows |
| `--wh-table-label` | #59636e | data-dictionary cell labels ("Name: ", "Type: ") |
| `--wh-code-padding` | 12px 16px | code blocks |
| `--wh-code-inline-padding` | 1px 4px | inline code in text, lists and cells |
| `--wh-header-height` | 48px | the single header row |
| `--wh-bar-height` | 40px | tabs row atop the side pane; breadcrumb and Prev/Up/Next row atop the content |
| `--wh-drawer-width` | 320px (at most 85vw) | side pane as a drawer, below 900px |
| `--wh-motion` | 200ms (0s with `prefers-reduced-motion: reduce`) | drawer slide and page dimming |
| `--wh-hover-bg` | #eff2f5 | hovered TOC rows, icon buttons and splitter |
| `--wh-tab-indicator` | #0969da | underline of the selected tab |
| `--wh-scrim` | rgba(31, 35, 40, 0.4) | page dimmed behind the open drawer |
| `--wh-shadow` | rgba(31, 35, 40, 0.15) | drawer shadow |
| `--wh-icon-menu` | inline SVG (three lines) | `#wh-menu` |
| `--wh-icon-scheme-system` / `--wh-icon-scheme-light` / `--wh-icon-scheme-dark` | inline SVG (half disc, sun, moon) | `#wh-color-scheme`, showing the current choice |

The modern theme also replaces every classic icon (`--wh-icon-toggle-*`, `-page`, `-book-*`,
`-prev`/`-next`/`-up`, `-expand-all`, `-collapse-all`, `-print`) with the same shapes in its own
colours: arrows and outlines #59636e / #818b98, Prev/Up/Next #0b5cad. The dark scheme has a third
set (#9198a1 / #656c76, Prev/Up/Next #4493f8, fills #0d1117).

Frame values the modern theme also overrides: product title 18px / 24px (16px on narrow
screens), icon buttons 32px with 18px icons, splitter 6px with no visible grip, and
`--wh-narrow-pane-height: none` (classic's stacked narrow layout is not used). Below 600px,
`--wh-content-padding` becomes `0 16px`, `--wh-search-width` 128px and `--wh-cell-padding`
6px 8px.

### Modern page frame

With `presentation.theme: modern` the XSL emits a different frame around the same `main#wh-content`.
Classic output is byte-identical to before; every ID the JS and the browser tests use is kept.

| Part | Classic | Modern |
|---|---|---|
| Header | title bar (logo, title, search, print) + toolbar row (tabs, breadcrumb, Prev/Up/Next) | one 48px row: `#wh-menu`, logo, title (ellipsis when long), search, print |
| Content / Search tabs (`#wh-tabs`) | header toolbar, left | top of `#wh-sidebar`, sticky while the TOC scrolls |
| Breadcrumb and Prev/Up/Next (`#wh-product-toolbar`) | header toolbar, right | top of the new `#wh-main-column`, above `main#wh-content` |
| Splitter | 7px grey bar with grip | 6px hairline, tinted on hover and focus |

### Breakpoints

| Width | Classic | Modern |
|---|---|---|
| 900px and up | two panes | two panes with the splitter |
| 700–899px | two panes | side pane becomes a **drawer**: `#wh-menu` shown, splitter hidden |
| 600–699px | panes stacked (TOC above content, at most 40vh) | drawer |
| below 600px | panes stacked | drawer; tighter header, toolbar and content padding; table cells put each label on its own line and wrap at word boundaries, and a table that still does not fit scrolls sideways in its wrapper |

The drawer (`webhelp.js`, `wireDrawer`) knows it is in drawer mode when `#wh-menu` is displayed, so
the breakpoint is defined in CSS only. The menu button carries `aria-controls="wh-sidebar"` and
`aria-expanded`; opening it moves focus to the current topic in the TOC; Escape closes it and
returns focus to the button; a click on the dimmed page closes it; a search opens it on the
results; growing past 900px drops the drawer state. While closed the drawer is
`visibility: hidden`, so its links are out of the tab order.

### What the modern rules add

- **Data tables** (`table[border="1"]`, every PDS4 entry): full width, a rounded 1 px outer
  border and hairline cell rules (separate borders, so the header row keeps its rule while it
  sticks), padded cells, top-aligned text, a **sticky header row** (`thead th`, the PDS4 "Name"
  row) that stays visible while a long permissible-values list scrolls, **striped** even rows,
  and long values (patterns, URIs, identifiers) **wrapped** in their cell
  (`overflow-wrap: anywhere`). The italic label at the start of a cell ("Name: ", "Type: ")
  becomes an upright, muted label so the value stands out. This targets
  `td > span.emphasis:first-child > em`, so in other DocBook tables a cell that starts with
  emphasis gets the same label look.
- **Table wrapper:** above 700 px, `div.informaltable` and `div.table` are not scroll containers
  (`overflow-x: visible`); otherwise the sticky header would stick to the wrapper rather than the
  page. At 700 px and below they keep classic's `overflow-x: auto`, so a table that still does
  not fit scrolls sideways inside its wrapper instead of widening the page.
- **Typography:** the heading scale above with no shaded title bar; a 75-character measure for
  running text; a monospace stack for code; 16 px paragraph spacing.
- **Links:** no underline in running text (link against body text is 3.07:1, above the 3:1 that
  WCAG 1.4.1 needs when colour alone marks a link); underline on hover and keyboard focus. The
  header's Prev/Up/Next links follow the same rule.
- **Admonitions:** rounded right edge, 16 px title, no trailing paragraph margin.

- **Theme colours everywhere:** search-result links, the skip link and DocBook `<hr>` rules
  (title page, footnotes) use tokens instead of the browser's defaults.

### Colour schemes (dark mode)

The modern theme has a light and a dark scheme; classic has only its reference look.

| Reader's choice (`#wh-color-scheme`) | `<html data-wh-color-scheme>` | Scheme |
|---|---|---|
| System (default) | absent | dark when the system prefers dark (`prefers-color-scheme`), otherwise light |
| Light | `light` | light |
| Dark | `dark` | dark |

- The button in the header cycles System → Light → Dark. Its icon (half disc, sun, moon) and its
  accessible name ("Colour scheme: Dark") show the current choice.
- The choice is stored in `localStorage` (`wh:color-scheme`; System removes it) and other open
  tabs follow it. `js/theme-init.js` is a small script loaded **without** `defer` in `<head>`,
  before the stylesheets, so a stored choice applies before the first paint with no light flash.
  Without storage (private windows, some `file://` set-ups) the system preference applies.
- The dark tokens are declared twice in `theme-modern.css`, under
  `:root[data-wh-color-scheme="dark"]` and under `prefers-color-scheme: dark` with
  `:root:not([data-wh-color-scheme="light"])`. Both are inside `@media screen`, so **printing
  always uses the light colours**. `color-scheme: light | dark` is set too, so form controls and
  scroll bars follow.

Dark values: page #0d1117, header, code, table header and stripes #151b23, text #e6edf3, muted and
labels #9198a1, borders and rules #3d444d, links and tab indicator #4493f8 (visited #ab7df8,
hover #79b8ff), current TOC page #1c2d41, selected tab #1f3a5f, hover #212830, search highlight
#614c00, admonitions note #4493f8 on #0f1f33, tip #3fb950 on #0f2a19, important #d29922 on
#2e2408, warning and caution #f85149 on #33151a.

**No unthemed elements** (the phase 4 exit criterion) is checked by browser test F10 with
`src/test/resources/browser/dark-scan.js`. In dark mode it walks every visible element and
reports light backgrounds, light grey borders and rules, light-scheme icons, browser-default
link colours, and text below AA contrast against its actual background. It covers a
data-dictionary entry, a long permissible-values table, a page with search-term highlights, the
search results, and the narrow layout with the drawer open. Run in light mode as a control, the
same scan reports about 30 problems per page. F11 covers the button and the stored choice.

### Print and accessibility (phase 5)

**Print** (modern only, `@media print` in `theme-modern.css`; classic print is unchanged):
external links (`http:` / `https:`) print their address after the text, links within the site do
not; table rows, admonitions, figures, examples and code blocks avoid page breaks inside;
titles avoid a break after them; the sticky table header becomes static so `thead` repeats on
each page; code wraps; the reading measure is lifted. The dark scheme is screen-only, so print
is always light.

**Accessibility fixes, both themes** (found by axe-core; attributes only, no visual change):

| Finding (axe impact) | Fix |
|---|---|
| Focusable splitter without a value (critical, `aria-required-attr`) | `aria-valuemin="10" aria-valuemax="70" aria-valuenow="25"` in the markup; `webhelp.js` keeps `aria-valuenow` (side-pane width in % of the window) up to date |
| Scrollable topic pane not reachable by keyboard (serious, `scrollable-region-focusable`) | `main#wh-content` has `tabindex="0"`; a focus ring shows for keyboard focus only (`:focus-visible`) |
| SVG figure without a text alternative (serious, `object-alt`) | `webhelp.xsl` gives DocBook's `<object type="image/svg+xml">` `role="img"` and the mediaobject's `alt` / `textobject` as `aria-label` |

Remaining, moderate only: the splitter lies outside a landmark (`region`).

**Keyboard:** the TOC tree is now **one Tab stop** (roving `tabindex`, ARIA tree pattern): the
current page's entry, or the entry last moved to, has `tabindex="0"`, the rest `-1`; the arrow
keys move inside the tree; after Collapse all the Tab stop moves to the nearest visible entry.
Before, every visible TOC entry was a Tab stop (hundreds in PDS4) between the header and the
content.

**Tests:** F12 walks reader guide §8 by keyboard in Chromium, Firefox and WebKit (skip link;
every Tab stop visible with a focus outline; the tree a single stop; Home / End; splitter
resize with `aria-valuenow`; access keys p / u / n / h, pressed in Firefox where headless
browsers honour them). F13 runs axe-core 4.10 (all rules) on an entry, a highlighted page,
search results and the home page, plus, for modern, the open drawer and dark mode, and fails on
any serious or critical finding.

### Contrast

`CssTokensTest.modernColoursMeetWcagAa` and `modernDarkColoursMeetWcagAa` check these pairs on
every build, plus TOC text and links on a hovered row (light 14.06 and 4.62, dark 12.60 and
4.80). Classic values are shown for comparison only: they are the reference look and are not
changed.

| Foreground / background | Classic | Modern light | Modern dark | Minimum |
|---|---|---|---|---|
| text / bg | 21.00 | 15.80 | 16.02 | 4.5 |
| text / header-bg | 18.10 | 14.84 | 14.65 | 4.5 |
| muted / bg | 9.74 | 6.11 | 6.50 | 4.5 |
| muted / header-bg | 8.39 | 5.74 | 5.94 | 4.5 |
| separator / header-bg | **3.06** | 5.74 | 5.94 | 4.5 |
| tab-text / header-bg | 5.17 | 6.27 | 5.59 | 4.5 |
| tab-selected-text / accent | 9.51 | 11.26 | 9.72 | 4.5 |
| toc-text / bg | 16.01 | 15.80 | 16.02 | 4.5 |
| toc-text / selected-bg | 13.73 | 13.89 | 11.84 | 4.5 |
| result-group-text / bg | 5.74 | 6.11 | 6.50 | 4.5 |
| link / bg | 9.40 | 5.19 | 6.11 | 4.5 |
| link-visited / bg | 11.95 | 5.05 | 6.33 | 4.5 |
| link-hover / bg | 5.89 | 7.59 | 9.11 | 4.5 |
| link / table-stripe | — | 4.88 | 5.59 | 4.5 |
| link-visited / table-stripe | — | 4.74 | 5.79 | 4.5 |
| link / note-bg | 8.75 | 4.56 | 5.36 | 4.5 |
| title-text / bg | 12.63 | 15.80 | 16.02 | 4.5 |
| text / table-head-bg | — | 14.84 | 14.65 | 4.5 |
| text / table-stripe | — | 14.84 | 14.65 | 4.5 |
| table-label / bg | — | 6.11 | 6.50 | 4.5 |
| table-label / table-stripe | — | 5.74 | 5.94 | 4.5 |
| table-label / table-head-bg | — | 5.74 | 5.94 | 4.5 |
| text / code-bg | 19.60 | 14.84 | 14.65 | 4.5 |
| text / highlight | 17.88 | 13.84 | 6.99 | 4.5 |
| text / note-bg, tip-bg, important-bg, warning-bg | 19.28–20.02 | 13.78–14.66 | 12.95–14.07 | 4.5 |
| focus / bg | 6.29 | 5.19 | 6.11 | 3 |
| focus / header-bg | 5.42 | 4.88 | 5.59 | 3 |
| input-border / bg | **2.85** | 3.45 | 3.57 | 3 |

The two bold classic values are below the WCAG minimum; they come from the reference look.
