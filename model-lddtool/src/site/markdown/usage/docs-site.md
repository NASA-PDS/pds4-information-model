# Reading the Data Dictionary Documentation Site

`lddtool --docs` writes a browsable Data Dictionary documentation site in `export/docs/` (see
[Usage](index.html)). This page explains how to read and share that site. It is for anyone who
reads it: data providers, label authors, data users and node staff.

Readers need nothing installed. The site works in any current browser, from a web server or from
a copy on disk: open `export/docs/index.html`.

## 1. The screen at a glance

```
┌──────────────────────────────────────────────────────────────────────┐
│ ☰  PDS4 Data Dictionary                   [ Search…   ]  ◐  [Print] │  ← header
├────────────────────┬─────────────────────────────────────────────────┤
│ Content  Search    │ Home › Chapter › Page             ◀ Prev ▲ Up ▶ │  ← breadcrumb, Prev/Up/Next
│ [−] [+]            │                                                 │
│ ▸ Introduction     │   The page you are reading                      │
│ ▾ Product Classes  │                                                 │
│     Product_…      │                                                 │
└────────────────────┴─────────────────────────────────────────────────┘
   side pane, with the       ↑ drag this divider to resize
   Content / Search Results
   tabs at its top
```

| Part | What it does |
|---|---|
| **☰** menu button | On a narrow window or a phone, opens the side pane over the page (§8) |
| **Search box** | Searches the whole site (§4) |
| **◐** colour-scheme button | Switches between your system setting, Light and Dark (§7) |
| **Print** button | Prints the current page without the header and side pane (§9) |
| **Content** tab | Shows the table of contents in the side pane |
| **Search Results** tab | Shows your latest search results in the side pane |
| **Breadcrumb** | Where the current page sits in the book. Click any part to go there |
| **◀ Prev ▲ Up ▶ Next** | Previous page, the page one level up, next page |

## 2. Finding your way with the table of contents

With `-p --docs` the site holds the Common dictionary, in seven chapters:

| Chapter | Contains |
|---|---|
| **Introduction** | Audience, acknowledgements, scope, applicable documents |
| **Product Classes** in the common namespace | Top-level product types (`Product_Bundle`, `Product_Observational`, …) |
| **Support classes** in the common namespace | Classes used inside products (`Identification_Area`, `File_Area_…`, …) |
| **OPS catalog classes** | Classes used by PDS operations catalogs |
| **Attributes** in the common namespace | One page per attribute *in a given class*, e.g. "abstract_desc in Service" |
| **Data Types** | `ASCII_AnyURI`, `ASCII_Real`, … with their limits and patterns |
| **Units of Measure** | Unit classes and their permitted unit ids |

With `-lp --docs`, each local data dictionary given on the command line adds two chapters, in
alphabetical order of namespace, between *Attributes in the common namespace* and *Data Types*:
**Classes in the *x* namespace** and **Attributes in the *x* namespace** (for example `geom`,
`img`, `cassini`).

How to use the tree:

- Click a title to open the page.
- Click **▸** to expand a branch and **▾** to collapse it.
- **[+]** expands every branch and **[−]** collapses them all. Large chapters such as *Attributes*
  have about a thousand entries, so collapse all first if the tree gets long.
- The page you are reading is highlighted in the tree and scrolled into view.
- The branches you open, and the width of the side pane, are remembered while you browse.
- Drag the divider between the side pane and the page to make either one wider.

## 3. Moving between pages

- **◀ Prev / ▶ Next** go through the book in order. **▲ Up** goes to the chapter (or parent
  section). These links appear above the page and again at the bottom of each page, together
  with **Home**.
- The **breadcrumb** (e.g. *PDS4 Data Dictionary › Support classes … › Identification_Area*)
  shows where you are. Each part is a link.
- Links inside a page (a class name in a hierarchy, an attribute, a data type) take you straight
  to that entry.
- Your browser's **Back** and **Forward** buttons work as usual.

