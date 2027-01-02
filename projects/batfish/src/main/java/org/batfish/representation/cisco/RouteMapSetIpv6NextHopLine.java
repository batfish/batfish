package org.batfish.representation.cisco;

import java.util.List;
import javax.annotation.Nonnull;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.routing_policy.statement.Statement;

/** {@code set ipv6 next-hop <address> [<address> ...]}. */
public final class RouteMapSetIpv6NextHopLine extends RouteMapSetLine {

  private final @Nonnull List<Ip6> _nextHops;

  public RouteMapSetIpv6NextHopLine(List<Ip6> nextHops) {
    _nextHops = nextHops;
  }

  @Override
  public void applyTo(
      List<Statement> statements, CiscoConfiguration cc, Configuration c, Warnings w) {
    // IPv6 is not converted.
  }

  /** The next hops in configured order. */
  public @Nonnull List<Ip6> getNextHops() {
    return _nextHops;
  }
}
