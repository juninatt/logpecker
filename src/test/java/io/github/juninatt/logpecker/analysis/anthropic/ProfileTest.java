package io.github.juninatt.logpecker.analysis.anthropic;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProfileTest {

  @Test
  void acceptsAnswersUpToTheLimit() {
    assertDoesNotThrow(() -> profile("some-model", 1));
    assertDoesNotThrow(() -> profile("some-model", Profile.MAX_OUTPUT_TOKENS));
  }

  @Test
  void rejectsAMissingModelAndAnswersOutOfRange() {
    assertThrows(IllegalArgumentException.class, () -> profile(" ", 1_000));
    assertThrows(IllegalArgumentException.class, () -> profile("some-model", 0));
    assertThrows(
        IllegalArgumentException.class, () -> profile("some-model", Profile.MAX_OUTPUT_TOKENS + 1));
  }

  private static Profile profile(String model, int maxOutputTokens) {
    BigDecimal one = BigDecimal.ONE;
    Pricing pricing = Pricing.flat(new TokenPrices(one, one, one, one));
    return new Profile(model, Effort.LOW, maxOutputTokens, pricing);
  }
}
