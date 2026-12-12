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

package org.spockframework.runtime.extension.builtin;

import org.spockframework.runtime.extension.IMethodInterceptor;
import org.spockframework.runtime.extension.IMethodInvocation;
import org.spockframework.runtime.extension.IReporter;
import org.spockframework.runtime.extension.IStatelessAnnotationDrivenExtension;
import org.spockframework.runtime.extension.ParameterResolver;
import org.spockframework.runtime.model.FieldInfo;
import org.spockframework.runtime.model.ParameterInfo;
import org.spockframework.runtime.model.SpecInfo;
import org.spockframework.util.Assert;
import org.spockframework.util.Checks;
import spock.lang.Reporter;

import java.util.function.Supplier;

/**
 * Injects the {@link IReporter} of the current node into fields and parameters annotated with {@link Reporter}.
 *
 * @since 2.6
 */
public class ReporterExtension implements IStatelessAnnotationDrivenExtension<Reporter> {

  @Override
  public void visitFieldAnnotation(Reporter annotation, FieldInfo field) {
    checkType(field.getType(), () -> "@Reporter field '" + field.getName() + "' must be of type IReporter");
    SpecInfo spec = field.getParent();
    if (field.isShared()) {
      spec.getBottomSpec().addSharedInitializerInterceptor(new FieldInjector(field));
    } else {
      spec.addInitializerInterceptor(new FieldInjector(field));
    }
  }

  @Override
  public void visitParameterAnnotation(Reporter annotation, ParameterInfo parameter) {
    checkType(parameter.getReflection().getType(), () -> "@Reporter parameter '" + parameter.getName() + "' must be of type IReporter");
    parameter.getParent().addInterceptor(new ParameterResolver.Interceptor<>(parameter, IMethodInvocation::getReporter));
  }

  private static void checkType(Class<?> type, Supplier<String> message) {
    Checks.checkArgument(type.isAssignableFrom(IReporter.class), message);
  }

  private static class FieldInjector implements IMethodInterceptor {
    private final FieldInfo field;

    private FieldInjector(FieldInfo field) {
      this.field = Assert.notNull(field);
    }

    @Override
    public void intercept(IMethodInvocation invocation) throws Throwable {
      field.writeValue(invocation.getInstance(), invocation.getReporter());
      invocation.proceed();
    }
  }
}
