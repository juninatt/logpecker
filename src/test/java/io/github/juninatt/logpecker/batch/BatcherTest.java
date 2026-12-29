package io.github.juninatt.logpecker.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class BatcherTest {

  private static final Duration JUST_UNDER_30_SECONDS = Duration.ofSeconds(30).minusNanos(1);

  // Starts just before the largest value, since System.nanoTime may overflow while lines wait.
  private long now = Long.MAX_VALUE - 1;

  private final Batcher batcher = new Batcher(Duration.ofSeconds(30), 3, () -> now);

  @Test
  void hasNothingToTakeWithoutLines() {
    batcher.add(List.of());
    pass(Duration.ofHours(1));
    assertEquals(Optional.empty(), batcher.takeReady());
    assertEquals(Optional.empty(), batcher.takeRemaining());
  }

  @Test
  void isReadyWhenTheFirstLineHasWaitedLongEnough() {
    batcher.add(List.of("a"));
    pass(JUST_UNDER_30_SECONDS);
    batcher.add(List.of("b"));
    assertEquals(Optional.empty(), batcher.takeReady());
    pass(Duration.ofNanos(1));
    assertEquals(batch("a", "b"), batcher.takeReady());
    assertEquals(Optional.empty(), batcher.takeReady());
  }

  @Test
  void measuresTheWaitFromTheFirstLineAfterAQuietPeriod() {
    pass(Duration.ofHours(1));
    batcher.add(List.of("a"));
    assertEquals(Optional.empty(), batcher.takeReady());
    pass(Duration.ofSeconds(30));
    assertEquals(batch("a"), batcher.takeReady());
  }

  @Test
  void isReadyAtOnceWhenFull() {
    batcher.add(List.of("a", "b"));
    assertEquals(Optional.empty(), batcher.takeReady());
    batcher.add(List.of("c"));
    assertEquals(batch("a", "b", "c"), batcher.takeReady());
  }

  @Test
  void splitsManyLinesIntoFullBatchesAndKeepsTheRestWaiting() {
    batcher.add(List.of("a", "b", "c", "d", "e", "f", "g"));
    assertEquals(batch("a", "b", "c"), batcher.takeReady());
    assertEquals(batch("d", "e", "f"), batcher.takeReady());
    assertEquals(Optional.empty(), batcher.takeReady());
    pass(Duration.ofSeconds(30));
    assertEquals(batch("g"), batcher.takeReady());
  }

  @Test
  void linesLeftBehindByAFullBatchKeepTheirOwnWaitingTime() {
    batcher.add(List.of("a", "b"));
    pass(Duration.ofSeconds(20));
    batcher.add(List.of("c", "d"));
    assertEquals(batch("a", "b", "c"), batcher.takeReady());
    pass(JUST_UNDER_30_SECONDS);
    assertEquals(Optional.empty(), batcher.takeReady());
    pass(Duration.ofNanos(1));
    assertEquals(batch("d"), batcher.takeReady());
  }

  @Test
  void takesTheRemainingLinesWithoutWaitingInBatchesThatAreNotTooLarge() {
    batcher.add(List.of("a", "b", "c", "d"));
    assertEquals(batch("a", "b", "c"), batcher.takeRemaining());
    assertEquals(batch("d"), batcher.takeRemaining());
    assertEquals(Optional.empty(), batcher.takeRemaining());
  }

  @Test
  void keepsEveryLineInOrder() {
    List<String> expected = IntStream.range(0, 10_000).mapToObj(i -> "line " + i).toList();
    List<String> taken = new ArrayList<>();
    for (int i = 0; i < expected.size(); i += 7) {
      batcher.add(expected.subList(i, Math.min(i + 7, expected.size())));
      batcher.takeReady().ifPresent(batch -> taken.addAll(batch.lines()));
    }
    Optional<Batch> rest = batcher.takeRemaining();
    while (rest.isPresent()) {
      taken.addAll(rest.get().lines());
      rest = batcher.takeRemaining();
    }
    assertEquals(expected, taken);
  }

  @Test
  void usesTheRealClockByDefault() {
    Batcher real = new Batcher(Batcher.DEFAULT_MAX_WAIT, Batcher.DEFAULT_MAX_LINES);
    real.add(List.of("a"));
    assertEquals(Optional.empty(), real.takeReady());
    assertEquals(batch("a"), real.takeRemaining());
  }

  @Test
  void rejectsLimitsThatWouldNeverOrAlwaysBeReached() {
    assertThrows(IllegalArgumentException.class, () -> new Batcher(Duration.ZERO, 1));
    assertThrows(IllegalArgumentException.class, () -> new Batcher(Duration.ofSeconds(-1), 1));
    assertThrows(IllegalArgumentException.class, () -> new Batcher(Duration.ofSeconds(1), 0));
  }

  private void pass(Duration time) {
    now += time.toNanos();
  }

  private static Optional<Batch> batch(String... lines) {
    return Optional.of(new Batch(List.of(lines)));
  }
}
