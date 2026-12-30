package org.batfish.representation.cisco_xr;

import javax.annotation.Nullable;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.IntExpr;
import org.batfish.datamodel.routing_policy.statement.SetWeight;
import org.batfish.datamodel.routing_policy.statement.Statement;

public class RoutePolicySetWeight extends RoutePolicySetStatement {

  private IntExpr _weight;

  public RoutePolicySetWeight(IntExpr weight) {
    _weight = weight;
  }

  @Override
  protected @Nullable Statement toSetStatement(
      CiscoXrConfiguration cc, Configuration c, Warnings w) {
    IntExpr weight = cc.resolveIntExpr(_weight);
    return weight == null ? null : new SetWeight(weight);
  }
}
