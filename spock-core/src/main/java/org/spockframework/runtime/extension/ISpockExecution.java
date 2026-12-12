/*
 * Copyright 2023 the original author or authors.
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

package org.spockframework.runtime.extension;

import org.spockframework.util.Beta;
import spock.lang.IReporter;

/**
 * @author Leonard Brünings
 * @since 2.4
 */
@Beta
public interface ISpockExecution {
  /**
   * Get the {@link IStore} for the supplied {@linkplain IStore.Namespace namespace}.
   *
   * <p>A store is bound to its context lifecycle. When a
   * context lifecycle ends it closes its associated store. All stored values
   * that are instances of {@link AutoCloseable} are
   * notified by invoking their {@code close()} methods.
   *
   * @param namespace the {@code Namespace} to get the store for; never {@code null}
   * @return the store in which to put and get objects for other invocations
   * working in the same namespace; never {@code null}
   * @since 2.4
   */
  IStore getStore(IStore.Namespace namespace);

  /**
   * Returns the reporter for publishing additional information on the engine node of the test report.
   * <p>
   * The reporter can be used from {@link IGlobalExtension#executionStart(ISpockExecution)}
   * until {@link IGlobalExtension#executionStop(ISpockExecution)} returns.
   *
   * @return the reporter
   * @since 2.6
   */
  @Beta
  IReporter getReporter();
}
