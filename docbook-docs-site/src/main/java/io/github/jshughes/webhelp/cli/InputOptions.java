package io.github.jshughes.webhelp.cli;

import io.github.jshughes.webhelp.config.ConfigLoader;
import io.github.jshughes.webhelp.config.WebHelpConfig;
import io.github.jshughes.webhelp.core.WebHelpException;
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
  WebHelpConfig toConfig() {
    WebHelpConfig cfg = config == null ? ConfigLoader.defaults() : ConfigLoader.load(config);
    if (input != null) {
      cfg.input = input;
    }
    for (Map.Entry<String, String> e : params.entrySet()) {
      if (!e.getKey().matches("[A-Za-z][A-Za-z0-9._-]*")) {
        throw new WebHelpException("Invalid parameter name: " + e.getKey());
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
