package org.batfish.representation.juniper;

import java.util.List;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.statement.SetDefaultPolicy;
import org.batfish.datamodel.routing_policy.statement.Statement;

public class PsThenDefaultActionReject extends PsThen {

  @Override
  public void applyTo(
      List<Statement> statements,
      JuniperConfiguration juniperVendorConfiguration,
      Configuration c,
      Warnings warnings) {
    statements.add(new SetDefaultPolicy(juniperVendorConfiguration.defaultActionPolicyName(false)));
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof PsThenDefaultActionReject;
  }

  @Override
  public int hashCode() {
    return PsThenDefaultActionReject.class.hashCode();
  }
}
