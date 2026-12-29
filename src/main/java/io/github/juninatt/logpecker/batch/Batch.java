package io.github.juninatt.logpecker.batch;

import java.util.List;

/**
 * Log lines that are analysed together.
 *
 * @param lines the lines, unchanged and in the order they were written; never empty
 */
public record Batch(List<String> lines) {

  /** Copies the lines, so that the batch cannot change afterwards. */
  public Batch {
    if (lines.isEmpty()) {
      throw new IllegalArgumentException("A batch needs at least one line");
    }
    lines = List.copyOf(lines);
  }
}
