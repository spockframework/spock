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
import org.gradle.api.DefaultTask
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.util.PatternFilterable

import javax.inject.Inject

/**
 * Extracts the {@code element-list} / {@code package-list} of a javadoc jar,
 * so that the javadoc tool can link to that documentation via {@code -linkoffline}
 * instead of fetching the list from the documentation site on every execution.
 */
@CompileStatic
abstract class ExtractJavadocPackageList extends DefaultTask {
  static final String ELEMENT_LIST = 'element-list'
  static final String PACKAGE_LIST = 'package-list'

  @InputFiles
  @PathSensitive(PathSensitivity.NONE)
  abstract ConfigurableFileCollection getJavadocJar()

  @OutputDirectory
  abstract DirectoryProperty getOutputDirectory()

  @Inject
  abstract ArchiveOperations getArchiveOperations()

  @Inject
  abstract FileSystemOperations getFileSystemOperations()

  @TaskAction
  void extract() {
    def lists = archiveOperations.zipTree(javadocJar.singleFile).matching { PatternFilterable patterns ->
      patterns.include(ELEMENT_LIST, PACKAGE_LIST)
    }
    fileSystemOperations.sync {
      it.from(lists)
      it.into(outputDirectory)
    }

    File elementList = outputDirectory.file(ELEMENT_LIST).get().asFile
    File packageList = outputDirectory.file(PACKAGE_LIST).get().asFile
    if (!elementList.exists() && !packageList.exists()) {
      throw new IllegalStateException("${javadocJar.singleFile.name} contains neither $ELEMENT_LIST nor $PACKAGE_LIST")
    }
    // The javadoc tool of Java 8 only reads package-list.
    // A modular element-list cannot be converted, as the module is part of the link target.
    if (!packageList.exists() && !elementList.readLines().any { it.startsWith('module:') }) {
      packageList.text = elementList.text
    }
  }
}
