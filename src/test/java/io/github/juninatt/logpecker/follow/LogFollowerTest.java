package io.github.juninatt.logpecker.follow;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LogFollowerTest {

  @TempDir private Path directory;
  private Path log;

  @BeforeEach
  void setUp() {
    log = directory.resolve("app.log");
  }

  @Nested
  class Starting {

    @Test
    void fromEndReturnsOnlyWhatIsWrittenAfterwards() throws IOException {
      append("old\n");
      try (LogFollower follower = LogFollower.fromEnd(log)) {
        assertEquals(List.of(), follower.poll());
        append("new 1\nnew 2\n");
        assertEquals(List.of("new 1", "new 2"), follower.poll());
        assertEquals(List.of(), follower.poll());
      }
    }

    @Test
    void fromStartReturnsWhatIsAlreadyInTheFile() throws IOException {
      append("old\n");
      try (LogFollower follower = LogFollower.fromStart(log)) {
        append("new\n");
        assertEquals(List.of("old", "new"), follower.poll());
      }
    }

    @Test
    void waitsForAFileThatDoesNotExistYetAndReadsItFromItsBeginning() throws IOException {
      try (LogFollower follower = LogFollower.fromEnd(log)) {
        assertEquals(List.of(), follower.poll());
        append("first\n");
        assertEquals(List.of("first"), follower.poll());
      }
    }

    @Test
    void canBeClosedBeforeTheFileExists() {
      LogFollower follower = LogFollower.fromStart(log);
      assertDoesNotThrow(follower::close);
    }

    @Test
    void reportsAPathThatCannotBeRead() {
      assertThrows(
          IOException.class,
          () -> {
            try (LogFollower follower = LogFollower.fromStart(directory)) {
              follower.poll();
            }
          });
    }
  }

  @Nested
  class Lines {

    @Test
    void holdsBackALineUntilItIsComplete() throws IOException {
      append("");
      try (LogFollower follower = LogFollower.fromEnd(log)) {
        append("done\nhalf");
        assertEquals(List.of("done"), follower.poll());
        assertEquals(List.of(), follower.poll());
        append(" and half\n");
        assertEquals(List.of("half and half"), follower.poll());
      }
    }

    @Test
    void keepsACharacterThatIsWrittenInTwoParts() throws IOException {
      byte[] bytes = "på\n".getBytes(StandardCharsets.UTF_8);
      try (LogFollower follower = LogFollower.fromStart(log)) {
        append(Arrays.copyOfRange(bytes, 0, 2));
        assertEquals(List.of(), follower.poll());
        append(Arrays.copyOfRange(bytes, 2, bytes.length));
        assertEquals(List.of("på"), follower.poll());
      }
    }

    @Test
    void removesOnlyTheLineEnding() throws IOException {
      append("  indented \r\n\n\tat Foo.bar\r\n");
      try (LogFollower follower = LogFollower.fromStart(log)) {
        assertEquals(List.of("  indented ", "", "\tat Foo.bar"), follower.poll());
      }
    }

    @Test
    void catchesUpOnALargeFileInSeveralPollsWithoutLosingLines() throws IOException {
      List<String> expected = numberedLines("line", 400_000);
      append(String.join("\n", expected) + "\n");
      try (LogFollower follower = LogFollower.fromStart(log)) {
        List<String> first = follower.poll();
        assertTrue(first.size() < expected.size(), "one poll should not read everything");
        List<String> all = new ArrayList<>(first);
        all.addAll(pollUntilQuiet(follower));
        assertEquals(expected, all);
      }
    }
  }

  @Nested
  class Rotation {

    @Test
    void readsTheRestOfTheOldFileBeforeTheNewOne() throws IOException {
      append("a\n");
      try (LogFollower follower = LogFollower.fromEnd(log)) {
        append("b\n");
        rotate();
        append("c\n");
        assertEquals(List.of("b", "c"), follower.poll());
        append("d\n");
        assertEquals(List.of("d"), follower.poll());
      }
    }

    @Test
    void keepsReadingTheOldFileUntilTheNewOneExists() throws IOException {
      append("a\n");
      try (LogFollower follower = LogFollower.fromEnd(log)) {
        append("b\n");
        rotate();
        assertEquals(List.of("b"), follower.poll());
        assertEquals(List.of(), follower.poll());
        append("c\n");
        assertEquals(List.of("c"), follower.poll());
      }
    }

    @Test
    void returnsAnUnfinishedLineWhenTheFileIsReplaced() throws IOException {
      try (LogFollower follower = LogFollower.fromStart(log)) {
        append("cut off");
        assertEquals(List.of(), follower.poll());
        rotate();
        append("new\n");
        assertEquals(List.of("cut off", "new"), follower.poll());
      }
    }

    @Test
    void noticesANewFileThatIsLongerThanTheOldOne() throws IOException {
      append("a\n");
      try (LogFollower follower = LogFollower.fromEnd(log)) {
        rotate();
        append("first\nsecond\nthird\n");
        assertEquals(List.of("first", "second", "third"), follower.poll());
      }
    }

    @Test
    void noticesANewFileOfTheSameLength() throws IOException {
      append("one\n");
      try (LogFollower follower = LogFollower.fromEnd(log)) {
        rotate();
        append("two\n");
        assertEquals(List.of("two"), follower.poll());
      }
    }

    @Test
    void noticesANewFileThatBeginsWithTheSameBanner() throws IOException {
      String banner = "=".repeat(2000) + "\n";
      append(banner + "old\n");
      try (LogFollower follower = LogFollower.fromEnd(log)) {
        rotate();
        append(banner + "new and longer\n");
        assertEquals(List.of(banner.strip(), "new and longer"), follower.poll());
      }
    }

    @Test
    void finishesALargeOldFileBeforeTheNewOne() throws IOException {
      List<String> expected = new ArrayList<>(numberedLines("old", 400_000));
      append(String.join("\n", expected) + "\n");
      try (LogFollower follower = LogFollower.fromStart(log)) {
        List<String> all = new ArrayList<>(follower.poll());
        rotate();
        append("new\n");
        expected.add("new");
        all.addAll(pollUntilQuiet(follower));
        assertEquals(expected, all);
      }
    }

    @Test
    void followsAFileThatIsDeletedAndCreatedAgain() throws IOException {
      append("a\n");
      try (LogFollower follower = LogFollower.fromEnd(log)) {
        Files.delete(log);
        assertEquals(List.of(), follower.poll());
        append("b\n");
        assertEquals(List.of("b"), follower.poll());
      }
    }
  }

  @Nested
  class Truncation {

    @Test
    void startsOverWhenTheFileIsEmptied() throws IOException {
      append("a\nb\n");
      try (LogFollower follower = LogFollower.fromEnd(log)) {
        overwrite("");
        assertEquals(List.of(), follower.poll());
        append("c\n");
        assertEquals(List.of("c"), follower.poll());
      }
    }

    @Test
    void startsOverWhenTheFileIsEmptiedAndHasAlreadyGrownPastTheOldLength() throws IOException {
      append("a\n");
      try (LogFollower follower = LogFollower.fromEnd(log)) {
        overwrite("first\nsecond\n");
        assertEquals(List.of("first", "second"), follower.poll());
        assertEquals(List.of(), follower.poll());
      }
    }
  }

  private void append(String text) throws IOException {
    append(text.getBytes(StandardCharsets.UTF_8));
  }

  private void append(byte[] bytes) throws IOException {
    Files.write(log, bytes, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
  }

  /** Replaces the content of the same file, as log rotation by copying and truncating does. */
  private void overwrite(String text) throws IOException {
    Files.writeString(log, text, StandardOpenOption.TRUNCATE_EXISTING);
  }

  /** Renames the file, as Logback and Python's rotating handlers do. */
  private void rotate() throws IOException {
    Files.move(log, directory.resolve("app.1.log"));
  }

  private static List<String> numberedLines(String prefix, int count) {
    return IntStream.range(0, count).mapToObj(i -> prefix + " number " + i).toList();
  }

  private static List<String> pollUntilQuiet(LogFollower follower) throws IOException {
    List<String> all = new ArrayList<>();
    List<String> lines = follower.poll();
    while (!lines.isEmpty()) {
      all.addAll(lines);
      lines = follower.poll();
    }
    return all;
  }
}
