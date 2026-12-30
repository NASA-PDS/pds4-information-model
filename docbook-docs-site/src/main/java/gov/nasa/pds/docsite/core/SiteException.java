package gov.nasa.pds.docsite.core;

/** Fatal error that stops validation or generation. */
public class SiteException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  public SiteException(String message) {
    super(message);
  }

  public SiteException(String message, Throwable cause) {
    super(message, cause);
  }
}
