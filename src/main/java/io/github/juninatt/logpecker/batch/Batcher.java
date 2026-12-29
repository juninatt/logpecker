package io.github.juninatt.logpecker.batch;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.function.LongSupplier;

/**
 * Collects log lines into batches.
 *
 * <p>A batch is ready when its first line has waited for a set time, or earlier when enough lines
 * have arrived. No batch is made when there are no new lines. Every line ends up in exactly one
 * batch, in the order it was added.
 *
 * <p>Not safe for use by several threads.
 */
public final class Batcher {

  /** How long a line waits at most, unless set otherwise. */
  public static final Duration DEFAULT_MAX_WAIT = Duration.ofSeconds(30);

  /** How many lines a batch holds at most, unless set otherwise. */
  public static final int DEFAULT_MAX_LINES = 2_000;

  private final Queue<WaitingLine> waiting = new ArrayDeque<>();
  private final long maxWaitNanos;
  private final int maxLines;
  private final LongSupplier nanoClock;

  /**
   * Creates an empty batcher.
   *
   * @param maxWait how long a line waits at most before its batch is ready
   * @param maxLines how many lines a batch holds at most
   */
  public Batcher(Duration maxWait, int maxLines) {
    // Not the wall clock, which can be adjusted while lines are waiting.
    this(maxWait, maxLines, System::nanoTime);
  }

  Batcher(Duration maxWait, int maxLines, LongSupplier nanoClock) {
    if (!maxWait.isPositive()) {
      throw new IllegalArgumentException("maxWait must be positive: " + maxWait);
    }
    if (maxLines < 1) {
      throw new IllegalArgumentException("maxLines must be at least 1: " + maxLines);
    }
    this.maxWaitNanos = maxWait.toNanos();
    this.maxLines = maxLines;
    this.nanoClock = nanoClock;
  }

  /**
   * Adds lines that have just been read.
   *
   * @param lines the new lines in order, possibly none
   */
  public void add(List<String> lines) {
    long now = nanoClock.getAsLong();
    for (String line : lines) {
      waiting.add(new WaitingLine(line, now));
    }
  }

  /**
   * Takes the next batch that is ready. Call it until it returns nothing, since many lines added at
   * once can fill several batches.
   *
   * @return the batch, or empty if none is ready yet
   */
  public Optional<Batch> takeReady() {
    WaitingLine first = waiting.peek();
    if (first == null) {
      return Optional.empty();
    }
    boolean full = waiting.size() >= maxLines;
    boolean waitedLongEnough = nanoClock.getAsLong() - first.addedAt() >= maxWaitNanos;
    return full || waitedLongEnough ? takeRemaining() : Optional.empty();
  }

  /**
   * Takes the next batch without waiting for it to be ready, for use when no more lines will come.
   * Call it until it returns nothing.
   *
   * @return the batch, or empty if no lines are waiting
   */
  public Optional<Batch> takeRemaining() {
    List<String> lines = new ArrayList<>();
    while (lines.size() < maxLines && !waiting.isEmpty()) {
      lines.add(waiting.remove().text());
    }
    return lines.isEmpty() ? Optional.empty() : Optional.of(new Batch(lines));
  }

  private record WaitingLine(String text, long addedAt) {}
}
