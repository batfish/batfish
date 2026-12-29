package org.batfish.representation.cisco_xr;

import java.util.List;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.statement.CallStatement;
import org.batfish.datamodel.routing_policy.statement.Statement;

public class RoutePolicyApplyStatement extends RoutePolicyStatement {

  private final RoutePolicyCall _call;

  public RoutePolicyApplyStatement(RoutePolicyCall call) {
    _call = call;
  }

  @Override
  public void applyTo(
      List<Statement> statements, CiscoXrConfiguration cc, Configuration c, Warnings w) {
    String policyName = cc.toCalledPolicyName(c, _call);
    if (policyName != null) {
      statements.add(new CallStatement(policyName));
    }
    // Already warned on undefined reference, ignore
  }

  public String getName() {
    return _call.getName();
  }
}
