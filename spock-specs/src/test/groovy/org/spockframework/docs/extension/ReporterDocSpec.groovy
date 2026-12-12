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

package org.spockframework.docs.extension

import org.spockframework.EmbeddedSpecification
import org.spockframework.runtime.extension.IGlobalExtension
import org.spockframework.runtime.extension.IMethodInterceptor
import org.spockframework.runtime.extension.IMethodInvocation
import org.spockframework.runtime.extension.IReporter
import org.spockframework.runtime.model.SpecInfo
import spock.lang.Reporter

import org.junit.platform.engine.reporting.ReportEntry

class ReporterDocSpec extends EmbeddedSpecification {

  // tag::field[]
  @Reporter
  IReporter reporter

  def "publish report entries"() {
    when:
    reporter.publish('build', '42')
    reporter.publish(user: 'alice', role: 'admin')

    then:
    true
  }
  // end::field[]

  // tag::parameter[]
  def "publish report entries via a parameter"(@Reporter IReporter reporter) {
    when:
    reporter.publish('build', '42')

    then:
    true
  }
  // end::parameter[]

  def "interceptor publishes the duration"() {
    given:
    runner.extensionClasses << DurationReportingExtension

    when:
    def results = runner.runSpecBody('''
def "a feature"() {
  expect: true
}
''')

    then:
    with(results.allEvents().reportingEntryPublished().list()[0]) {
      testDescriptor.displayName == 'a feature'
      getRequiredPayload(ReportEntry).keyValuePairs.keySet() == ['durationMillis'] as Set
    }
  }
}

class DurationReportingExtension implements IGlobalExtension {
  @Override
  void visitSpec(SpecInfo spec) {
    spec.allFeatures*.addIterationInterceptor(new DurationReportingInterceptor())
  }
}

// tag::interceptor[]
class DurationReportingInterceptor implements IMethodInterceptor {
  @Override
  void intercept(IMethodInvocation invocation) throws Throwable {
    long start = System.nanoTime()
    try {
      invocation.proceed()
    } finally {
      long durationMillis = (System.nanoTime() - start).intdiv(1_000_000)
      invocation.reporter.publish('durationMillis', durationMillis.toString())
    }
  }
}
// end::interceptor[]
