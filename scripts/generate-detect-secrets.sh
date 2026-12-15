#!/bin/bash

detect-secrets scan . \
               --all-files \
               --disable-plugin AbsolutePathDetectorExperimental \
               --exclude-files '\.secrets..*' \
               --exclude-files '\.git.*' \
               --exclude-files '\.pre-commit-config\.yaml' \
               --exclude-files 'target' \
               --exclude-files 'docs/release/.*' \
               --exclude-files 'model-ontology/src/ontology/.*' \
               --exclude-files 'model-dmdocument/src/main/java/gov/nasa/pds/model/plugin/.*' \
               --exclude-files 'model-lddtool/src/main/resources/.*' \
               --exclude-files '\.metadata/*' \
               --exclude-files 'model-lddtool/src/test/.*' \
               --exclude-files 'docs/namespace-registry/.*' \
               --exclude-files 'docbook-docs-site/src/main/resources/docbook-xsl-1\.79\.2/.*' \
               --exclude-files 'docbook-docs-site/src/main/resources/schema/.*' \
               --exclude-files 'docbook-docs-site/tests/regression/baseline/.*' \
               --exclude-files '\.vscode.*' > .secrets.baseline
