package io.github.jshughes.webhelp;

/** The site could not be built; thrown by {@link DocsSite#generate()}. */
public class DocsSiteException extends Exception {
  private static final long serialVersionUID = 1L;

  public DocsSiteException(String message) {
    super(message);
  }

  public DocsSiteException(String message, Throwable cause) {
    super(message, cause);
  }
}
