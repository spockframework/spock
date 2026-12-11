package org.spockframework.runtime;

import org.spockframework.runtime.model.*;
import spock.config.RunnerConfiguration;

import java.util.*;

import org.junit.platform.engine.UniqueId;
import org.junit.platform.engine.support.hierarchical.ExclusiveResource;

import static java.util.Collections.emptySet;

public class IterationNode extends SpockNode<FeatureInfo> {
  private final IterationInfo iterationInfo;

  protected IterationNode(UniqueId uniqueId, RunnerConfiguration configuration, IterationInfo iterationInfo) {
    super(uniqueId, iterationInfo.getDisplayName(), featureToMethodSource(iterationInfo.getFeature()), configuration,
      iterationInfo.getFeature());
    this.iterationInfo = iterationInfo;
  }

  @Override
  public SpockExecutionContext prepare(SpockExecutionContext context) throws Exception {
    if (iterationInfo.getFeature().isSkipped()) {
      // Node.prepare is called before Node.shouldBeSkipped, so we just skip the prepare step.
      return context;
    }
    context.getRunContext().ensureInstalled();
    context.getErrorInfoCollector().assertEmpty();
    context = context.withCurrentIteration(iterationInfo);
    if (isReported()) {
      context = context.withReporterFor(this);
    }
    context = context.getRunner().createSpecInstance(context, false);
    context.getRunner().runInitializer(context);
    context.getErrorInfoCollector().assertEmpty();
    return context;
  }

  @Override
  public SpockExecutionContext before(SpockExecutionContext context) throws Exception {
    ErrorInfoCollector errorInfoCollector = new ErrorInfoCollector();
    context = context.withErrorInfoCollector(errorInfoCollector);
    context.getRunner().runSetup(context);
    errorInfoCollector.assertEmpty();
    return context;
  }

  @Override
  public SpockExecutionContext execute(SpockExecutionContext context, DynamicTestExecutor dynamicTestExecutor) throws Exception {
    verifyNotSkipped(iterationInfo.getFeature());
    ErrorInfoCollector errorInfoCollector = new ErrorInfoCollector();
    context = context.withErrorInfoCollector(errorInfoCollector);
    context.getRunner().runFeatureMethod(context);
    errorInfoCollector.assertEmpty();
    return context;
  }

  @Override
  public void after(SpockExecutionContext context) throws Exception {
    ErrorInfoCollector errorInfoCollector = new ErrorInfoCollector();
    context = context.withErrorInfoCollector(errorInfoCollector);
    context.getRunner().runCleanup(context);
    errorInfoCollector.assertEmpty();
  }

  @Override
  public void around(SpockExecutionContext context, Invocation<SpockExecutionContext> invocation) {
    startReporting(context);
    ErrorInfoCollector errorInfoCollector = new ErrorInfoCollector();
    SpockExecutionContext innerContext = context.withErrorInfoCollector(errorInfoCollector);
    innerContext.getRunner().runIteration(innerContext, iterationInfo, () -> sneakyInvoke(invocation, innerContext));
    errorInfoCollector.assertEmpty();
  }

  @Override
  public Type getType() {
    return Type.TEST;
  }

  /**
   * Iterations of simple and rolled-up features run with a listener that hides them from the JUnit Platform,
   * so report entries must go to the feature instead.
   */
  private boolean isReported() {
    FeatureInfo feature = iterationInfo.getFeature();
    return feature.isParameterized() && feature.isReportIterations();
  }

  @Override
  public SkipResult shouldBeSkipped(SpockExecutionContext context) {
    return shouldBeSkipped(iterationInfo.getFeature());
  }

  @Override
  public Set<ExclusiveResource> getExclusiveResources() {
    return emptySet();
  }
}
