package io.github.juninatt.logpecker.analysis.anthropic;

import io.github.juninatt.logpecker.analysis.Usage;
import java.math.BigDecimal;

/**
 * The prices of a model. Some models charge more for every token of a request once its prompt is
 * long, so there can be two sets of prices.
 *
 * @param standard the prices for prompts of up to {@code longPromptAbove} tokens
 * @param longPrompt the prices for longer prompts
 * @param longPromptAbove the longest prompt, in tokens, that still gets the standard prices
 */
public record Pricing(TokenPrices standard, TokenPrices longPrompt, long longPromptAbove) {

  /** Rejects a negative limit. */
  public Pricing {
    if (longPromptAbove < 0) {
      throw new IllegalArgumentException("The prompt limit cannot be negative");
    }
  }

  /** Returns pricing that is the same for prompts of any length. */
  public static Pricing flat(TokenPrices prices) {
    return new Pricing(prices, prices, Long.MAX_VALUE);
  }

  /**
   * Adds up a request.
   *
   * @param input tokens sent that were neither written to nor read from the cache
   * @param cacheWrite tokens written to the cache
   * @param cacheRead tokens read from the cache
   * @param output tokens received
   */
  Usage usageOf(long input, long cacheWrite, long cacheRead, long output) {
    long prompt = input + cacheWrite + cacheRead;
    TokenPrices prices = prompt > longPromptAbove ? longPrompt : standard;
    BigDecimal cost =
        cost(input, prices.input())
            .add(cost(cacheWrite, prices.cacheWrite()))
            .add(cost(cacheRead, prices.cacheRead()))
            .add(cost(output, prices.output()));
    return new Usage(prompt, output, cost);
  }

  /** Multiplies without rounding, so that many small costs still add up correctly. */
  private static BigDecimal cost(long tokens, BigDecimal pricePerMillion) {
    return BigDecimal.valueOf(tokens).multiply(pricePerMillion).movePointLeft(6);
  }
}
