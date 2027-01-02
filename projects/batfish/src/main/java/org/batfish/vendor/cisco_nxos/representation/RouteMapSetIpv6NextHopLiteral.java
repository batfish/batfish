package org.batfish.vendor.cisco_nxos.representation;

import com.google.common.collect.ImmutableList;
import java.util.List;
import javax.annotation.Nonnull;
import org.batfish.datamodel.Ip6;

/** A {@link RouteMapSetIpv6NextHop} to the given IPv6 address(es). */
public final class RouteMapSetIpv6NextHopLiteral implements RouteMapSetIpv6NextHop {

  private final @Nonnull List<Ip6> _nextHops;

  public RouteMapSetIpv6NextHopLiteral(Iterable<Ip6> nextHops) {
    _nextHops = ImmutableList.copyOf(nextHops);
  }

  public @Nonnull List<Ip6> getNextHops() {
    return _nextHops;
  }
}
