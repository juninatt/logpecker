package io.github.juninatt.logpecker.analysis.anthropic;

/**
 * Which model analyses the log, how hard it works and what it costs.
 *
 * @param model the model ID
 * @param effort how much work the model puts into an answer
 * @param maxOutputTokens the longest answer allowed, including the model's thinking
 * @param pricing what the model charges
 */
public record Profile(String model, Effort effort, int maxOutputTokens, Pricing pricing) {

  /** Longer answers may take so long that the connection is dropped before they arrive. */
  public static final int MAX_OUTPUT_TOKENS = 16_000;

  /** Rejects a missing model and an answer length that is out of range. */
  public Profile {
    if (model.isBlank()) {
      throw new IllegalArgumentException("A profile needs a model");
    }
    if (maxOutputTokens < 1 || maxOutputTokens > MAX_OUTPUT_TOKENS) {
      throw new IllegalArgumentException(
          "The longest answer must be between 1 and " + MAX_OUTPUT_TOKENS + " tokens");
    }
  }
}
