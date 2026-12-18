/*
 * Copyright 2026 the original author or authors.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *      https://www.apache.org/licenses/LICENSE-2.0
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */

package org.spockframework.runtime;

import org.spockframework.util.Assert;
import org.spockframework.util.Checks;
import org.spockframework.util.ExceptionUtil;
import org.spockframework.util.IThrowableFunction;
import org.spockframework.util.Nullable;
import spock.lang.IReporter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

import org.junit.platform.commons.JUnitException;
import org.junit.platform.engine.EngineExecutionListener;
import org.junit.platform.engine.TestDescriptor;
import org.junit.platform.engine.reporting.FileEntry;
import org.junit.platform.engine.reporting.ReportEntry;

/**
 * Forwards report entries to the JUnit Platform for a single {@link TestDescriptor}.
 * <p>
 * The JUnit Platform only accepts entries between {@code executionStarted} and {@code executionFinished}
 * of a descriptor, so entries published before the node started are buffered,
 * and entries published after it finished are rejected.
 */
class PlatformReporter implements IReporter {
  private enum State { PENDING, STARTED, FINISHED }

  private final EngineExecutionListener listener;
  private final TestDescriptor descriptor;
  private final IThrowableFunction<TestDescriptor, Path, IOException> outputDirectoryCreator;
  private final List<Runnable> pending = new ArrayList<>();
  private State state = State.PENDING;

  PlatformReporter(EngineExecutionListener listener, TestDescriptor descriptor,
                   IThrowableFunction<TestDescriptor, Path, IOException> outputDirectoryCreator) {
    this.listener = Assert.notNull(listener);
    this.descriptor = Assert.notNull(descriptor);
    this.outputDirectoryCreator = Assert.notNull(outputDirectoryCreator);
  }

  synchronized void started() {
    if (state != State.PENDING) return;
    state = State.STARTED;
    flushPending();
  }

  /**
   * Must only be called after {@code executionStarted} was reported for the descriptor.
   * This is the case for {@code Node.nodeFinished}, even if {@code Node.around} was never called
   * because {@code Node.prepare} failed.
   */
  synchronized void finished() {
    // the node has started, so entries published while flushing are sent directly instead of modifying the pending list
    state = State.STARTED;
    try {
      flushPending();
    } finally {
      state = State.FINISHED;
    }
  }

  @Override
  public void publish(Map<String, String> entries) {
    checkEntries(entries);
    ReportEntry entry = ReportEntry.from(entries);
    emit(() -> listener.reportingEntryPublished(descriptor, entry));
  }

  @Override
  public void publishFile(Path file, @Nullable String mediaType) {
    checkRegularFile(file);
    publishFile(file.getFileName().toString(), mediaType, target -> Files.copy(file, target, REPLACE_EXISTING));
  }

  @Override
  public void publishDirectory(Path directory) {
    checkDirectory(directory);
    publishDirectory(directory.getFileName().toString(), target -> copyDirectory(directory, target));
  }

  @Override
  public void publishFile(String name, @Nullable String mediaType, IReporter.ContentWriter writer) {
    Checks.notNull(writer, () -> "Writer must not be null");
    Path file = resolveInOutputDirectory(name);
    write(writer, file);
    checkRegularFile(file);
    publishFileEntry(FileEntry.from(file, mediaType));
  }

  @Override
  public void publishDirectory(String name, IReporter.ContentWriter writer) {
    Checks.notNull(writer, () -> "Writer must not be null");
    Path directory = resolveInOutputDirectory(name);
    try {
      // the directory may already exist, for example if it is published several times
      Files.createDirectories(directory);
    } catch (IOException e) {
      ExceptionUtil.sneakyThrow(e);
    }
    write(writer, directory);
    checkDirectory(directory);
    publishFileEntry(FileEntry.from(directory, null));
  }

  private void publishFileEntry(FileEntry entry) {
    emit(() -> listener.fileEntryPublished(descriptor, entry));
  }

  private static void checkRegularFile(Path file) {
    Checks.notNull(file, () -> "Published path must not be null");
    Checks.checkArgument(Files.isRegularFile(file), () -> "Published path must be a regular file: " + file);
  }

  private static void checkDirectory(Path directory) {
    Checks.notNull(directory, () -> "Published path must not be null");
    Checks.checkArgument(Files.isDirectory(directory), () -> "Published path must be a directory: " + directory);
  }

  private static void copyDirectory(Path source, Path target) throws IOException {
    try (Stream<Path> paths = Files.walk(source)) {
      for (Path path : (Iterable<Path>) paths::iterator) {
        Path destination = target.resolve(source.relativize(path).toString());
        if (Files.isDirectory(path)) {
          Files.createDirectories(destination);
        } else {
          Files.copy(path, destination, REPLACE_EXISTING);
        }
      }
    }
  }

  private Path resolveInOutputDirectory(String name) {
    checkSingleSegment(name);
    checkNotFinished();
    Path outputDirectory = null;
    try {
      outputDirectory = outputDirectoryCreator.apply(descriptor);
    } catch (JUnitException e) {
      // thrown if the launcher configured no output directory, or disabled it like the EngineTestKit
      throw new IllegalStateException("The test launcher provides no output directory: " + e.getMessage(), e);
    } catch (IOException e) {
      ExceptionUtil.sneakyThrow(e);
    }
    return outputDirectory.resolve(name);
  }

  /**
   * Validates the entries before {@link ReportEntry#from(Map)}, so callers get a Spock exception instead of a JUnit one.
   */
  private static void checkEntries(Map<String, String> entries) {
    Checks.checkArgument(entries != null && !entries.isEmpty(), () -> "Report entries must not be empty");
    entries.forEach((key, value) -> {
      Checks.checkArgument(!isBlank(key), () -> "Report entry keys must not be blank: " + entries);
      Checks.checkArgument(!isBlank(value), () -> "Report entry value for '" + key + "' must not be blank");
    });
  }

  private static boolean isBlank(@Nullable String value) {
    return value == null || value.trim().isEmpty();
  }

  private static void checkSingleSegment(String name) {
    Checks.notNull(name, () -> "Name must not be null");
    Path fileName = Paths.get(name).getFileName();
    Checks.checkArgument(!name.isEmpty() && fileName != null && fileName.toString().equals(name) && !".".equals(name) && !"..".equals(name),
      () -> "Name must be a single path segment: '" + name + "'");
  }

  private static void write(IReporter.ContentWriter writer, Path path) {
    try {
      writer.write(path);
    } catch (Throwable t) {
      ExceptionUtil.sneakyThrow(t);
    }
  }

  private synchronized void emit(Runnable event) {
    checkNotFinished();
    if (state == State.PENDING) {
      pending.add(event);
    } else {
      event.run();
    }
  }

  private synchronized void checkNotFinished() {
    Checks.checkState(state != State.FINISHED,
      () -> "Cannot publish report entries for '" + descriptor.getDisplayName() + "' after it has finished");
  }

  private void flushPending() {
    pending.forEach(Runnable::run);
    pending.clear();
  }
}
