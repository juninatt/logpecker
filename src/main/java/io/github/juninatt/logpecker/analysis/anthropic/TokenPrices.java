package io.github.juninatt.logpecker.analysis.anthropic;

import java.math.BigDecimal;
import java.util.stream.Stream;

/**
 * What a model charges, in US dollars per million tokens.
 *
 * @param input tokens sent that were neither written to nor read from the cache
 * @param cacheWrite tokens written to the five-minute cache
 * @param cacheRead tokens read from the cache
 * @param output tokens received, including the model's thinking
 */
public record TokenPrices(
    BigDecimal input, BigDecimal cacheWrite, BigDecimal cacheRead, BigDecimal output) {

  /** Rejects negative prices, which would make a cost limit unreliable. */
  public TokenPrices {
    if (Stream.of(input, cacheWrite, cacheRead, output).anyMatch(price -> price.signum() < 0)) {
      throw new IllegalArgumentException("A price cannot be negative");
    }
  }
}
