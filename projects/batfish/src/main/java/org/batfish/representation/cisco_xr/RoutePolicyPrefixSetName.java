package org.batfish.representation.cisco_xr;

import javax.annotation.Nullable;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.NamedPrefixSet;
import org.batfish.datamodel.routing_policy.expr.PrefixSetExpr;

public class RoutePolicyPrefixSetName extends RoutePolicyPrefixSet {

  private final String _name;

  public RoutePolicyPrefixSetName(String name) {
    _name = name;
  }

  public String getName() {
    return _name;
  }

  @Override
  public @Nullable PrefixSetExpr toPrefixSetExpr(
      CiscoXrConfiguration cc, Configuration c, Warnings w) {
    String name = cc.resolvePrefixSetName(_name);
    if (!cc.getPrefixLists().containsKey(name)) {
      return null;
    }
    return new NamedPrefixSet(name);
  }
}
