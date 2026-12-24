package org.batfish.dataplane.rib;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.testing.EqualsTester;
import java.util.List;
import java.util.stream.Collectors;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.BgpTieBreaker;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.MultipathEquivalentAsPathMatchMode;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.ReceivedFromIp;
import org.batfish.datamodel.ResolutionRestriction;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.StaticRoute;
import org.batfish.datamodel.bgp.LocalOriginationTypeTieBreaker;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.bgp.NextHopIpTieBreaker;
import org.batfish.dataplane.rib.RibDelta.Builder;
import org.batfish.dataplane.rib.RouteAdvertisement.Reason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests for {@link RibDelta} */
class RibDeltaTest {

  private static final int PREFIX_LENGTH = 24;
  private RibDelta.Builder<AbstractRoute> _builder;
  private static final Ip _nextHopIp = Ip.parse("42.42.42.42");

  @BeforeEach
  void setupNewBuilder() {
    _builder = RibDelta.builder();
  }

  /** Check that empty {@link Builder} produces a null delta */
  @Test
  void testBuildEmptyDelta() {
    RibDelta<AbstractRoute> delta = _builder.build();
    assertThat(delta, equalTo(RibDelta.empty()));
  }

  @Test
  void testEquals() {
    Prefix p1 = Prefix.parse("1.1.1.0/24");
    Prefix p2 = Prefix.parse("2.2.2.0/24");
    StaticRoute sr1 =
        StaticRoute.testBuilder()
            .setNetwork(p1)
            .setAdmin(1)
            .setNextHopIp(Ip.parse("2.2.2.2"))
            .build();
    StaticRoute sr2 =
        StaticRoute.testBuilder()
            .setNetwork(p2)
            .setAdmin(1)
            .setNextHopIp(Ip.parse("2.2.2.2"))
            .build();
    StaticRoute sr3 =
        StaticRoute.testBuilder()
            .setNetwork(p2)
            .setAdmin(1)
            .setNextHopIp(Ip.parse("3.3.3.3"))
            .build();
    new EqualsTester()
        .addEqualityGroup(RibDelta.builder().build(), RibDelta.builder().build())
        .addEqualityGroup(
            RibDelta.builder().add(sr1).build(), RibDelta.<StaticRoute>builder().add(sr1).build())
        .addEqualityGroup(RibDelta.builder().remove(sr1, Reason.WITHDRAW).build())
        .addEqualityGroup(RibDelta.builder().remove(sr1, Reason.REPLACE).build())
        .addEqualityGroup(RibDelta.builder().add(sr2))
        .addEqualityGroup(RibDelta.builder().add(sr3))
        .addEqualityGroup(RibDelta.builder().remove(sr2, Reason.WITHDRAW).build())
        .addEqualityGroup(RibDelta.builder().add(sr1).add(sr2).build())
        .addEqualityGroup(RibDelta.builder().add(sr1).remove(sr2, Reason.WITHDRAW).build())
        .addEqualityGroup(new Object())
        .testEquals();
  }

  /** Check {@link Builder} route addition and that duplicate adds get squashed */
  @Test
  void testBuilderAddRoute() {
    StaticRoute route1 =
        StaticRoute.testBuilder()
            .setNetwork(Prefix.create(Ip.parse("1.1.1.0"), PREFIX_LENGTH))
            .setNextHopIp(_nextHopIp)
            .setAdministrativeCost(1)
            .setMetric(0L)
            .setTag(1L)
            .build();
    // Route 2 & 3 should be equal
    StaticRoute route2 =
        StaticRoute.testBuilder()
            .setNetwork(Prefix.create(Ip.parse("2.1.1.0"), PREFIX_LENGTH))
            .setNextHopIp(_nextHopIp)
            .setAdministrativeCost(1)
            .setMetric(0L)
            .setTag(1L)
            .build();
    StaticRoute route3 =
        StaticRoute.testBuilder()
            .setNetwork(Prefix.create(Ip.parse("2.1.1.0"), PREFIX_LENGTH))
            .setNextHopIp(_nextHopIp)
            .setAdministrativeCost(1)
            .setMetric(0L)
            .setTag(1L)
            .build();
    _builder.add(route1);
    _builder.add(route2);

    // Ensure routes are added in order
    RibDelta<AbstractRoute> delta = _builder.build();
    assertThat(delta.getRoutes(), contains(route1, route2));

    // Test that re-adding a route does not change resulting set
    _builder.add(route3);
    delta = _builder.build();
    assertThat(delta.getRoutes(), contains(route1, route2));
  }

