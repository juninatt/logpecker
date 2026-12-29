package io.github.juninatt.logpecker.analysis;

import java.util.List;

/**
 * Something in the log that looked odd.
 *
 * @param severity how much it matters
 * @param title what looked odd, in one short sentence
 * @param explanation why it looked odd
 * @param lines the log lines it is about, copied unchanged from the batch; empty if it is about
 *     something that is missing from the log
 */
public record Finding(Severity severity, String title, String explanation, List<String> lines) {

  /** Copies the lines, so that the finding cannot change afterwards. */
  public Finding {
    if (title.isBlank()) {
      throw new IllegalArgumentException("A finding needs a title");
    }
    lines = List.copyOf(lines);
  }
}
