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

import org.spockframework.runtime.extension.ExtensionAnnotation;
import org.spockframework.runtime.extension.IReporter;
import org.spockframework.runtime.extension.builtin.ReporterExtension;
import org.spockframework.util.Beta;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injects an {@link IReporter} into a field or parameter, to publish report entries and files to the test report.
 * <p>
 * The reporter publishes on the node the field or method belongs to:
 * <ul>
 *   <li>{@link Shared @Shared} fields and parameters of {@code setupSpec} and {@code cleanupSpec} report on the specification.</li>
 *   <li>Other fields and parameters of {@code setup}, {@code cleanup} and feature methods report on the iteration
 *   if it is reported as its own node, otherwise on the feature.</li>
 * </ul>
 * The annotated field or parameter must be of type {@link IReporter} or a supertype of it.
 *
 * @since 2.6
 */
@Beta
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@ExtensionAnnotation(ReporterExtension.class)
public @interface Reporter {
}
