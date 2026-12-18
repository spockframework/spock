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

package org.spockframework.smoke

import org.spockframework.EmbeddedSpecification
import org.spockframework.runtime.extension.*
import org.spockframework.runtime.model.SpecInfo
import org.spockframework.specs.extension.SpockSnapshotter
import spock.lang.IReporter
import spock.lang.Snapshot
import spock.lang.TempDir

import java.lang.annotation.Retention
import java.lang.annotation.RetentionPolicy
import java.nio.file.Files
import java.nio.file.Path

import org.junit.platform.engine.TestDescriptor
import org.junit.platform.engine.reporting.FileEntry
import org.junit.platform.engine.OutputDirectoryCreator
import org.junit.platform.engine.reporting.ReportEntry
import org.junit.platform.testkit.engine.EngineExecutionResults
import org.junit.platform.testkit.engine.EngineTestKit

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass

class ReporterSpec extends EmbeddedSpecification {

  @TempDir
  Path outputRoot

  def setup() {
    runner.addClassImport(IReporter)
    compiler.addClassImport(IReporter)
  }

  def "report entries are attached to the closest node in the test report"(@Snapshot SpockSnapshotter snapshotter) {
    when:
    def results = runner.runWithImports('''
class ASpec extends Specification {
  @Shared
  @Reporter
  IReporter sharedReporter

  @Shared
  def sharedField = report(sharedReporter, 'sharedField')

  @Reporter
  IReporter reporter

  def field = report(reporter, 'field')

  def setupSpec(@Reporter IReporter reporter) {
    report(reporter, 'setupSpec')
  }

  def setup(@Reporter IReporter reporter) {
    report(reporter, 'setup')
  }

  def "simple feature"(@Reporter IReporter reporter) {
    expect:
    report(reporter, 'feature')
  }

  def "unrolled feature"() {
    expect:
    report(reporter, "feature $i")

    where:
    i << [1, 2]
  }

  @Rollup
  def "rolled-up feature"(@Reporter IReporter reporter) {
    expect:
    report(reporter, "feature $i")

    where:
    i << [1, 2]
  }

  def cleanup(@Reporter IReporter reporter) {
    report(reporter, 'cleanup')
  }

  def cleanupSpec(@Reporter IReporter reporter) {
    report(reporter, 'cleanupSpec')
  }

  def report(IReporter reporter, String value) {
    reporter.publish(value)
    value
  }
}
''')

    then:
    snapshotter.assertThat(reportEntries(results)).matchesSnapshot()
  }

  def "a shared reporter in a where block reports on the specification"() {
    when:
    def results = runner.runWithImports('''
class ASpec extends Specification {
  @Shared
  @Reporter
  IReporter reporter

  def "a feature"() {
    expect: true

    where:
    i << provide()
  }

  def provide() {
    reporter.publish('provider')
    [1]
  }
}
''')

    then:
    reportEntries(results) == 'ASpec -> [value:provider]'
  }

  def "extensions publish report entries via the method invocation"(@Snapshot SpockSnapshotter snapshotter) {
    given:
    runner.addClassImport(PublishFromInterceptors)

    when:
    def results = runner.runWithImports('''
@PublishFromInterceptors
class ASpec extends Specification {
  def setupSpec() {}

  def "simple feature"() {
    expect: true
  }

  def "unrolled feature"() {
    expect: true

    where:
    i << [1, 2]
  }
}
''')

    then:
    snapshotter.assertThat(reportEntries(results)).matchesSnapshot()
  }

  def "entries published before preparing the node failed are still published"() {
    given:
    runner.throwFailure = false

    when:
    def results = runner.runWithImports('''
class ASpec extends Specification {
  @Shared
  @Reporter
  IReporter reporter

  @Shared
  def sharedField = initShared()

  def "a feature"() {
    expect: true
  }

  def initShared() {
    reporter.publish('before failure')
    throw new IOException('shared initializer failed')
  }
}
''')

    then:
    reportEntries(results) == 'ASpec -> [value:before failure]'
  }

  def "iterations of a rolled-up feature running in parallel all report on the feature"() {
    given:
    runner.configurationScript {
      runner {
        parallel {
          enabled true
          fixed(4)
        }
      }
    }

    when:
    def results = runner.runWithImports('''
class ASpec extends Specification {
  @Rollup
  def "a feature"(@Reporter IReporter reporter) {
    reporter.publish("iteration $i")

    expect: true

    where:
    i << (1..20)
  }
}
''')

    then:
    def entries = results.allEvents().reportingEntryPublished().list()
    verifyEach(entries) { it.testDescriptor.displayName == 'a feature' }
    entries.collect { it.getRequiredPayload(ReportEntry).keyValuePairs.value }.toSorted() ==
      (1..20).collect { "iteration $it".toString() }.toSorted()
  }

  def "global extensions publish report entries on the engine node"() {
    given:
    runner.extensionClasses << EngineReportingExtension

    when:
    def results = runner.runWithImports('''
class ASpec extends Specification {
  def "a feature"() {
    expect: true
  }
}
''')

    then:
    reportEntries(results) == '''\
Spock -> [value:executionStart]
Spock -> [value:executionStop]'''
  }

