package org.batfish.representation.fortios;

import com.google.common.collect.ImmutableSortedSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.SortedSet;
import javax.annotation.Nonnull;
import org.batfish.datamodel.route.nh.NextHop;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopInterface;

public class FortiosRouteConversions {

  public static @Nonnull SortedSet<org.batfish.datamodel.StaticRoute> convertStaticRoutes(
      Collection<StaticRoute> vsRoutes) {
    return vsRoutes.stream()
        .map(FortiosRouteConversions::convertStaticRoute)
        .filter(Optional::isPresent)
        .map(Optional::get)
        .collect(ImmutableSortedSet.toImmutableSortedSet(Comparator.naturalOrder()));
  }

  private static Optional<org.batfish.datamodel.StaticRoute> convertStaticRoute(StaticRoute route) {
    if (!route.getStatusEffective()) {
      return Optional.empty();
    }
    // TODO Should SD-WAN routes be converted? If so how should that affect the VI route?
    NextHop nextHop;
    if (route.getBlackholeEffective()) {
      nextHop = NextHopDiscard.instance();
    } else {
      assert route.getDevice() != null : "Route device must be set during extraction";
      nextHop =
          route.getGateway() == null
              ? NextHopInterface.of(route.getDevice())
              : NextHopInterface.of(route.getDevice(), route.getGateway());
    }
    return Optional.of(
        org.batfish.datamodel.StaticRoute.builder()
            .setNetwork(route.getDstEffective())
            .setNextHop(nextHop)
            .setAdmin(route.getDistanceEffective())
            .build());
  }
}
