package org.batfish.representation.frr;

import java.io.Serializable;
import javax.annotation.Nullable;

/** Configuration for advertising IPv4 unicast routes over L2VPN EVPN in BGP. */
public class BgpL2VpnEvpnIpv4Unicast implements Serializable {

  public BgpL2VpnEvpnIpv4Unicast() {
    this(null);
  }

  public BgpL2VpnEvpnIpv4Unicast(@Nullable String routeMap) {
    _routeMap = routeMap;
  }

  /** The route-map that filters and modifies the advertised routes, if configured. */
  public @Nullable String getRouteMap() {
    return _routeMap;
  }

  private final @Nullable String _routeMap;
}
