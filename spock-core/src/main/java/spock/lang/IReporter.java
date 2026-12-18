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

package spock.lang;

import org.spockframework.runtime.extension.IMethodInvocation;
import org.spockframework.runtime.extension.ISpockExecution;
import org.spockframework.util.Beta;
import org.spockframework.util.Nullable;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;

/**
 * Publishes additional information about the currently running specification, feature, or iteration
 * to the test report, for example, to the JUnit Platform reporting infrastructure.
 * <p>
 * Specifications get a reporter injected with {@link Reporter @Reporter},
 * extensions get it from {@link IMethodInvocation#getReporter()} and {@link ISpockExecution#getReporter()}.
 * <p>
 * The entries are attached to the closest node that is visible in the test report:
 * <ul>
 *   <li>Global extensions report on the engine node via {@link ISpockExecution#getReporter()}.</li>
 *   <li>Specification interceptors, {@code setupSpec}, {@code cleanupSpec}, and {@code @Shared} field initializers
 *   report on the specification.</li>
 *   <li>Feature interceptors report on the feature.</li>
 *   <li>Iteration interceptors, field initializers, {@code setup}, {@code cleanup}, and the feature method
 *   report on the iteration if the feature is unrolled, otherwise on the feature.</li>
 * </ul>
 * <p>
 * Entries can be published as long as the node they belong to has not finished.
 * Entries published before the node has started are buffered until it starts.
 * Implementations are thread-safe.
 *
 * @since 2.6
 */
@Beta
public interface IReporter {
  /**
   * Publishes the given key-value pairs.
   *
   * @param entries the entries to publish; must not be empty, and keys and values must not be blank
   * @throws IllegalArgumentException if {@code entries} is empty or contains blank keys or values
   * @throws IllegalStateException if the node this reporter belongs to has already finished
   */
  void publish(Map<String, String> entries);

  /**
   * Publishes a single key-value pair.
   *
   * @param key the key; must not be blank
   * @param value the value; must not be blank
   * @throws IllegalArgumentException if {@code key} or {@code value} is blank
   * @throws IllegalStateException if the node this reporter belongs to has already finished
   */
  default void publish(String key, String value) {
    publish(Collections.singletonMap(key, value));
  }

  /**
   * Publishes a single value under the key {@code value}.
   *
   * @param value the value; must not be blank
   * @throws IllegalArgumentException if {@code value} is blank
   * @throws IllegalStateException if the node this reporter belongs to has already finished
   */
  default void publish(String value) {
    publish("value", value);
  }

  /**
   * Copies an existing file to the output directory of the current node and publishes the copy.
   * <p>
   * A file with the same name in the output directory is replaced,
   * so the file can be published from a directory that is deleted later, for example a {@link TempDir}.
   *
   * @param file the file to publish; must be a regular file
   * @param mediaType the media type of the file, for example {@code "image/png"}, or {@code null} if unknown
   * @throws IllegalArgumentException if {@code file} is not a regular file
   * @throws IllegalStateException if the node this reporter belongs to has already finished,
   * or the test launcher provides no output directory
   */
  void publishFile(Path file, @Nullable String mediaType);

  /**
   * Copies an existing directory with its content to the output directory of the current node and publishes the copy.
   * <p>
   * Files with the same names in the output directory are replaced,
   * so the directory can be published even if it is deleted later, for example a {@link TempDir}.
   *
   * @param directory the directory to publish
   * @throws IllegalArgumentException if {@code directory} is not a directory
   * @throws IllegalStateException if the node this reporter belongs to has already finished,
   * or the test launcher provides no output directory
   */
  void publishDirectory(Path directory);

  /**
   * Creates a file in the output directory of the current node, lets {@code writer} fill it, and publishes it.
   * <p>
   * In contrast to {@link TempDir}, the output directory is not deleted after the test run.
   *
   * @param name the file name; must be a single path segment
   * @param mediaType the media type of the file, for example {@code "image/png"}, or {@code null} if unknown
   * @param writer receives the path of the file to create; the file must exist after it returns
   * @throws IllegalArgumentException if {@code name} is not a single path segment
   * @throws IllegalStateException if the node this reporter belongs to has already finished,
   * or the test launcher provides no output directory;
   * if the node finishes while {@code writer} runs, the written content stays in the output directory unpublished
   */
  void publishFile(String name, @Nullable String mediaType, ContentWriter writer);

  /**
   * Creates a directory in the output directory of the current node, unless it already exists,
   * lets {@code writer} fill it, and publishes it.
   * <p>
   * In contrast to {@link TempDir}, the output directory is not deleted after the test run.
   *
   * @param name the directory name; must be a single path segment
   * @param writer receives the path of the already created directory
   * @throws IllegalArgumentException if {@code name} is not a single path segment
   * @throws IllegalStateException if the node this reporter belongs to has already finished,
   * or the test launcher provides no output directory;
   * if the node finishes while {@code writer} runs, the written content stays in the output directory unpublished
   */
  void publishDirectory(String name, ContentWriter writer);

  /**
   * Writes the content of a file or directory that is published afterwards.
   *
   * @since 2.6
   */
  @Beta
  @FunctionalInterface
  interface ContentWriter {
    /**
     * Writes the content.
     *
     * @param path the file to create, or the already created directory to fill
     * @throws Exception if writing fails; the exception is rethrown and nothing is published
     */
    void write(Path path) throws Exception;
  }
}
