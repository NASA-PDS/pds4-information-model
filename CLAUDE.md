# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Overview

The PDS4 Information Model repository generates the NASA Planetary Data System's PDS4 Information Model, including XML schemas, Schematron files, data dictionaries, ontologies and the Data Dictionary documentation site. The Maven reactor has four modules that work together to process ontology data and generate the output artifacts.

## Core Architecture

### Multi-Module Maven Structure

The parent POM (`pom.xml`, `gov.nasa.pds:model`) builds these modules, in this order:

1. **docbook-docs-site** - Data Dictionary documentation site generator (library)
   - Converts the Data Dictionary DocBook file into a static, searchable HTML site
   - Java package `gov.nasa.pds.docsite`; library API `DocsSite` / `DocsSiteException`
   - Built first because `model-dmdocument` depends on it (`${project.version}`); see [Documentation Site](#documentation-site-the---docs-option)

2. **model-dmdocument** - Maven plugin that serves as the core engine
   - Main entry point: `DMDocument.java` (can be run as standalone or Maven plugin)
   - Processes ontology `.pins` and `.pont` files from `model-ontology`
   - Generates data dictionaries, XML schemas, Schematron rules, JSON, OWL/RDF outputs, and (with `--docs`) the documentation site
   - Packaged as an executable JAR that is bundled into `model-lddtool`

3. **model-ontology** - Ontology data container
   - Contains Protégé ontology instances in `src/ontology/Data/`
   - Stores master ontology files: `dd11179.pins`, `DMDocument.pins`, `Glossary.pins`, `UpperModel.pont`
   - The current IM version's files are at the top of `Data/`; older versions are in versioned subdirectories (1B00, 1C00, ... 1Q00)

4. **model-lddtool** - Local Data Dictionary Tool (LDDTool)
   - Command-line tool for processing Ingest_LDD XML files
   - Copies `model-dmdocument` in as `DMDocument.jar`; its dependencies (including `docbook-docs-site`, Saxon-HE, Jing, jsoup) go into the package's `lib/`
   - Validates and integrates LDDs (Local Data Dictionaries) into the master model
   - Generates namespace-specific schemas and documentation
   - Distribution archives: `model-lddtool/target/lddtool-<version>-bin.tar.gz` and `.zip`

`model-termmap` is in the repository but not in the reactor.

### Key Data Flow

1. Ontology data in `.pins`/`.pont` format (stored in `model-ontology/src/ontology/Data/`)
2. `DMDocument` reads and parses these files, building an in-memory DOM model
3. Various writer classes generate output artifacts (XSD, SCH, JSON, RDF, DocBook, etc.); `ExportModels` calls them
4. For LDDTool runs, Ingest_LDD XML files are merged with the master model
5. Output is written to configured directories (typically `export/` for LDDTool runs, `target/` for builds)

### Information Model Versions

The system supports multiple PDS4 Information Model versions. The current build version is defined in `DMDocument.java`:
- `buildIMVersionId = "1.27.0.0"`
- `buildIMVersionFolderId = "1R00"`

Alternate IM versions (1B00 through 1R00) can be specified using the `-V` flag in LDDTool. Each older version has its own data files in `model-ontology/src/ontology/Data/<version>/`.

## Build Commands

### Standard Build
```bash
# Clean, test and install all modules (about 8 minutes)
mvn clean install

# This will:
# - Build and test docbook-docs-site (unit + integration tests, about 35 s)
# - Compile model-dmdocument and model-ontology
# - Run the Cucumber tests in model-lddtool
# - Create executable JARs and distribution archives
```

### One Module
```bash
mvn -pl docbook-docs-site verify          # the documentation site generator only
mvn -pl model-lddtool -am package -DskipTests
```

### Generate the Project's Maven Site
```bash
# Must run package first
mvn clean package
mvn site:site site:stage

# View generated docs
open target/staging/model/index.html
```

### Skip Tests During Build
```bash
mvn clean package -DskipTests
```

## Testing

### Test Framework
LDDTool tests use Cucumber (BDD framework) with JUnit integration. Test definitions are in Gherkin feature files. `docbook-docs-site` has its own JUnit unit and integration tests (see its `README.md`).

### Running All Tests
```bash
mvn clean test
```

Always complete a `mvn clean test` or `mvn clean compile` after making code changes. Which one you run depends upon the significance of the code change. Use your best judgement. Integration tests of `docbook-docs-site` run in `verify`, not `test`.

### Test Structure
- Feature files: `model-lddtool/src/test/resources/features/`
  - `integration.feature` - Main integration test scenarios (the `@docs_site` examples cover `--docs`)
  - `validate.feature` - Validation test scenarios
- Test data: `model-lddtool/src/test/resources/data/`
- Test step definitions: `model-lddtool/src/test/java/`

### Running Specific Tests
Cucumber tests are tagged (e.g., `@NASA-PDS/pds4-information-model#738`). To run specific tests, modify the test runner or use Maven profiles.

### Important Test Configuration
The `model-lddtool/pom.xml` configures Surefire with:
- System property: `data.home=${project.basedir}/../model-ontology/src/ontology/Data`
- Memory settings: `-Xms512m -Xmx2048m -Xss1024m`

### Diagnosing Test Failures
When `mvn test` fails, detailed validate output for each test case is written to:
```
model-lddtool/target/test/report_<testDir>.json
```
For example, a failure in the `github894` test case → `model-lddtool/target/test/report_github894.json`.

These JSON reports contain the full validate output including `totalErrors`, `totalWarnings`, and individual error messages — useful for understanding whether a count mismatch is due to missing test data, a validate behavior change, or a genuine regression.

### Validate Dependency Caution
The tests depend on `gov.nasa.pds:validate` (test scope, version in `model-lddtool/pom.xml`). If it is ever set to a SNAPSHOT version, tests may pass in CI but fail locally (or vice versa) when the SNAPSHOT changes between runs. Compare the JAR timestamp in `~/.m2/repository/gov/nasa/pds/validate/` if you see unexpected count mismatches.

## LDDTool Usage

LDDTool is the primary command-line interface for working with Local Data Dictionaries.

### Basic Syntax
```bash
# After building, unpack the distribution archive and run its script
tar -xzf model-lddtool/target/lddtool-<version>-bin.tar.gz
lddtool-<version>/bin/lddtool [options] <Ingest_LDD_files>
```

The scripts pass `JAVA_OPTS` to Java (for example `JAVA_OPTS=-Xmx4g` for the full model). Arguments can be read from a file: `lddtool -lpJ --docs @all-ldds.txt`.

### Common Options
- `-p` - Set context to PDS4 (required for all operations)
- `-l` - Process local data dictionary input files
- `-V <version>` - Specify IM version (e.g., `-V 1R00`, `-V 1Q00`)
- `-J` - Generate JSON output
- `-a` - Include all namespaces in JSON output (use with `-J`)
- `-D` - Write Data Dictionary DocBook file
- `--docs` - Write the DocBook file (implies `-D`) and the Data Dictionary documentation site in `export/docs/`
- `-n` - Write nuance property maps to LDD schema annotation
- `-d` - Omit "mission" from namespace (for discipline dictionaries)
- `-M`, `-m`, `-N`, `-s`, `-1`, `-T`, `-O`, `-o`, `-C` - see `lddtool -h` and `model-lddtool/src/site/markdown/usage/index.md.vm`
- `-v` - Display version information

### Example Commands
```bash
# Generate LDD with JSON output for current IM version
lddtool -lpJ PDS4_EXAMPLE_IngestLDD.xml

# Generate LDD for alternate IM version
lddtool -lpJ -V 1Q00 PDS4_EXAMPLE_IngestLDD.xml

# Generate master PDS4 schemas for specific IM version
lddtool -p -V 1R00

# Generate the Common dictionary's documentation site
lddtool -p --docs
```

## Updating for New IM Versions

When a new Information Model version is released:

1. Update test XML files with new IM version:
```bash
cd scripts
python3 update_version.py <new-version> ../model-lddtool/src/test/resources/data/update_version/
```

2. Update `DMDocument.java` constants:
   - `buildIMVersionId`
   - `buildIMVersionFolderId`
   - Add new version to `alternateIMVersionArr` in the `init()` method

3. Ensure new version data exists in `model-ontology/src/ontology/Data/<new-version>/`

4. Update the `-V` argument choices in `DMDocument.getArgumentParserNamespace()`

## Code Organization Patterns

### Configuration Loading
Configuration is loaded from `config.properties` files located in:
- `model-ontology/src/ontology/Data/config.properties` (namespace configuration)
- `model-ontology/src/ontology/Data/<version>/config.properties` (version-specific)

Properties include IM version, namespace definitions, steward information, and URL patterns.

### Namespace Management
Namespaces are configured in `config.properties` with entries like:
- `lSchemaFileDefn.<namespace>.identifier` - Namespace ID
- `lSchemaFileDefn.<namespace>.isMaster` - Whether it's the master (Common) dictionary
- `lSchemaFileDefn.<namespace>.stewardArr` - Steward organizations
- `lSchemaFileDefn.<namespace>.nameSpaceURL` - Base URL for namespace

The `SchemaFileDefn` class represents each namespace configuration.

### State Management
The `DMDocument` class contains extensive static state variables that control processing:
- Flags for different export formats (`exportJSONFileFlag`, `exportDDFileFlag`, `exportDocsFlag`, etc.)
- IM version information (`infoModelVersionId`, `schemaLabelVersionId`, `pds4BuildId`)
- Processing context (`LDDToolFlag`, `PDSOptionalFlag`)
- Master data structures (`masterDOMInfoModel`, `masterAllSchemaFileSortMap`)

**Important**: The `DMDocument.run()` method calls `reset()` at the end to clean up static state, allowing the tool to be run multiple times in the same JVM. Add every new flag to `reset()`.

### Line Endings
`core.autocrlf` is often `true` on Windows clones, and a few files (for example `DMDocument.java`) are stored with CRLF line endings. Keep each file's stored line endings so a diff shows only real changes. `docbook-docs-site/.gitattributes` sets LF for that module and stores the vendored files byte for byte.

## Directory Structure Notes

- `docbook-docs-site/` - Documentation site generator module (see its `README.md`)
- `scripts/` - Utility scripts (update_version.py, generate-detect-secrets.sh, generate-core-ldd.sh, namespace registry)
- `test/` - Integration test data and smoke test scripts
- `docs/` - Project documents (LDDs, namespace registry, requirements)
- Each module has standard Maven structure: `src/main/java`, `src/test/`, `src/site/`

## Documentation Site (the `--docs` option)

### Overview

`lddtool --docs` writes the Data Dictionary DocBook file (as `-D` does) and then, in the same JVM, the browsable Data Dictionary documentation site in `export/docs/`. The site is static HTML, CSS and JavaScript with a contents tree, full-text search, light and dark colours and a narrow-screen layout; it needs no server and works from `file://`. It replaces the earlier Oxygen-built Data Dictionary site; no Oxygen software is used.

- `-p --docs` builds the Common dictionary; `-lp --docs <Ingest_LDD files>` adds two chapters per stacked LDD namespace.
- The full Common + Discipline + Mission model (about 60 LDDs) builds in under two minutes, about 6,400 pages, with `JAVA_OPTS=-Xmx4g` (about 0.8 GB of heap is used).

### How It Works

- `ExportModels` calls `WriteDDDocsSite` right after `WriteDOMDocBook` (in `writeAllArtifacts` and `writeLDDArtifacts`) when `exportDocsFlag` is set.
- `WriteDDDocsSite` calls `DocsSite.builder()...theme("modern")...generate()` and maps the generator's messages to the LDDTool log (`Utility.registerMessage`).
- The pipeline in `docbook-docs-site`: hardened XML input → DocBook XSL 1.79.2 (vendored, unmodified) on Saxon-HE through the customisation layer `xslt/site.xsl` → original site CSS/JS → search index built in Java → link check.
- The site is written to a temporary folder and moved into place only if it builds without errors; a failure is logged as an error and every other LDDTool artifact is still written.
- An existing `export/docs/` is replaced only if it carries the `.docs-site` marker file (an earlier `--docs` run made it).
- LDDTool always uses the `modern` theme; there is no theme option.

### Reader and User Documentation

- `model-lddtool/src/site/markdown/usage/index.md.vm` - the `--docs` option, `@FILE`, memory
- `model-lddtool/src/site/markdown/usage/docs-site.md` - reading, searching and sharing the site
- `docbook-docs-site/README.md` - the module: names, commands, build and test, rules

### Rules for `docbook-docs-site`

1. **No Oxygen.** Never use, copy or adapt Oxygen XML Editor, Oxygen WebHelp or Syncro Soft code, CSS, JS, fonts or images, and never run Oxygen tools. The Oxygen-built reference site (`docbook-docs-site/sources/oxygen-reference/`) is proprietary and is never committed. The Maven enforcer and `SiteAssemblerTest.staticFilesContainNoOxygenMaterial` check this.
2. **Don't edit `src/main/resources/docbook-xsl-1.79.2/`.** Its digest is checked. Override templates in `src/main/resources/xslt/site.xsl` instead.
3. **Keep the Java and JavaScript search code identical:** `Tokenizer.java` and `tokenize()`, `PorterStemmer.java` and the stemmer in `site/search/search.js`.
4. **Site JavaScript builds the DOM with `textContent`**, never `innerHTML` or `eval`.
5. **The regression baseline** (`docbook-docs-site/tests/regression/baseline/`) changes only when the reference changes. Never update it from the module's own output.
6. CSS uses `--wh-*` tokens only (`CssTokensTest`); every token is documented in `docbook-docs-site/docs/architecture/css-tokens.md`.
7. Use "documentation site", not "WebHelp" or "classic", in new code, messages and docs. The themes are `modern` and `legacy`. Names kept on purpose are listed in `docbook-docs-site/README.md`.

### Build and Test

```bash
mvn -pl docbook-docs-site verify                   # unit tests, integration tests, PDS4 regression
mvn -pl docbook-docs-site -Phtml-validate verify   # also validate the generated HTML
mvn -pl docbook-docs-site -Pquality verify         # SpotBugs and FindSecBugs
mvn -pl docbook-docs-site -Pbrowser verify         # Playwright browser tests (opt-in)
```

## Secret Detection

The repository uses slim-detect-secrets (NASA-AMMOS fork) to prevent committing sensitive information. A custom script generates the `.secrets.baseline` file:
```bash
./scripts/generate-detect-secrets.sh
```

This is necessary because many files need to be ignored for this specific repository.
