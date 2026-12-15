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
package gov.nasa.pds.docsite.core;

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
