# docbook-docs-site

Generates the browsable, searchable PDS4 Data Dictionary **documentation site** from the Data
Dictionary DocBook file that LDDTool writes. The site is static HTML, CSS and JavaScript: it needs
no server and works from `file://`.

This module was moved here from the standalone `docbook-webhelp-modern` project (commit
`ce2b511`) as phase 2b of its LDDTool integration plan (theme #1117).

| Item | Name |
|---|---|
| Java package | `gov.nasa.pds.docsite` (library API: `DocsSite`, `DocsSiteException`) |
| Command line | `java -cp "lib/*" gov.nasa.pds.docsite.cli.DocsSiteCli <command>` (`docs-site generate`, `validate`, `preview`, `clean`, `baseline`, `version`) |
| Configuration | `config/site.yaml` (legacy theme), `config/site-modern.yaml` (modern theme) |
| Themes | `modern` (LDDTool's choice) and `legacy` (the look of the previous, Oxygen-built site; the generator's default) |
| Output marker | `.docs-site` (`.webhelp-classic`, from the standalone project, is still accepted) |

Names kept on purpose: the vendored DocBook XSL (it has its own `webhelp/` folder), the header of
the committed regression baseline (it is never rewritten), the `--wh-*` CSS tokens and `wh.*` XSL
parameters (readers' custom CSS depends on them), and `oxygen-main.html` (a redirect for old
bookmarks).

## Build and test

```bash
mvn -pl docbook-docs-site verify                   # unit tests, integration tests, PDS4 regression
mvn -pl docbook-docs-site -Phtml-validate verify   # also validate the generated HTML
mvn -pl docbook-docs-site -Pquality verify         # SpotBugs and FindSecBugs
mvn -pl docbook-docs-site -Pbrowser verify         # Playwright browser tests (opt-in)
```

The integration tests run against the packaged jar, so they also cover `jar:` stylesheet URIs.

## Rules that travel with this code

1. **No Oxygen.** Never use, copy or adapt Oxygen XML Editor, Oxygen WebHelp or Syncro Soft code,
   CSS, JS, fonts or images. The Oxygen-built reference site (`sources/oxygen-reference/`) is
   proprietary and is never committed (see `.gitignore`). The Maven enforcer bans Oxygen
   artefacts, and
   `SiteAssemblerTest.staticFilesContainNoOxygenMaterial` checks the site files.
2. **Don't edit `src/main/resources/docbook-xsl-1.79.2/`.** It is the vendored DocBook XSL 1.79.2,
   stored byte for byte (`.gitattributes`), and its digest is checked. Override templates in
   `src/main/resources/xslt/site.xsl` instead.
3. **Keep the Java and JavaScript search code identical:** `Tokenizer.java` and `tokenize()`, and
   `PorterStemmer.java` and the stemmer in `src/main/resources/site/search/search.js`.
4. **Site JavaScript builds the DOM with `textContent`,** never `innerHTML` or `eval`.
5. **The regression baseline** (`tests/regression/baseline/`) changes only when the reference
   changes. Never update it from this module's own output.
6. CSS uses `--wh-*` tokens only (`CssTokensTest`).
