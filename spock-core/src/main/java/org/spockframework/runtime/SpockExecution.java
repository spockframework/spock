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

package org.spockframework.runtime;

import org.spockframework.runtime.extension.IReporter;
import org.spockframework.runtime.extension.ISpockExecution;
import org.spockframework.runtime.extension.IStore;

import java.util.Objects;

public class SpockExecution implements ISpockExecution {
  private final StoreProvider storeProvider;
  private final IReporter reporter;

  /**
   * @deprecated use the constructor that takes an {@link IReporter}; {@link #getReporter()} returns {@code null}
   */
  @Deprecated
  public SpockExecution(StoreProvider storeProvider) {
    this(storeProvider, null);
  }

  public SpockExecution(StoreProvider storeProvider, IReporter reporter) {
    this.storeProvider = Objects.requireNonNull(storeProvider);
    this.reporter = reporter;
  }

  @Override
  public IStore getStore(IStore.Namespace namespace) {
    return storeProvider.getStore(namespace);
  }

  @Override
  public IReporter getReporter() {
    return reporter;
  }
}
