package io.github.juninatt.logpecker.analysis;

/**
 * How much a finding matters, from least to most. Not the same as the log level: an INFO line can
 * be behind a finding of high severity.
 */
public enum Severity {
  /** Unusual, but probably harmless. */
  LOW,
  /** Worth looking into. */
  MEDIUM,
  /** Needs attention now. */
  HIGH
}
