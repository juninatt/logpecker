package io.github.juninatt.logpecker.analysis;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AnalysisResultTest {

  private static final Usage FREE = new Usage(0, 0, BigDecimal.ZERO);

  @Test
  void isNotAffectedByLaterChangesToTheLists() {
    List<String> lines = new ArrayList<>(List.of("a"));
    Finding finding = new Finding(Severity.LOW, "Title", "Why", lines);
    List<Finding> findings = new ArrayList<>(List.of(finding));
    AnalysisResult result = new AnalysisResult(findings, FREE);
    lines.add("b");
    findings.clear();
    assertEquals(
        List.of(new Finding(Severity.LOW, "Title", "Why", List.of("a"))), result.findings());
  }

  @Test
  void aFindingNeedsATitleButNotLines() {
    assertDoesNotThrow(() -> new Finding(Severity.HIGH, "Heartbeat stopped", "", List.of()));
    assertThrows(
        IllegalArgumentException.class, () -> new Finding(Severity.HIGH, " ", "Why", List.of()));
  }

  @Test
  void usageCannotBeNegative() {
    BigDecimal cent = new BigDecimal("0.01");
    assertThrows(IllegalArgumentException.class, () -> new Usage(-1, 0, cent));
    assertThrows(IllegalArgumentException.class, () -> new Usage(0, -1, cent));
    assertThrows(IllegalArgumentException.class, () -> new Usage(0, 0, cent.negate()));
  }
}
