package io.github.juninatt.logpecker.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BatchTest {

  @Test
  void isNotAffectedByLaterChangesToTheList() {
    List<String> lines = new ArrayList<>(List.of("a"));
    Batch batch = new Batch(lines);
    lines.add("b");
    assertEquals(List.of("a"), batch.lines());
  }

  @Test
  void cannotBeEmpty() {
    assertThrows(IllegalArgumentException.class, () -> new Batch(List.of()));
  }
}
