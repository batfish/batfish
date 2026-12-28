package org.batfish.representation.cisco;

import com.google.common.collect.ImmutableList;
import java.util.Set;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.CallExpr;
import org.batfish.datamodel.routing_policy.expr.Disjunction;

/**
 * {@code match policy-list}. A route that any of the named {@code deny} {@code ip policy-list}s
 * matches is rejected by the route-map, whatever else the clause matches on. Otherwise, the line
 * matches when any of the named {@code permit} lists does. Undefined lists match nothing.
 */
public class RouteMapMatchPolicyListLine extends RouteMapMatchLine {

  private final Set<String> _listNames;

  public RouteMapMatchPolicyListLine(Set<String> names) {
    _listNames = names;
  }

  public Set<String> getListNames() {
    return _listNames;
  }

  @Override
  public BooleanExpr toBooleanExpr(Configuration c, CiscoConfiguration cc, Warnings w) {
    return matchesAny(cc, LineAction.PERMIT);
  }

  /** Returns whether a route matches any of the named policy lists that have the given action. */
  Disjunction matchesAny(CiscoConfiguration cc, LineAction action) {
    return new Disjunction(
        _listNames.stream()
            .filter(name -> {
              RouteMapClause policyList = cc.getIpPolicyLists().get(name);
              return policyList != null && policyList.getAction() == action;
            })
            .map(name -> new CallExpr(CiscoConfiguration.computeIpPolicyListPolicyName(name)))
            .collect(ImmutableList.toImmutableList()));
  }

  @Override
  public <T> T accept(RouteMapMatchLineVisitor<T> visitor) {
    return visitor.visitRouteMapMatchPolicyListLine(this);
  }
}
