package io.github.jshughes.webhelp.core;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Collects messages produced while validating and generating. Every stage reports into one
 * instance so the CLI can print a single, ordered report and choose an exit code.
 */
public final class Diagnostics {

  /** Message severity. */
  public enum Severity {
    INFO,
    WARNING,
    ERROR
  }

  /** A single diagnostic message. {@code location} may be null. */
  public record Message(Severity severity, String code, String text, String location) {
    @Override
    public String toString() {
      String loc = location == null ? "" : " [" + location + "]";
      return severity.name().toLowerCase(Locale.ROOT) + " " + code + ": " + text + loc;
    }
  }

  private final List<Message> messages = Collections.synchronizedList(new ArrayList<>());

  public void info(String code, String text) {
    add(Severity.INFO, code, text, null);
  }

  public void warn(String code, String text, String location) {
    add(Severity.WARNING, code, text, location);
  }

  public void error(String code, String text, String location) {
    add(Severity.ERROR, code, text, location);
  }

  public void add(Severity severity, String code, String text, String location) {
    messages.add(new Message(severity, code, text, location));
  }

  public List<Message> messages() {
    synchronized (messages) {
      return List.copyOf(messages);
    }
  }

  public long count(Severity severity) {
    return messages().stream().filter(m -> m.severity() == severity).count();
  }

  public boolean hasErrors() {
    return count(Severity.ERROR) > 0;
  }

  /** Prints warnings and errors (and info when verbose) to the given stream. */
  public void print(PrintStream out, boolean verbose) {
    for (Message m : messages()) {
      if (verbose || m.severity() != Severity.INFO) {
        out.println(m);
      }
    }
  }
}
