# Provenance: DocBook XSL Stylesheets 1.79.2

| Item | Value |
|---|---|
| Component | DocBook XSL Stylesheets (namespace-aware, for DocBook 5) |
| Version | 1.79.2 |
| Upstream | https://github.com/docbook/xslt10-stylesheets |
| Download URL | https://github.com/docbook/xslt10-stylesheets/releases/download/release%2F1.79.2/docbook-xsl-1.79.2.zip |
| Archive SHA-256 | `853dce096f5b32fe0b157d8018d8fecf92022e9c79b5947a98b365679c7e31d7` |
| Licence | DocBook XSL licence (MIT-style); full text in `COPYING` |
| Retrieved | 2026-11-17 |

## Subset vendored

Only the directories needed for XHTML chunked output are included, **unmodified**:

```
COPYING  README  VERSION  VERSION.xsl
common/        (excluding common/build.xml)
highlighting/
lib/
xhtml/
```

Tree digest (SHA-256 of the sorted per-file `sha256sum` listing, excluding this file):
`2e1f7f2617c35bfa25151dbc00028ac047217fc12738ca6fc8d50d4495ac634a`

## Licence compliance

The DocBook licence requires that a *modified* stylesheet that is publicly distributed
be identified by a different name. These files are **not modified**. All project
customisations live in separate files under `src/main/resources/xslt/` that import
these stylesheets.

## Updating

Run `scripts/cma/cma.sh assess`. It recomputes the tree digest and reports drift. To
upgrade, replace the directory with the new release subset, update this file, and run
the full regression suite (`scripts/cma/cma.sh regression`).