  /** Check duplicate removes get squashed */
  @Test
  void testBuilderRemoveRoute() {
    StaticRoute route1 =
        StaticRoute.testBuilder()
            .setNetwork(Prefix.create(Ip.parse("1.1.1.0"), PREFIX_LENGTH))
            .setNextHopIp(_nextHopIp)
            .setAdministrativeCost(1)
            .setMetric(0L)
            .setTag(1L)
            .build();
    // Route 2 & 3 should be equal
    StaticRoute route2 =
        StaticRoute.testBuilder()
            .setNetwork(Prefix.create(Ip.parse("2.1.1.0"), PREFIX_LENGTH))
            .setNextHopIp(_nextHopIp)
            .setAdministrativeCost(1)
            .setMetric(0L)
            .setTag(1L)
            .build();
    StaticRoute route3 =
        StaticRoute.testBuilder()
            .setNetwork(Prefix.create(Ip.parse("2.1.1.0"), PREFIX_LENGTH))
            .setNextHopIp(_nextHopIp)
            .setAdministrativeCost(1)
            .setMetric(0L)
            .setTag(1L)
            .build();
    _builder.remove(route1, Reason.WITHDRAW);
    _builder.remove(route2, Reason.WITHDRAW);

    // Ensure routes are added in order
    RibDelta<AbstractRoute> delta = _builder.build();
    assertThat(delta.getRoutes(), contains(route1, route2));

    // Test that re-removing a route does not change resulting set
    _builder.remove(route3, Reason.WITHDRAW);
    delta = _builder.build();
    assertThat(delta.getRoutes(), contains(route1, route2));
  }

  /** Test that deltas are chained correctly using the {@link RibDelta.Builder#from} function */
  @Test
  void testChainDeltas() {
    Bgpv4Rib rib =
        new Bgpv4Rib(
            null,
            BgpTieBreaker.CLUSTER_LIST_LENGTH,
            null,
            MultipathEquivalentAsPathMatchMode.EXACT_PATH,
            false,
            MedComparisonScope.NEIGHBOR_AS,
            LocalOriginationTypeTieBreaker.NO_PREFERENCE,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            ResolutionRestriction.alwaysTrue());
    Bgpv4Route.Builder routeBuilder = Bgpv4Route.testBuilder();
    routeBuilder
        .setNetwork(Ip.parse("1.1.1.1").toPrefix())
        .setProtocol(RoutingProtocol.IBGP)
        .setOriginType(OriginType.IGP)
        .setOriginatorIp(Ip.parse("7.7.7.7"))
        .setReceivedFrom(ReceivedFromIp.of(Ip.parse("7.7.7.7")))
        .build();
    Bgpv4Route route = routeBuilder.build();
    // Better preference, kicks out route
    routeBuilder.setLocalPreference(route.getLocalPreference() + 1);
    Bgpv4Route betterRoute =
        routeBuilder.setReceivedFrom(ReceivedFromIp.of(Ip.parse("7.7.7.8"))).build();

    // Rib is empty beforehand, merges route, and then replaces it with betterRoute.
    List<RouteAdvertisement<Bgpv4Route>> firstRound =
        RibDelta.<Bgpv4Route>builder()
            .from(rib.mergeRouteGetDelta(route))
            .from(rib.mergeRouteGetDelta(betterRoute))
            .build()
            .stream()
            .collect(Collectors.toList());
    // route was added and withdrawn in the same iteration, does not appear in update.
    assertThat(firstRound, contains(equalTo(new RouteAdvertisement<>(betterRoute))));

    Bgpv4Route bestRoute =
        routeBuilder
            .setLocalPreference(betterRoute.getLocalPreference() + 1)
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("7.7.7.9")))
            .build();
    List<RouteAdvertisement<Bgpv4Route>> secondRound =
        RibDelta.<Bgpv4Route>builder().from(rib.mergeRouteGetDelta(bestRoute)).build().stream()
            .collect(Collectors.toList());
    // betterRoute was replaced by bestRoute, and both show in the delta.
    assertThat(
        secondRound,
        contains(
            equalTo(
                RouteAdvertisement.<Bgpv4Route>builder()
                    .setRoute(betterRoute)
                    .setReason(Reason.REPLACE)
                    .build()),
            equalTo(new RouteAdvertisement<>(bestRoute))));
  }

  /** Test that the routes are exact route matches are removed from the RIB by default */
  @Test
  void testImportRibExactRemoval() {
    Bgpv4Rib rib =
        new Bgpv4Rib(
            null,
            BgpTieBreaker.ROUTER_ID,
            null,
            MultipathEquivalentAsPathMatchMode.EXACT_PATH,
            false,
            MedComparisonScope.NEIGHBOR_AS,
            LocalOriginationTypeTieBreaker.NO_PREFERENCE,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            ResolutionRestriction.alwaysTrue());
    Bgpv4Route r1 =
        Bgpv4Route.testBuilder()
            .setNetwork(Ip.parse("1.1.1.1").toPrefix())
            .setProtocol(RoutingProtocol.IBGP)
            .setOriginType(OriginType.IGP)
            .setOriginatorIp(Ip.parse("7.7.7.7"))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("7.7.7.7")))
            .build();
    Bgpv4Route r2 =
        Bgpv4Route.testBuilder()
            .setNetwork(Ip.parse("1.1.1.1").toPrefix())
            .setProtocol(RoutingProtocol.BGP)
            .setOriginType(OriginType.IGP)
            .setOriginatorIp(Ip.parse("7.7.7.7"))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("7.7.7.7")))
            .build();

    // Setup
    rib.mergeRoute(r1);
    RibDelta<Bgpv4Route> delta =
        RibDelta.<Bgpv4Route>builder().add(r2).remove(r1, Reason.WITHDRAW).build();
    // Test
    RibDelta.importRibDelta(rib, delta);
    // r1 remains due to different protocol
    assertThat(rib.getUnannotatedRoutes(), contains(r2));
  }
}