## 4. Searching

Type one or more words in the search box and press **Enter**. The side pane switches to
**Search Results** (on a phone, it opens over the page):

- The best matches are listed first. Pages containing more of your words come before pages
  with fewer, and matches in a page title count for more.
- Each result shows the page title and the start of its text.
- When you open a result, your search words are **highlighted** on that page.
- The results stay in the **Search Results** tab while you browse, so you can work through them
  one by one. Click the **Content** tab to return to the table of contents.

| Type this | To find |
|---|---|
| `bundle collection` | Pages with either word; pages with both rank first |
| `bundle AND collection` (or `+bundle +collection`) | Pages containing both words |
| `bundle OR collection` | Pages containing either word |
| `NOT deprecated` (or `-deprecated`) | Leaves out pages containing the word |
| `"byte stream"` | The exact phrase (see the note below) |
| `encod*` | Words that start with `encod`: `encoding`, `encoded`, … |

Search rules:

- Upper and lower case are treated the same.
- Very common words such as *the*, *of* and *and* are ignored.
- Word endings are ignored: `files` also finds *file* and *filing*.
- **Names with underscores are split:** `last_index` also finds pages that contain only *last* or
  only *index*. Those rank lower. For the exact name, use quotes, `"last_index"`, or
  `last AND index`.

> **Phrases when reading from disk.** If you opened the site from a file on your computer (the
> address starts with `file://`), a quoted phrase finds pages that contain all of its words,
> not necessarily next to each other. From a web server, phrases are exact.

## 5. Reading a Data Dictionary entry

Every class, attribute, data type and unit is shown as a table that fills the width of the page.
Rows are striped so you can follow them across, each field starts with a grey label (such as
*Name:* or *Type:*), and long values wrap instead of running off the page. In long tables, the
**Name** row stays at the top of the window while you scroll.

### Class entries

