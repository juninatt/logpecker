package io.github.juninatt.logpecker.analysis;

import io.github.juninatt.logpecker.batch.Batch;
import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

/**
 * An analyser for tests, without network or cost. It remembers the batches it is given and answers
 * with what the test has prepared, in order. Without a prepared answer it finds nothing, for free.
 */
public final class FakeAnalyser implements Analyser {

  private static final AnalysisResult NOTHING_FOUND =
      new AnalysisResult(List.of(), new Usage(0, 0, BigDecimal.ZERO));

  private final Queue<Analyser> answers = new ArrayDeque<>();
  private final List<Batch> batches = new ArrayList<>();

  /** Prepares a result for the next batch that has no answer yet. */
  public FakeAnalyser thenReturn(AnalysisResult result) {
    answers.add(batch -> result);
    return this;
  }

  /** Prepares a failure for the next batch that has no answer yet. */
  public FakeAnalyser thenFail(String message) {
    answers.add(batch -> {
      throw new AnalysisException(message);
    });
    return this;
  }

  /** Returns the batches received so far, also those answered with a failure. */
  public List<Batch> batches() {
    return List.copyOf(batches);
  }

  @Override
  public AnalysisResult analyse(Batch batch) throws AnalysisException {
    batches.add(batch);
    Analyser answer = answers.poll();
    return answer == null ? NOTHING_FOUND : answer.analyse(batch);
  }
}
