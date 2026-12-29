package io.github.juninatt.logpecker.analysis;

import io.github.juninatt.logpecker.batch.Batch;

/** Looks for anything odd in a batch of log lines. */
@FunctionalInterface
public interface Analyser {

  /**
   * Analyses one batch and waits for the answer.
   *
   * @param batch the lines to analyse
   * @return what was found, possibly nothing, and what the analysis cost
   * @throws AnalysisException if the batch could not be analysed
   */
  AnalysisResult analyse(Batch batch) throws AnalysisException;
}
