package org.batfish.datamodel.routing_policy.expr;

import javax.annotation.Nullable;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.EvpnType5Route;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.routing_policy.Environment;
import org.batfish.datamodel.routing_policy.Result;

/**
 * Boolean expression that evaluates whether the route is an EVPN type 5 route that this device
 * originated, as opposed to one it received from a neighbor.
 */
public final class MatchOriginatedEvpnType5Route extends BooleanExpr {

  private static final MatchOriginatedEvpnType5Route INSTANCE = new MatchOriginatedEvpnType5Route();

  public static MatchOriginatedEvpnType5Route instance() {
    return INSTANCE;
  }

  private MatchOriginatedEvpnType5Route() {}

  @Override
  public <T, U> T accept(BooleanExprVisitor<T, U> visitor, U arg) {
    return visitor.visitMatchOriginatedEvpnType5Route(this, arg);
  }

  @Override
  public Result evaluate(Environment environment) {
    AbstractRoute route = environment.getOriginalRoute();
    // An originated type 5 route has no next hop until it is advertised.
    return new Result(
        route instanceof EvpnType5Route && route.getNextHop().equals(NextHopDiscard.instance()));
  }

  @Override
  public boolean equals(@Nullable Object obj) {
    return this == obj || obj instanceof MatchOriginatedEvpnType5Route;
  }

  @Override
  public int hashCode() {
    return 0x5e7f1a2b;
  }
}
