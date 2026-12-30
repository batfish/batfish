package org.batfish.representation.cisco;

import java.util.Optional;
import javax.annotation.Nonnull;

/**
 * The use a route-map is converted for. IOS applies some {@code match} and {@code set} lines
 * differently depending on the use, so one route-map may convert to a different routing policy for
 * each.
 */
enum RouteMapPolicyType {
  /** Any use without its own type, such as a BGP neighbor's inbound or outbound route-map. */
  DEFAULT,
  /** {@code redistribute} into BGP. */
  BGP_REDISTRIBUTION;

  /** Returns the name of the routing policy for the route-map {@code mapName}. */
  @Nonnull
  String policyName(String mapName) {
    return switch (this) {
      case DEFAULT -> mapName;
      case BGP_REDISTRIBUTION -> "~BGP_REDISTRIBUTION~" + mapName + "~";
    };
  }

  /** Returns the name of the routing policy for one clause of a route-map with {@code continue}. */
  @Nonnull
  String clausePolicyName(RouteMap map, int clauseNumber) {
    String name = CiscoConfiguration.getRouteMapClausePolicyName(map, clauseNumber);
    return switch (this) {
      case DEFAULT -> name;
      case BGP_REDISTRIBUTION -> "~BGP_REDISTRIBUTION" + name;
    };
  }

  /**
   * Returns whether IOS ignores {@code line} in this use, so that a clause is decided by its other
   * {@code match} lines.
   */
  boolean ignores(RouteMapMatchLine line) {
    return switch (this) {
      case DEFAULT -> false;
      case BGP_REDISTRIBUTION ->
          line instanceof RouteMapMatchAsPathAccessListLine
              || line instanceof RouteMapMatchCommunityListLine;
    };
  }

  /**
   * Returns the line that has the effect of {@code line} in this use. Returns {@code line} itself
   * if the use does not change it, and empty if the use ignores it.
   */
  @Nonnull
  Optional<RouteMapSetLine> adapt(RouteMapSetLine line) {
    return switch (this) {
      case DEFAULT -> Optional.of(line);
      case BGP_REDISTRIBUTION -> {
        if (line instanceof RouteMapSetAsPathPrependLine) {
          yield Optional.empty();
        }
        yield Optional.of(
            line instanceof RouteMapSetMetricLine metric ? metric.toBgpRedistributionLine() : line);
      }
    };
  }
}
