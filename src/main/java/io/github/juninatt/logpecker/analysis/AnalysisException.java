package io.github.juninatt.logpecker.analysis;

/** Thrown when a batch could not be analysed, for example because the service did not answer. */
public final class AnalysisException extends Exception {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message what went wrong, in words the user can act on
   */
  public AnalysisException(String message) {
    super(message);
  }

  /**
   * Creates the exception with the error behind it.
   *
   * @param message what went wrong, in words the user can act on
   * @param cause the underlying error
   */
  public AnalysisException(String message, Throwable cause) {
    super(message, cause);
  }
}