  def "publishing after the node has finished fails"() {
    when:
    runner.runWithImports('''
class ASpec extends Specification {
  @Shared
  IReporter featureReporter

  def "a feature"(@Reporter IReporter reporter) {
    featureReporter = reporter

    expect: true
  }

  def cleanupSpec() {
    featureReporter.publish('too late')
  }
}
''')

    then:
    IllegalStateException e = thrown()
    e.message == "Cannot publish report entries for 'a feature' after it has finished"
  }

  def "files and directories are created in the output directory and published"() {
    given:
    def specClass = compiler.compileWithImports('''
class ASpec extends Specification {
  def "a feature"(@Reporter IReporter reporter) {
    given:
    reporter.publishFile('report.txt', 'text/plain') { it.text = 'content' }
    reporter.publishDirectory('screenshots') { it.resolve('a.png').bytes = [1] as byte[] }

    expect: true
  }
}
''')[0]

    when:
    def results = runWithOutputDirectory(specClass)

    then:
    fileEntries(results) == [
      'a feature -> report.txt (text/plain)',
      'a feature -> screenshots (-)'
    ]
    outputRoot.resolve('a_feature/report.txt').text == 'content'
    outputRoot.resolve('a_feature/screenshots/a.png').bytes == [1] as byte[]
  }

  def "file names must be a single path segment"(String name) {
    when:
    runner.runWithImports("""
class ASpec extends Specification {
  def "a feature"(@Reporter IReporter reporter) {
    reporter.publishFile('$name', null) { throw new AssertionError('writer must not run') }

    expect: true
  }
}
""")

    then:
    IllegalArgumentException e = thrown()
    e.message == "Name must be a single path segment: '$name'"

    where:
    name << ['../escape.txt', 'a/b', '..', '.', '']
  }

  def "untyped fields and parameters can be injected"() {
    when:
    def results = runner.runWithImports('''
class ASpec extends Specification {
  @Reporter
  def fieldReporter

  def "a feature"(@Reporter reporter) {
    fieldReporter.publish('field')
    reporter.publish('parameter')

    expect: true
  }
}
''')

    then:
    reportEntries(results) == '''\
a feature -> [value:field]
a feature -> [value:parameter]'''
  }

  def "injecting into a #target of the wrong type fails"(String target, String declaration, String message) {
    when:
    runner.runWithImports("""
class ASpec extends Specification {
  $declaration
}
""")

    then:
    IllegalArgumentException e = thrown()
    e.message == message

    where:
    target      | declaration                                                    | message
    'field'     | '@Reporter String reporter'                                    | "@Reporter field 'reporter' must be of type IReporter"
    'parameter' | 'def "a feature"(@Reporter String reporter) { expect: true }' | "@Reporter parameter 'reporter' must be of type IReporter"
  }

  private EngineExecutionResults runWithOutputDirectory(Class specClass) {
    OutputDirectoryCreator creator = [
      getRootDirectory     : { outputRoot },
      createOutputDirectory: { TestDescriptor descriptor ->
        Files.createDirectories(outputRoot.resolve(descriptor.displayName.replaceAll(/\W/, '_')))
      }
    ] as OutputDirectoryCreator
    runner.withNewContext {
      EngineTestKit.engine('spock')
        .selectors(selectClass(specClass))
        .outputDirectoryCreator(creator)
        .execute()
    }
  }

  private static String reportEntries(def results) {
    results.allEvents().reportingEntryPublished().list().collect {
      "${it.testDescriptor.displayName} -> ${it.getRequiredPayload(ReportEntry).keyValuePairs}"
    }.join('\n')
  }

  private static List<String> fileEntries(EngineExecutionResults results) {
    results.allEvents().fileEntryPublished().list().collect {
      FileEntry entry = it.getRequiredPayload(FileEntry)
      "${it.testDescriptor.displayName} -> ${entry.path.fileName} (${entry.mediaType.orElse('-')})".toString()
    }
  }
}

class EngineReportingExtension implements IGlobalExtension {
  @Override
  void executionStart(ISpockExecution spockExecution) {
    spockExecution.reporter.publish('executionStart')
  }

  @Override
  void executionStop(ISpockExecution spockExecution) {
    spockExecution.reporter.publish('executionStop')
  }
}

@Retention(RetentionPolicy.RUNTIME)
@ExtensionAnnotation(PublishFromInterceptorsExtension)
@interface PublishFromInterceptors {
}

class PublishFromInterceptorsExtension implements IAnnotationDrivenExtension<PublishFromInterceptors> {
  @Override
  void visitSpecAnnotation(PublishFromInterceptors annotation, SpecInfo spec) {
    IMethodInterceptor interceptor = { IMethodInvocation invocation ->
      invocation.reporter.publish(invocation.method.kind.name(), invocation.method.name ?: '-')
      invocation.proceed()
    }
    spec.addInterceptor(interceptor)
    spec.setupSpecMethods*.addInterceptor(interceptor)
    spec.features*.addInterceptor(interceptor)
    spec.features*.addIterationInterceptor(interceptor)
    spec.features*.featureMethod*.addInterceptor(interceptor)
  }
}
