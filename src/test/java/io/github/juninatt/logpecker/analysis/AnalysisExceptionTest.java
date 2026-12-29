package io.github.juninatt.logpecker.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class AnalysisExceptionTest {

  @Test
  void aFailureIsFreeUnlessToldOtherwise() {
    assertEquals(Usage.NONE, new AnalysisException("Failed").usage());
    assertEquals(Usage.NONE, new AnalysisException("Failed", new RuntimeException()).usage());
  }

  @Test
  void tellsWhatAnUnusableAnswerCost() {
    Usage usage = new Usage(10, 5, new BigDecimal("0.01"));
    RuntimeException cause = new RuntimeException();
    AnalysisException error = new AnalysisException("Failed", usage, cause);
    assertEquals(usage, error.usage());
    assertSame(cause, error.getCause());
    assertEquals(usage, new AnalysisException("Failed", usage).usage());
  }
}
