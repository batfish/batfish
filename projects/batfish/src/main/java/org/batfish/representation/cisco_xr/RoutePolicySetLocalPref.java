package org.batfish.representation.cisco_xr;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.LongExpr;
import org.batfish.datamodel.routing_policy.statement.SetLocalPreference;
import org.batfish.datamodel.routing_policy.statement.Statement;

@ParametersAreNonnullByDefault
public final class RoutePolicySetLocalPref extends RoutePolicySetStatement {

  private LongExpr _pref;

  public RoutePolicySetLocalPref(LongExpr intExpr) {
    _pref = intExpr;
  }

  public @Nonnull LongExpr getLocalPref() {
    return _pref;
  }

  @Override
  public @Nullable Statement toSetStatement(CiscoXrConfiguration cc, Configuration c, Warnings w) {
    LongExpr pref = cc.resolveLongExpr(_pref);
    return pref == null ? null : new SetLocalPreference(pref);
  }
}
