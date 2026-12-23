package io.github.juninatt.logpecker.follow;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Reads the lines that are added to a log file, also when the file is rotated or emptied.
 *
 * <p>Each call to {@link #poll()} returns the lines written since the previous call and never
 * waits, so the caller decides how often to look. Lines are returned unchanged and in order, read
 * as UTF-8 and without their line ending. A line is held back until its line ending is written.
 *
 * <p>If the file is rotated more than once between two polls, only the first and the last of those
 * files are read.
 *
 * <p>Not safe for use by several threads.
 */
public final class LogFollower implements Closeable {

  /** How much of the start of the file is remembered to recognise it. */
  private static final int HEAD_SIZE = 1024;

  private static final int BUFFER_SIZE = 64 * 1024;

  /** Keeps memory use bounded when there is a lot to catch up on. */
  private static final long MAX_BYTES_PER_POLL = 4L * 1024 * 1024;

  private final Path file;
  private final ByteArrayOutputStream unfinishedLine = new ByteArrayOutputStream();

  /** The file being read, or null until it exists. */
  private FileChannel current;

  private long position;
  private byte[] head = {};

  private LogFollower(Path file) {
    this.file = file;
  }

  /**
   * Follows a log file from its beginning.
   *
   * @param file the log file, which does not have to exist yet
   * @return a follower that first returns the lines already in the file
   */
  public static LogFollower fromStart(Path file) {
    return new LogFollower(file);
  }

  /**
   * Follows a log file from its current end.
   *
   * @param file the log file; if it does not exist yet, it is read from its beginning once it does
   * @return a follower that only returns what is written from now on
   * @throws IOException if the file exists but cannot be read
   */
  public static LogFollower fromEnd(Path file) throws IOException {
    LogFollower follower = new LogFollower(file);
    follower.skipToEnd();
    return follower;
  }

  /**
   * Returns the lines completed since the previous call.
   *
   * @return the new lines in order, empty if there are none or if the file does not exist
   * @throws IOException if the file cannot be read
   */
  @SuppressWarnings("ReferenceEquality") // The same channel object must not be closed here.
  public List<String> poll() throws IOException {
    List<String> lines = new ArrayList<>();
    FileChannel latest = openIfPresent();
    try {
      if (current == null) {
        current = latest;
      }
      if (current != null) {
        // Checked before reading, so that everything written before a rotation is still read.
        boolean replaced = latest != null && isReplacedBy(latest);
        boolean finished = !isRecognised(current) || readNewLines(lines);
        if (replaced && finished) {
          startOver(latest, lines);
        }
      }
    } finally {
      if (latest != null && latest != current) {
        latest.close();
      }
    }
    return lines;
  }

  @Override
  public void close() throws IOException {
    if (current != null) {
      current.close();
    }
  }

  private void skipToEnd() throws IOException {
    current = openIfPresent();
    if (current != null) {
      position = current.size();
      rememberHead();
    }
  }

  /**
   * Opens the file at the followed path. A FileChannel, unlike a FileInputStream, lets the logging
   * application rename and delete the file on Windows while it is open here.
   */
  private FileChannel openIfPresent() throws IOException {
    try {
      return FileChannel.open(file, StandardOpenOption.READ);
    } catch (NoSuchFileException e) {
      return null;
    }
  }

  /**
   * Tells whether the path now leads to other content than what is being read. File identity is not
   * available on Windows, so this compares sizes and content instead.
   */
  private boolean isReplacedBy(FileChannel latest) throws IOException {
    // The order matters: the same file can only have grown between the two calls.
    long latestSize = latest.size();
    return current.size() < latestSize || !isRecognised(latest);
  }

  /** Tells whether a file still begins with, and is as long as, what has been read so far. */
  private boolean isRecognised(FileChannel channel) throws IOException {
    return channel.size() >= position && Arrays.equals(head, readHead(channel, head.length));
  }

  private void startOver(FileChannel latest, List<String> lines) throws IOException {
    if (unfinishedLine.size() > 0) {
      finishLine(lines);
    }
    current.close();
    current = latest;
    position = 0;
    head = new byte[0];
    readNewLines(lines);
  }

  /** Reads towards the end of the current file and returns whether the end was reached. */
  private boolean readNewLines(List<String> lines) throws IOException {
    ByteBuffer buffer = ByteBuffer.allocate(BUFFER_SIZE);
    long limit = position + MAX_BYTES_PER_POLL;
    boolean atEnd = false;
    while (!atEnd && position < limit) {
      int count = current.read(buffer.clear(), position);
      if (count > 0) {
        position += count;
        splitLines(buffer.array(), count, lines);
      } else {
        atEnd = true;
      }
    }
    rememberHead();
    return atEnd;
  }

  private void splitLines(byte[] bytes, int count, List<String> lines) {
    int start = 0;
    for (int i = 0; i < count; i++) {
      if (bytes[i] == '\n') {
        unfinishedLine.write(bytes, start, i - start);
        finishLine(lines);
        start = i + 1;
      }
    }
    unfinishedLine.write(bytes, start, count - start);
  }

  private void finishLine(List<String> lines) {
    // Decoded as a whole line, so a character split between two reads is not damaged.
    String line = unfinishedLine.toString(StandardCharsets.UTF_8);
    unfinishedLine.reset();
    lines.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
  }

  private void rememberHead() throws IOException {
    if (head.length < HEAD_SIZE) {
      head = readHead(current, (int) Math.min(HEAD_SIZE, position));
    }
  }

  private static byte[] readHead(FileChannel channel, int length) throws IOException {
    ByteBuffer buffer = ByteBuffer.allocate(length);
    while (buffer.hasRemaining() && channel.read(buffer, buffer.position()) > 0) {
      // Keep reading until the buffer is full or the file ends.
    }
    return Arrays.copyOf(buffer.array(), buffer.position());
  }
}
