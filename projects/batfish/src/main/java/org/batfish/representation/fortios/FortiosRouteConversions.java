package org.batfish.representation.fortios;

import com.google.common.collect.ImmutableSortedSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.SortedSet;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.route.nh.NextHop;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopInterface;

public class FortiosRouteConversions {

  public static @Nonnull SortedSet<org.batfish.datamodel.StaticRoute> convertStaticRoutes(
      Collection<StaticRoute> vsRoutes, Map<String, IpsecPhase1Interface> ipsecPhase1Interfaces) {
    return vsRoutes.stream()
        .map(route -> convertStaticRoute(route, ipsecPhase1Interfaces))
        .filter(Optional::isPresent)
        .map(Optional::get)
        .collect(ImmutableSortedSet.toImmutableSortedSet(Comparator.naturalOrder()));
  }

  private static Optional<org.batfish.datamodel.StaticRoute> convertStaticRoute(
      StaticRoute route, Map<String, IpsecPhase1Interface> ipsecPhase1Interfaces) {
    if (!route.getStatusEffective()) {
      return Optional.empty();
    }
    // TODO Should SD-WAN routes be converted? If so how should that affect the VI route?
    NextHop nextHop;
    if (route.getBlackholeEffective()) {
      nextHop = NextHopDiscard.instance();
    } else {
      assert route.getDevice() != null : "Route device must be set during extraction";
      Ip gateway = toNextHopIp(route.getGateway());
      if (gateway == null) {
        // A route through an IPsec tunnel has the tunnel's remote gateway as its gateway.
        IpsecPhase1Interface phase1 = ipsecPhase1Interfaces.get(route.getDevice());
        gateway = phase1 == null ? null : toNextHopIp(phase1.getRemoteGw());
      }
      nextHop =
          gateway == null
              ? NextHopInterface.of(route.getDevice())
              : NextHopInterface.of(route.getDevice(), gateway);
    }
    return Optional.of(
        org.batfish.datamodel.StaticRoute.builder()
            .setNetwork(route.getDstEffective())
            .setNextHop(nextHop)
            .setAdmin(route.getDistanceEffective())
            .build());
  }

  /** FortiOS uses 0.0.0.0 for an unset gateway. */
  private static @Nullable Ip toNextHopIp(@Nullable Ip gateway) {
    return Ip.ZERO.equals(gateway) ? null : gateway;
  }
}
