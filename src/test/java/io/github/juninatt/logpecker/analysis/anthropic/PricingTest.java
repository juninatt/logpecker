package io.github.juninatt.logpecker.analysis.anthropic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.juninatt.logpecker.analysis.Usage;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PricingTest {

  private static final TokenPrices STANDARD = prices("0.10", "0.125", "0.01", "0.50");
  private static final TokenPrices LONG = prices("0.50", "0.625", "0.05", "2.50");
  private static final Pricing TIERED = new Pricing(STANDARD, LONG, 100_000);

  @Test
  void chargesEachKindOfTokenItsOwnPrice() {
    Usage usage = Pricing.flat(STANDARD).usageOf(1_000_000, 2_000_000, 3_000_000, 4_000_000);
    assertEquals(6_000_000, usage.inputTokens());
    assertEquals(4_000_000, usage.outputTokens());
    assertCost("2.38", usage); // 0.10 + 0.25 + 0.03 + 2.00
  }

  @Test
  void keepsAmountsFarBelowACent() {
    assertCost("0.0000001", Pricing.flat(STANDARD).usageOf(1, 0, 0, 0));
  }

  @Test
  void aLongPromptRaisesThePriceOfTheWholeRequest() {
    assertCost("0.0105", TIERED.usageOf(100_000, 0, 0, 1_000));
    assertCost("0.0525005", TIERED.usageOf(100_001, 0, 0, 1_000));
  }

  @Test
  void cachedTokensCountTowardsThePromptLength() {
    assertCost("0.03", TIERED.usageOf(50_000, 0, 100_000, 0));
    assertCost("0.01125", TIERED.usageOf(50_000, 50_000, 0, 0));
  }

  @Test
  void rejectsNegativeNumbers() {
    assertThrows(IllegalArgumentException.class, () -> prices("1", "1", "-0.01", "1"));
    assertThrows(IllegalArgumentException.class, () -> new Pricing(STANDARD, LONG, -1));
  }

  private static TokenPrices prices(String input, String write, String read, String output) {
    return new TokenPrices(
        new BigDecimal(input), new BigDecimal(write), new BigDecimal(read), new BigDecimal(output));
  }

  private static void assertCost(String expected, Usage usage) {
    assertEquals(0, new BigDecimal(expected).compareTo(usage.costUsd()), usage::toString);
  }
}
