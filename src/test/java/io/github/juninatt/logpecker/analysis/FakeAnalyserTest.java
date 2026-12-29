package io.github.juninatt.logpecker.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.juninatt.logpecker.batch.Batch;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class FakeAnalyserTest {

  private static final Batch BATCH_1 = new Batch(List.of("a"));
  private static final Batch BATCH_2 = new Batch(List.of("b"));
  private static final Batch BATCH_3 = new Batch(List.of("c"));

  @Test
  void answersInThePreparedOrderAndThenFindsNothing() throws AnalysisException {
    AnalysisResult result =
        new AnalysisResult(
            List.of(new Finding(Severity.HIGH, "Title", "Why", List.of("b"))),
            new Usage(100, 20, new BigDecimal("0.05")));
    FakeAnalyser analyser = new FakeAnalyser().thenFail("No answer").thenReturn(result);

    AnalysisException failure =
        assertThrows(AnalysisException.class, () -> analyser.analyse(BATCH_1));
    assertEquals("No answer", failure.getMessage());
    assertEquals(result, analyser.analyse(BATCH_2));
    assertEquals(List.of(), analyser.analyse(BATCH_3).findings());
    assertEquals(List.of(BATCH_1, BATCH_2, BATCH_3), analyser.batches());
  }
}
