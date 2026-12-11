/*
 *  Copyright 2026 the original author or authors.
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
 */

package org.spockframework.gradle

import org.gradle.testfixtures.ProjectBuilder
import spock.lang.Specification
import spock.lang.TempDir
import spock.lang.Unroll

import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExtractJavadocPackageListSpec extends Specification {
  @TempDir
  Path tempDir

  @Unroll("extracts #description")
  def "extracts the package lists of a javadoc jar"(String description, Map<String, String> jarContent, Map<String, String> expectedLists) {
    given:
    def task = extractTask(javadocJar(jarContent))

    when:
    task.extract()

    then:
    def output = task.outputDirectory.get().asFile
    output.list().sort() == expectedLists.keySet().sort()
    expectedLists.each { name, content ->
      assert new File(output, name).text == content
    }

    where:
    description                                   | jarContent                                                                    | expectedLists
    'an element-list also as package-list'        | ['element-list': 'groovy.lang\n', 'index.html': '']                           | ['element-list': 'groovy.lang\n', 'package-list': 'groovy.lang\n']
    'a modular element-list without package-list' | ['element-list': 'module:org.mockito\norg.mockito\n']                         | ['element-list': 'module:org.mockito\norg.mockito\n']
    'a package-list as is'                        | ['package-list': 'org.junit\n', 'org/junit/package-list': 'nested']           | ['package-list': 'org.junit\n']
    'both lists as they are'                      | ['element-list': 'module:a\na.b\n', 'package-list': 'a.b\n']                  | ['element-list': 'module:a\na.b\n', 'package-list': 'a.b\n']
  }

  def "fails for a jar without a package list"() {
    given:
    def task = extractTask(javadocJar(['index.html': '']))

    when:
    task.extract()

    then:
    def e = thrown(IllegalStateException)
    e.message == 'lib-javadoc.jar contains neither element-list nor package-list'
  }

  private ExtractJavadocPackageList extractTask(File javadocJar) {
    def project = ProjectBuilder.builder().withProjectDir(Files.createDirectory(tempDir.resolve('project')).toFile()).build()
    def task = project.tasks.register('extractPackageList', ExtractJavadocPackageList).get()
    task.javadocJar.from(javadocJar)
    task.outputDirectory.set(project.layout.buildDirectory.dir('javadoc-links/lib'))
    return task
  }

  private File javadocJar(Map<String, String> entries) {
    def jar = tempDir.resolve('lib-javadoc.jar').toFile()
    new ZipOutputStream(jar.newOutputStream()).withCloseable { zip ->
      entries.each { name, content ->
        zip.putNextEntry(new ZipEntry(name))
        zip << content.bytes
        zip.closeEntry()
      }
    }
    return jar
  }
}