| Field | Meaning |
|---|---|
| **Name** | The class name as used in PDS4 labels, e.g. `Product_Ancillary` |
| **DD Version / IM Version** | The Data Dictionary and Information Model versions this entry belongs to |
| **Description** | The definition of the class |
| **Namespace Id** | The namespace that defines the class, e.g. `pds` |
| **Steward** | The group responsible for the definition (e.g. `pds`, `ops`) |
| **Role** | `concrete` (can appear in a label) or `abstract` (only a parent for other classes) |
| **Status** | e.g. `Active` |
| **Class Hierarchy** | The chain of parent classes, from the most general to this class, separated by `::`. Each name is a link |
| **Attribute(s)** | The attributes of the class: **Name** (a link to the attribute's entry), **Cardinality** and permitted **Value**. "No Attributes" if there are none |
| **Association(s)** | The classes this class contains: the association **Name**, its **Cardinality**, and the **Class** (a link) |
| **Referenced from** | The classes that refer to this one, or "None" |

**Cardinality** means *minimum..maximum* occurrences: `1..1` is required exactly once, `0..1` is
optional, and `1..Unbounded` means one or more.

### Attribute entries

An attribute can be defined differently in different classes, so each page covers one attribute
in one class. The page title says which, e.g. **"abstract_desc in Service"**.

| Field | Meaning |
|---|---|
| **Name**, **DD / IM Version**, **Description**, **Namespace Id**, **Steward**, **Status** | As for classes |
| **Class Name** | The class this definition belongs to (a link) |
| **Type** | The data type of the value (a link to the *Data Types* chapter) |
| **Minimum / Maximum Value** | Numeric limits, or "None" |
| **Minimum / Maximum Characters** | Length limits for the value |
| **Unit of Measure Type / Default Unit Id** | The kind of unit the value takes, and its default unit, or "None" |
| **Attribute Concept / Conceptual Domain** | The ISO/IEC 11179 classification of the attribute |
| **Nillable** | `true` if the value may be left empty with a nil reason |
| **Pattern** | A pattern the value must match, or "None" |
| **Permissible Value(s)** | The allowed values (**Value**) and what each one means (**Value Meaning**), or "No Values" if any value of the right type is allowed |

### Data type and unit of measure entries

A data type shows its **Name**, **Version Id**, **Description**, **Schema Base Type** (the
underlying XML Schema type, e.g. `anyURI`), **Minimum / Maximum Value**, **Minimum / Maximum
Characters** and **Pattern**. A unit of measure shows its **Name** (e.g.
`Units_of_Acceleration`), **Version Id**, **Description**, and the permitted **Unit Id** values.

## 6. Links and bookmarks

- Every page has its own address, such as `…/ch03s10.html`, and each class and attribute has its
  own anchor, so a link can point to one entry. Right-click an entry link in a page and choose
  **Copy link**.
- Links in the form used by the earlier Data Dictionary site (`oxygen-main.html`,
  `index.html#ch03s10.html`) redirect to the right page.

> Page names such as `ch03s10` are positions in the book and can shift between versions. When
> citing an entry, give the class or attribute name together with the DD version.

## 7. Light and dark colours

The site follows your computer's or phone's light or dark setting. To choose for this site
instead, click the **◐** button in the header. It switches between your system setting, Light
and Dark, and your choice is remembered. Printing always uses light colours.

## 8. Phones and narrow windows

When the window is narrower than about 900 pixels, the side pane is hidden so the page can use
the full width. Tap **☰** at the top left to open the table of contents and search results over
the page. Close it with **Esc**, the **☰** button again, or a tap beside the pane.

## 9. Printing

Click **Print** in the header, or use your browser's Print command (Ctrl+P / ⌘P). Only the page
content is printed, without the header and side pane. Use your browser's "Save as PDF" printer
to keep a PDF of a single entry.

## 10. Keyboard and accessibility

| Where | Keys |
|---|---|
| Anywhere | **Tab** / **Shift+Tab** move between controls; **Enter** activates a link or button. The first **Tab** shows a **Skip to content** link |
| Table of contents | **↑ / ↓** previous / next entry; **→** expand; **←** collapse, or move to the parent; **Home / End** first / last entry |
| Content / Search Results tabs | **← / →** switch tabs |
| Pane divider | Focus it with Tab, then **← / →** to resize |
| Menu drawer (narrow windows) | **☰** opens it; **Esc** closes it |
| Page navigation (access keys) | **p** previous, **n** next, **u** up, **h** home, with **Alt** (Chrome, Edge on Windows), **Alt+Shift** (Firefox) or **Ctrl+Option** (macOS) |

Controls have text labels for screen readers and a visible focus outline. Text and background
colours meet the WCAG AA contrast level in both light and dark colours.

## 11. Sharing the site

The `export/docs/` folder is the complete site. Copy it as it is:

| Destination | How |
|---|---|
| A web server | Copy the folder, e.g. `rsync -a export/docs/ server:/var/www/dd/` |
| GitHub Pages | Commit the folder contents to the Pages branch, or upload them with the Pages action |
| A shared drive, or offline | Zip the folder. Readers unzip it and open `index.html` |

The `.docs-site` file in the folder marks it as written by LDDTool, so that a later `--docs` run
may replace it. It does not need to be deployed.

## 12. Questions and answers

**Search finds too many pages for a name with underscores.** Names are also searched by their
parts. Put the name in quotes (`"file_name"`) or use `file AND name`.

**The table of contents is very long.** Click **[−]** to collapse everything, then open only the
chapter you need. Or use search.

**I can't see the table of contents.** The window is narrow, so the side pane is hidden. Tap
**☰** at the top left, or make the window wider.

**Can I use the site offline?** Yes. Open `index.html` from a copy of the folder. Everything,
including search, works without a network connection.

**Which version of the dictionary am I reading?** The title page (Home) shows the Information
Model version and generation date, and each entry shows its **DD Version** and **IM Version**.
