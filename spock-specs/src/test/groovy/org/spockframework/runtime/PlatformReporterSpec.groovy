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

import org.junit.platform.commons.PreconditionViolationException
import org.junit.platform.engine.EngineExecutionListener
import org.junit.platform.engine.TestDescriptor
import org.junit.platform.engine.reporting.OutputDirectoryProvider

class PlatformReporterSpec extends Specification {

  EngineExecutionListener listener = Mock()
  TestDescriptor descriptor = Stub() {
    getDisplayName() >> 'a node'
  }

  def "invalid entries are rejected with a Spock exception"(Map<String, String> entries, String message) {
    given:
    def reporter = new PlatformReporter(listener, descriptor, { throw new AssertionError() })
    reporter.started()

    when:
    reporter.publish(entries)

    then:
    IllegalArgumentException e = thrown()
    e.message == message
    0 * listener._

    where:
    entries         | message
    null            | 'Report entries must not be empty'
    [:]             | 'Report entries must not be empty'
    [' ': 'value']  | 'Report entry keys must not be blank: { =value}'
    [(null): 'v']   | 'Report entry keys must not be blank: {null=v}'
    ['key': ' ']    | "Report entry value for 'key' must not be blank"
    ['key': null]   | "Report entry value for 'key' must not be blank"
  }

  def "a missing output directory is reported with a Spock exception"() {
    given:
    def reporter = new PlatformReporter(listener, descriptor, {
      throw new PreconditionViolationException('No OutputDirectoryCreator was configured for this request')
    })
    reporter.started()

    when:
    reporter.publishFile('report.txt', 'text/plain') { throw new AssertionError('writer must not run') }

    then:
    IllegalStateException e = thrown()
    e.message == 'The test launcher provides no output directory: No OutputDirectoryCreator was configured for this request'
    e.cause instanceof PreconditionViolationException
  }
}
