package org.batfish.representation.palo_alto;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** A {@link PolicyRuleMatch} on the route table a route is imported into or exported from. */
public final class PolicyRuleMatchRouteTable implements PolicyRuleMatch {
  public enum RouteTable {
    BOTH,
    MULTICAST,
    UNICAST
  }

  private final @Nonnull RouteTable _routeTable;

  public PolicyRuleMatchRouteTable(RouteTable routeTable) {
    _routeTable = routeTable;
  }

  @Override
  public <T> T accept(PolicyRuleMatchVisitor<T> visitor) {
    return visitor.visitPolicyRuleMatchRouteTable(this);
  }

  public @Nonnull RouteTable getRouteTable() {
    return _routeTable;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof PolicyRuleMatchRouteTable)) {
      return false;
    }
    return _routeTable == ((PolicyRuleMatchRouteTable) o)._routeTable;
  }

  @Override
  public int hashCode() {
    return _routeTable.ordinal();
  }
}
