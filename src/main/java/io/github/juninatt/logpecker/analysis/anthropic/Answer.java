package io.github.juninatt.logpecker.analysis.anthropic;

import io.github.juninatt.logpecker.analysis.Finding;
import io.github.juninatt.logpecker.analysis.Severity;
import io.github.juninatt.logpecker.batch.Batch;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * The answer the model is asked to give. The JSON schema sent to the API is made from this record.
 * The model refers to lines by number, so that it cannot change or make up log text.
 */
record Answer(List<Item> findings) {

  Answer {
    findings = List.copyOf(findings);
  }

  /** One finding. The lines are numbered from 1. */
  record Item(Severity severity, String title, String explanation, List<Integer> lineNumbers) {

    Item {
      Objects.requireNonNull(severity);
      Objects.requireNonNull(title);
      Objects.requireNonNull(explanation);
      lineNumbers = List.copyOf(lineNumbers);
    }

    /** Fetches the lines from the batch, in log order. Numbers that do not exist are ignored. */
    private Finding toFinding(Batch batch) {
      List<String> lines =
          lineNumbers.stream()
              .filter(number -> number >= 1 && number <= batch.lines().size())
              .distinct()
              .sorted()
              .map(number -> batch.lines().get(number - 1))
              .toList();
      return new Finding(severity, title.isBlank() ? "Untitled" : title, explanation, lines);
    }
  }

  /** Writes the batch the way the model reads it, with a number before each line. */
  static String numbered(Batch batch) {
    StringBuilder text = new StringBuilder();
    IntStream.range(0, batch.lines().size())
        .forEach(i -> text.append(i + 1).append(": ").append(batch.lines().get(i)).append('\n'));
    return text.toString();
  }

  List<Finding> toFindings(Batch batch) {
    return findings.stream().map(item -> item.toFinding(batch)).toList();
  }
}
