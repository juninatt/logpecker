package io.github.juninatt.logpecker.analysis;

import java.math.BigDecimal;

/**
 * What an analysis consumed.
 *
 * @param inputTokens all tokens sent, including any that were read from a cache
 * @param outputTokens all tokens received
 * @param costUsd the total cost in US dollars
 */
public record Usage(long inputTokens, long outputTokens, BigDecimal costUsd) {

  /** Rejects negative amounts, which would make a cost limit unreliable. */
  public Usage {
    if (inputTokens < 0 || outputTokens < 0 || costUsd.signum() < 0) {
      throw new IllegalArgumentException("Usage cannot be negative");
    }
  }
}
