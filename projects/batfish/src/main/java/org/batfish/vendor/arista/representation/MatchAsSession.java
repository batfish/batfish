package org.batfish.vendor.arista.representation;

import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.LongSpace;
import org.batfish.datamodel.routing_policy.Environment.Direction;

/**
 * The BGP neighbor use of a route-map, which determines what {@code match as} compares against.
 *
 * <p>The values here are known at conversion, so a route-map with {@code match as} is converted
 * separately for each distinct use.
 */
@ParametersAreNonnullByDefault
record MatchAsSession(
    Direction direction, @Nonnull LongSpace remoteAsns, long localAs, long routerAs) {

  static @Nonnull MatchAsSession in(LongSpace remoteAsns, long localAs, long routerAs) {
    return new MatchAsSession(Direction.IN, remoteAsns, localAs, routerAs);
  }

  static @Nonnull MatchAsSession out(LongSpace remoteAsns, long localAs, long routerAs) {
    return new MatchAsSession(Direction.OUT, remoteAsns, localAs, routerAs);
  }

  /** Returns the name of the routing policy that applies {@code routeMapName} to this use. */
  @Nonnull
  String routingPolicyName(String routeMapName) {
    // Import depends only on the remote AS, and export only on the local AS.
    return direction == Direction.IN
        ? String.format("~%s~MATCH_AS_IN:%s~", routeMapName, remoteAsns)
        : String.format("~%s~MATCH_AS_OUT:%d~", routeMapName, localAs);
  }
}
