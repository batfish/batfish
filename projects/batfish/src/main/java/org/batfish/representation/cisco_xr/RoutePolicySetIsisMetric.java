package org.batfish.representation.cisco_xr;

import javax.annotation.Nullable;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.LongExpr;
import org.batfish.datamodel.routing_policy.statement.SetMetric;
import org.batfish.datamodel.routing_policy.statement.Statement;

public class RoutePolicySetIsisMetric extends RoutePolicySetStatement {

  private LongExpr _metric;

  public RoutePolicySetIsisMetric(LongExpr metric) {
    _metric = metric;
  }

  @Override
  protected @Nullable Statement toSetStatement(
      CiscoXrConfiguration cc, Configuration c, Warnings w) {
    LongExpr metric = cc.resolveLongExpr(_metric);
    return metric == null ? null : new SetMetric(metric);
  }
}
