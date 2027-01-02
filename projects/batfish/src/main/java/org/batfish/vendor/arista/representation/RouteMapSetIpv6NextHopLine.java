package org.batfish.vendor.arista.representation;

import java.util.List;
import javax.annotation.Nonnull;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.routing_policy.statement.Statement;

/** {@code set ipv6 next-hop <address>}. */
public final class RouteMapSetIpv6NextHopLine extends RouteMapSetLine {

  private final @Nonnull Ip6 _nextHop;

  public RouteMapSetIpv6NextHopLine(@Nonnull Ip6 nextHop) {
    _nextHop = nextHop;
  }

  @Override
  public void applyTo(
      List<Statement> statements, AristaConfiguration cc, Configuration c, Warnings w) {
    // IPv6 is not converted.
  }

  public @Nonnull Ip6 getNextHop() {
    return _nextHop;
  }
}
