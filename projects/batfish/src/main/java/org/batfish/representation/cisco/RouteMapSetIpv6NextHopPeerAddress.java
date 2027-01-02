package org.batfish.representation.cisco;

import java.util.List;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.statement.Statement;

/** {@code set ipv6 next-hop peer-address}. */
public final class RouteMapSetIpv6NextHopPeerAddress extends RouteMapSetLine {

  @Override
  public void applyTo(
      List<Statement> statements, CiscoConfiguration cc, Configuration c, Warnings w) {
    // IPv6 is not converted.
  }
}
