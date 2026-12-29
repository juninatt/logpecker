package io.github.juninatt.logpecker.analysis;

import java.util.List;

/**
 * The outcome of analysing one batch.
 *
 * @param findings what looked odd, empty if nothing did
 * @param usage what the analysis consumed, also when nothing was found
 */
public record AnalysisResult(List<Finding> findings, Usage usage) {

  /** Copies the findings, so that the result cannot change afterwards. */
  public AnalysisResult {
    findings = List.copyOf(findings);
  }
}
