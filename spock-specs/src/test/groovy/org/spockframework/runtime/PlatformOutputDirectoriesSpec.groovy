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

package org.spockframework.runtime

import spock.lang.Specification

import java.nio.file.Path
import java.nio.file.Paths

import org.junit.platform.engine.ExecutionRequest
import org.junit.platform.engine.OutputDirectoryCreator
import org.junit.platform.engine.TestDescriptor
import org.junit.platform.engine.reporting.OutputDirectoryProvider

class PlatformOutputDirectoriesSpec extends Specification {

  TestDescriptor descriptor = Stub()
  Path directory = Paths.get('out')

  def "uses the OutputDirectoryCreator if available"() {
    given:
    OutputDirectoryCreator creator = Mock()
    ExecutionRequest request = Mock()

    when:
    def result = PlatformOutputDirectories.of(request).apply(descriptor)

    then:
    1 * request.getOutputDirectoryCreator() >> creator
    1 * creator.createOutputDirectory(descriptor) >> directory
    0 * request.getOutputDirectoryProvider()
    result == directory
  }

  def "falls back to the OutputDirectoryProvider once the OutputDirectoryCreator is missing"() {
    given:
    OutputDirectoryProvider provider = Mock()
    ExecutionRequest request = Mock()
    def outputDirectories = PlatformOutputDirectories.of(request)

    when:
    def first = outputDirectories.apply(descriptor)
    def second = outputDirectories.apply(descriptor)

    then:
    1 * request.getOutputDirectoryCreator() >> { throw new NoSuchMethodError('getOutputDirectoryCreator') }
    2 * request.getOutputDirectoryProvider() >> provider
    2 * provider.createOutputDirectory(descriptor) >> directory
    first == directory
    second == directory
  }
}
