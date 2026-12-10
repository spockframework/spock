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

import groovy.transform.CompileStatic
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.javadoc.Javadoc
import org.gradle.external.javadoc.StandardJavadocDocletOptions

/**
 * A javadoc link to external documentation, whose package list is taken
 * from the javadoc jar of the linked library instead of the documentation site.
 */
@CompileStatic
class JavadocOfflineLink {
  final String name
  final String url
  final File packageListDirectory
  final TaskProvider<ExtractJavadocPackageList> extractTask

  private JavadocOfflineLink(String name, String url, File packageListDirectory, TaskProvider<ExtractJavadocPackageList> extractTask) {
    this.name = name
    this.url = url
    this.packageListDirectory = packageListDirectory
    this.extractTask = extractTask
  }

  /**
   * Registers a dedicated configuration for the javadoc jar and a task extracting its package list.
   * The configuration is only resolved when a javadoc task using the link is executed.
   *
   * @param javadocJar dependency notation of the javadoc jar
   */
  static JavadocOfflineLink register(Project project, String name, String url, String javadocJar) {
    def configuration = project.configurations.create("${name}Javadoc") { Configuration it ->
      it.description = "Javadoc jar providing the package list for the javadoc link to $url"
      it.canBeConsumed = false
      it.transitive = false
    }
    project.dependencies.add(configuration.name, javadocJar)

    def packageListDirectory = project.layout.buildDirectory.dir("javadoc-links/$name")
    def extractTask = project.tasks.register("extract${name.capitalize()}JavadocPackageList", ExtractJavadocPackageList) {
      it.description = "Extracts the package list of the javadoc for $url"
      it.javadocJar.from(configuration)
      it.outputDirectory.set(packageListDirectory)
    }
    return new JavadocOfflineLink(name, url, packageListDirectory.get().asFile, extractTask)
  }

  void applyTo(Javadoc javadoc) {
    javadoc.inputs.files(extractTask)
      .withPropertyName("offlineLink.$name")
      .withPathSensitivity(PathSensitivity.RELATIVE)
    // relative to the working directory of the javadoc tool, to keep the build cache key relocatable
    def location = javadoc.project.projectDir.toPath().relativize(packageListDirectory.toPath())
    (javadoc.options as StandardJavadocDocletOptions).linksOffline(url, location.toString().replace(File.separatorChar, '/' as char))
  }
}
