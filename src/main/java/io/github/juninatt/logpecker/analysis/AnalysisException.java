package io.github.juninatt.logpecker.analysis;

/** Thrown when a batch could not be analysed, for example because the service did not answer. */
public final class AnalysisException extends Exception {

  private static final long serialVersionUID = 1L;

  /** What the failed analysis consumed. */
  private final Usage usage;

  /**
   * Creates the exception for a failure that cost nothing.
   *
   * @param message what went wrong, in words the user can act on
   */
  public AnalysisException(String message) {
    this(message, Usage.NONE);
  }

  /**
   * Creates the exception for a failure that cost nothing, with the error behind it.
   *
   * @param message what went wrong, in words the user can act on
   * @param cause the underlying error
   */
  public AnalysisException(String message, Throwable cause) {
    this(message, Usage.NONE, cause);
  }

  /**
   * Creates the exception for an answer that was paid for but could not be used.
   *
   * @param message what went wrong, in words the user can act on
   * @param usage what the failed analysis consumed
   */
  public AnalysisException(String message, Usage usage) {
    super(message);
    this.usage = usage;
  }

  /**
   * Creates the exception for an answer that was paid for but could not be used, with the error
   * behind it.
   *
   * @param message what went wrong, in words the user can act on
   * @param usage what the failed analysis consumed
   * @param cause the underlying error
   */
  public AnalysisException(String message, Usage usage, Throwable cause) {
    super(message, cause);
    this.usage = usage;
  }

  /** Returns what the failed analysis consumed, which a cost limit has to count as well. */
  public Usage usage() {
    return usage;
  }
}
