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
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path

import org.junit.platform.commons.PreconditionViolationException
import org.junit.platform.engine.EngineExecutionListener
import org.junit.platform.engine.TestDescriptor
import org.junit.platform.engine.reporting.FileEntry
import org.junit.platform.engine.reporting.ReportEntry

class PlatformReporterSpec extends Specification {

  EngineExecutionListener listener = Mock()
  TestDescriptor descriptor = Stub() {
    getDisplayName() >> 'a node'
  }

  @TempDir
  Path tempDir

  PlatformReporter reporter = new PlatformReporter(listener, descriptor, { throw new AssertionError() })

  def "entries published before the node started are sent when it starts"() {
    when:
    reporter.publish('early')

    then:
    0 * listener._

    when:
    reporter.started()

    then:
    1 * listener.reportingEntryPublished(descriptor, { ReportEntry it -> it.keyValuePairs == [value: 'early'] })
  }

  def "entries published before the node started are sent when it finishes without starting"() {
    given:
    reporter.publish('early')

    when:
    reporter.finished()

    then:
    1 * listener.reportingEntryPublished(descriptor, { ReportEntry it -> it.keyValuePairs == [value: 'early'] })
  }

  def "entries published by the listener while flushing on finish are sent directly"() {
    given:
    reporter.publish('early')

    when:
    reporter.finished()

    then:
    1 * listener.reportingEntryPublished(descriptor, { ReportEntry it -> it.keyValuePairs == [value: 'early'] }) >> {
      reporter.publish('reentrant')
    }

    then:
    1 * listener.reportingEntryPublished(descriptor, { ReportEntry it -> it.keyValuePairs == [value: 'reentrant'] })

    when:
    reporter.publish('late')

    then:
    IllegalStateException e = thrown()
    e.message == "Cannot publish report entries for 'a node' after it has finished"
  }

  def "publishing after the node finished fails"() {
    given:
    reporter.started()
    reporter.finished()

    when:
    reporter.publish('late')

    then:
    IllegalStateException e = thrown()
    e.message == "Cannot publish report entries for 'a node' after it has finished"
    0 * listener._
  }

  def "several key-value pairs are published as one entry"() {
    given:
    reporter.started()

    when:
    reporter.publish(a: '1', b: '2')

    then:
    1 * listener.reportingEntryPublished(descriptor, { ReportEntry it -> it.keyValuePairs == [a: '1', b: '2'] })
  }

  def "existing files and directories are copied to the output directory and published"() {
    given:
    def outputDirectory = tempDir.resolve('output')
    reporter = new PlatformReporter(listener, descriptor, { Files.createDirectories(outputDirectory) })
    reporter.started()
    def source = Files.createDirectory(tempDir.resolve('source'))
    def file = source.resolve('report.txt')
    file.text = 'content'
    def directory = Files.createDirectories(source.resolve('screenshots/nested'))
    directory.resolve('a.png').bytes = [1] as byte[]

    when:
    reporter.publishFile(file, 'text/plain')
    reporter.publishDirectory(directory.parent)

    then:
    1 * listener.fileEntryPublished(descriptor, { FileEntry it -> it.path == outputDirectory.resolve('report.txt') && it.mediaType.get() == 'text/plain' })

    then:
    1 * listener.fileEntryPublished(descriptor, { FileEntry it -> it.path == outputDirectory.resolve('screenshots') && !it.mediaType.present })

    and:
    outputDirectory.resolve('report.txt').text == 'content'
    outputDirectory.resolve('screenshots/nested/a.png').bytes == [1] as byte[]
  }

  def "publishing a directory with the same name again reuses it"() {
    given:
    def outputDirectory = tempDir.resolve('output')
    reporter = new PlatformReporter(listener, descriptor, { Files.createDirectories(outputDirectory) })
    reporter.started()

    when:
    reporter.publishDirectory('screenshots') { it.resolve('first.png').bytes = [1] as byte[] }
    reporter.publishDirectory('screenshots') { it.resolve('second.png').bytes = [2] as byte[] }

    then:
    2 * listener.fileEntryPublished(descriptor, { FileEntry it -> it.path == outputDirectory.resolve('screenshots') })
    outputDirectory.resolve('screenshots').toFile().list().toList().toSorted() == ['first.png', 'second.png']
  }

  def "publishing a path of the wrong type fails"() {
    given:
    reporter.started()
    def file = tempDir.resolve('report.txt')
    file.text = 'content'

    when:
    reporter.publishFile(tempDir, null)

    then:
    IllegalArgumentException fileError = thrown()
    fileError.message == "Published path must be a regular file: $tempDir"

    when:
    reporter.publishDirectory(file)

    then:
    IllegalArgumentException directoryError = thrown()
    directoryError.message == "Published path must be a directory: $file"
    0 * listener._
  }

  def "invalid entries are rejected with a Spock exception"(Map<String, String> entries, String message) {
    given:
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

  def "null arguments are rejected"() {
    given:
    reporter.started()

    when:
    action(reporter)

    then:
    IllegalArgumentException e = thrown()
    e.message == message
    0 * listener._

    where:
    action                                                              | message
    ({ it.publishFile(null as Path, null) })                            | 'Published path must not be null'
    ({ it.publishDirectory(null as Path) })                             | 'Published path must not be null'
    ({ it.publishFile(null as String, null) { } })                      | 'Name must not be null'
    ({ it.publishFile('report.txt', null, null) })                      | 'Writer must not be null'
    ({ it.publishDirectory('screenshots', null) })                      | 'Writer must not be null'
  }

  def "a missing output directory is reported with a Spock exception"() {
    given:
    reporter = new PlatformReporter(listener, descriptor, {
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
