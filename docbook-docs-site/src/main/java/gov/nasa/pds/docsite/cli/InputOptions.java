// Copyright 2026, California Institute of Technology ("Caltech").
// U.S. Government sponsorship acknowledged.
//
// All rights reserved.
//
// Redistribution and use in source and binary forms, with or without
// modification, are permitted provided that the following conditions are met:
//
// * Redistributions of source code must retain the above copyright notice,
// this list of conditions and the following disclaimer.
// * Redistributions must reproduce the above copyright notice, this list of
// conditions and the following disclaimer in the documentation and/or other
// materials provided with the distribution.
// * Neither the name of Caltech nor its operating division, the Jet Propulsion
// Laboratory, nor the names of its contributors may be used to endorse or
// promote products derived from this software without specific prior written
// permission.
//
// THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
// AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
// IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
// ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE
// LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
// CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
// SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
// INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
// CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
// ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
// POSSIBILITY OF SUCH DAMAGE.
package gov.nasa.pds.docsite.cli;

import gov.nasa.pds.docsite.config.ConfigLoader;
import gov.nasa.pds.docsite.config.SiteConfig;
import gov.nasa.pds.docsite.core.SiteException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import picocli.CommandLine.Option;

/** Options shared by {@code validate} and {@code generate}. */
final class InputOptions {

  @Option(
      names = {"-i", "--input"},
      description = "DocBook 5 XML file (overrides config).")
  Path input;

  @Option(
      names = {"-c", "--config"},
      description = "YAML configuration file.")
  Path config;

  @Option(
      names = {"-p", "--param"},
      paramLabel = "NAME=VALUE",
      description = "DocBook XSL parameter NAME=VALUE (repeatable; overrides config).")
  Map<String, String> params = new LinkedHashMap<>();

  @Option(
      names = {"--no-schema"},
      description = "Skip DocBook RELAX NG validation.")
  boolean noSchema;

  @Option(
      names = {"--strict"},
      description = "Treat warnings as errors.")
  boolean strict;

  @Option(
      names = {"-v", "--verbose"},
      description = "Print informational messages.")
  boolean verbose;

  /** Loads the config and applies command-line overrides. */
  SiteConfig toConfig() {
    SiteConfig cfg = config == null ? ConfigLoader.defaults() : ConfigLoader.load(config);
    if (input != null) {
      cfg.input = input;
    }
    for (Map.Entry<String, String> e : params.entrySet()) {
      if (!e.getKey().matches("[A-Za-z][A-Za-z0-9._-]*")) {
        throw new SiteException("Invalid parameter name: " + e.getKey());
      }
      cfg.docbookParams.put(e.getKey(), e.getValue());
    }
    if (noSchema) {
      cfg.validation.schema = false;
    }
    if (strict) {
      cfg.validation.failOnWarnings = true;
    }
    return cfg;
  }
}
