package org.batfish.representation.cisco_xr;

import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.BooleanExprs;
import org.batfish.datamodel.routing_policy.expr.CallExpr;

public class RoutePolicyBooleanApply extends RoutePolicyBoolean {

  private final RoutePolicyCall _call;

  public RoutePolicyBooleanApply(RoutePolicyCall call) {
    _call = call;
  }

  public String getName() {
    return _call.getName();
  }

  @Override
  public BooleanExpr toBooleanExpr(CiscoXrConfiguration cc, Configuration c, Warnings w) {
    String policyName = cc.toCalledPolicyName(c, _call);
    if (policyName == null) {
      // Already warned on undefined reference, treat as false
      return BooleanExprs.FALSE;
    }
    return new CallExpr(policyName);
  }
}
