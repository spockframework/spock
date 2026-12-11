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

import org.spockframework.util.IThrowableFunction;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.platform.engine.ExecutionRequest;
import org.junit.platform.engine.TestDescriptor;

/**
 * Creates output directories with {@code OutputDirectoryCreator}, which was added in JUnit Platform 1.14,
 * and falls back to the deprecated {@code OutputDirectoryProvider} on JUnit Platform 1.12 and 1.13.
 * <p>
 * Each API is only referenced from its own nested class, so the missing one is never loaded.
 */
final class PlatformOutputDirectories {
  private PlatformOutputDirectories() {
  }

  static IThrowableFunction<TestDescriptor, Path, IOException> of(ExecutionRequest request) {
    AtomicBoolean creatorAvailable = new AtomicBoolean(true);
    return descriptor -> {
      if (creatorAvailable.get()) {
        try {
          return Creator.createOutputDirectory(request, descriptor);
        } catch (LinkageError e) {
          creatorAvailable.set(false);
        }
      }
      return Provider.createOutputDirectory(request, descriptor);
    };
  }

  private static final class Creator {
    static Path createOutputDirectory(ExecutionRequest request, TestDescriptor descriptor) throws IOException {
      return request.getOutputDirectoryCreator().createOutputDirectory(descriptor);
    }
  }

  @SuppressWarnings("deprecation")
  private static final class Provider {
    static Path createOutputDirectory(ExecutionRequest request, TestDescriptor descriptor) throws IOException {
      return request.getOutputDirectoryProvider().createOutputDirectory(descriptor);
    }
  }
}
