package io.github.jshughes.webhelp.core;

/** Fatal error that stops validation or generation. */
public class WebHelpException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  public WebHelpException(String message) {
    super(message);
  }

  public WebHelpException(String message, Throwable cause) {
    super(message, cause);
  }
}
