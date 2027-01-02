package org.batfish.dataplane.rib;

import static org.batfish.datamodel.bgp.MedComparisonScope.ALWAYS;
import static org.batfish.datamodel.bgp.MedComparisonScope.NEIGHBOR_AS;
import static org.batfish.datamodel.bgp.MedComparisonScope.NEIGHBOR_AS_OR_CONFEDERATION;
import static org.batfish.datamodel.bgp.MedComparisonScope.NEIGHBOR_AS_OR_CONFEDERATION_OR_SUB_AS;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.AsSet;
import org.batfish.datamodel.BgpTieBreaker;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.MultipathEquivalentAsPathMatchMode;
import org.batfish.datamodel.OriginMechanism;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.ReceivedFrom;
import org.batfish.datamodel.ReceivedFromInterface;
import org.batfish.datamodel.ReceivedFromIp;
import org.batfish.datamodel.ReceivedFromSelf;
import org.batfish.datamodel.ResolutionRestriction;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.bgp.LocalOriginationTypeTieBreaker;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.bgp.NextHopIpTieBreaker;
import org.batfish.datamodel.bgp.community.StandardCommunity;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopIp;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.dataplane.rib.RouteAdvertisement.Reason;
import org.junit.jupiter.api.Test;

/** Tests of {@link BgpRib} */
class BgpRibTest {

  @Test
  void testEvictSamePrefixReceivedFromPathId() {
    Bgpv4Rib bestPathRib =
        new Bgpv4Rib(
            null,
            BgpTieBreaker.ROUTER_ID,
            999,
            MultipathEquivalentAsPathMatchMode.PATH_LENGTH,
            false,
            MedComparisonScope.NEIGHBOR_AS,
            LocalOriginationTypeTieBreaker.NO_PREFERENCE,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            ResolutionRestriction.alwaysTrue());
    Bgpv4Route.Builder rb =
        Bgpv4Route.builder()
            .setNetwork(Prefix.strict("10.0.0.1/32"))
            .setAdmin(200)
            .setClusterList(ImmutableSet.of(1L))
            .setLocalPreference(100L)
            .setMetric(0)
            .setNextHop(NextHopIp.of(Ip.parse("10.0.0.2")))
            .setOriginatorIp(Ip.parse("10.0.0.2"))
            .setOriginMechanism(OriginMechanism.LEARNED)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("10.0.0.2")))
            .setReceivedFromRouteReflectorClient(true);
    Bgpv4Route rb1 =
        rb.setAsPath(AsPath.ofSingletonAsSets(1L, 21L, 3L))
            .setCommunities(CommunitySet.of(StandardCommunity.of(1, 1)))
            .build();
    Bgpv4Route rb2 =
        rb.setAsPath(AsPath.ofSingletonAsSets(1L, 22L, 3L))
            .setCommunities(CommunitySet.of(StandardCommunity.of(1, 2)))
            .build();
    bestPathRib.mergeRoute(rb1);
    RibDelta<Bgpv4Route> delta = bestPathRib.mergeRouteGetDelta(rb2);
    assertThat(delta, equalTo(RibDelta.builder().remove(rb1, Reason.WITHDRAW).add(rb2).build()));
  }

  @Test
  void testMultipathMergeAndRemove_notMultipath() {
    Bgpv4Rib bgpRib =
        new Bgpv4Rib(
            null,
            BgpTieBreaker.ROUTER_ID,
            1,
            null,
            false,
            MedComparisonScope.NEIGHBOR_AS,
            LocalOriginationTypeTieBreaker.NO_PREFERENCE,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            ResolutionRestriction.alwaysTrue());
    Bgpv4Route.Builder rb = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);

    Bgpv4Route good =
        rb.setLocalPreference(20).setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.1"))).build();
    Bgpv4Route better =
        rb.setLocalPreference(30).setReceivedFrom(ReceivedFromIp.of(Ip.parse("2.2.2.2"))).build();
    Bgpv4Route best =
        rb.setLocalPreference(40).setReceivedFrom(ReceivedFromIp.of(Ip.parse("3.3.3.3"))).build();

    {
      // Merge into empty RIB
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathMergeRouteGetDelta(good);
      RibDelta<Bgpv4Route> expected = RibDelta.adding(good);
      assertThat(delta.getBestPathDelta(), equalTo(expected));
      assertThat(delta.getMultipathDelta(), equalTo(expected));
    }
    {
      // Merge a route that will beat the first route
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathMergeRouteGetDelta(best);
      RibDelta<Bgpv4Route> expected =
          RibDelta.<Bgpv4Route>builder()
              .remove(good, RouteAdvertisement.Reason.REPLACE)
              .add(best)
              .build();
      assertThat(delta.getBestPathDelta(), equalTo(expected));
      assertThat(delta.getMultipathDelta(), equalTo(expected));
    }
    {
      // Merge a route that is not as good
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathMergeRouteGetDelta(better);
      assertThat(delta.getBestPathDelta(), equalTo(RibDelta.empty()));
      assertThat(delta.getMultipathDelta(), equalTo(RibDelta.empty()));
    }
    {
      // Remove non-best route
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathRemoveRouteGetDelta(good);
      assertThat(delta.getBestPathDelta(), equalTo(RibDelta.empty()));
      assertThat(delta.getMultipathDelta(), equalTo(RibDelta.empty()));
    }
    {
      // Remove best route
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathRemoveRouteGetDelta(best);
      RibDelta<Bgpv4Route> expected =
          RibDelta.<Bgpv4Route>builder()
              .remove(best, RouteAdvertisement.Reason.WITHDRAW)
              .add(better)
              .build();
      assertThat(delta.getBestPathDelta(), equalTo(expected));
      assertThat(delta.getMultipathDelta(), equalTo(expected));
    }
    {
      // Remove last route
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathRemoveRouteGetDelta(better);
      RibDelta<Bgpv4Route> expected = RibDelta.of(RouteAdvertisement.withdrawing(better));
      assertThat(delta.getBestPathDelta(), equalTo(expected));
      assertThat(delta.getMultipathDelta(), equalTo(expected));
    }
  }

  @Test
  void testMultipathMerge_order() {
    Bgpv4Route.Builder rb = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    Supplier<Bgpv4Rib> makeRib =
        () ->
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

    Bgpv4Route nh1 =
        rb.setNextHop(NextHopIp.of(Ip.parse("1.1.1.1")))
            .setOriginatorIp(Ip.parse("1.0.0.1"))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.0.0.1")))
            .build();

    Bgpv4Route nh2better =
        rb.setNextHop(NextHopIp.of(Ip.parse("2.2.2.2")))
            .setOriginatorIp(Ip.parse("2.0.0.1"))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("2.0.0.1")))
            .build();

    Bgpv4Route nh2worse =
        rb.setNextHop(NextHopIp.of(Ip.parse("2.2.2.2")))
            .setOriginatorIp(Ip.parse("2.0.0.2"))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("2.0.0.2")))
            .build();

    Bgpv4Route nh3best =
        rb.setNextHop(NextHopIp.of(Ip.parse("3.3.3.3")))
            .setOriginatorIp(Ip.parse("3.0.0.1"))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("3.0.0.1")))
            .setLocalPreference(1000)
            .build();

    {
      Bgpv4Rib rib = makeRib.get();

      rib.mergeRoute(nh1);
      assertThat(rib.getRoutes(), contains(nh1));
      assertThat(rib.getRoutes(Prefix.ZERO), contains(nh1));

      rib.mergeRoute(nh2better);
      assertThat(rib.getRoutes(), containsInAnyOrder(nh1, nh2better));
      assertThat(rib.getRoutes(Prefix.ZERO), containsInAnyOrder(nh1, nh2better));

      assertThat(
          rib.multipathMergeRouteGetDelta(nh2worse).getMultipathDelta(), equalTo(RibDelta.empty()));
      assertThat(rib.getRoutes(), containsInAnyOrder(nh1, nh2better));
      assertThat(rib.getRoutes(Prefix.ZERO), containsInAnyOrder(nh1, nh2better));
    }
    {
      Bgpv4Rib rib = makeRib.get();

      rib.mergeRoute(nh1);
      assertThat(rib.getRoutes(), contains(nh1));
      assertThat(rib.getRoutes(Prefix.ZERO), contains(nh1));

      rib.mergeRoute(nh2worse);
      assertThat(rib.getRoutes(), containsInAnyOrder(nh1, nh2worse));
      assertThat(rib.getRoutes(Prefix.ZERO), containsInAnyOrder(nh1, nh2worse));

      assertThat(
          rib.multipathMergeRouteGetDelta(nh2better).getMultipathDelta(),
          equalTo(RibDelta.builder().remove(nh2worse, Reason.REPLACE).add(nh2better).build()));
      assertThat(rib.getRoutes(), containsInAnyOrder(nh1, nh2better));
      assertThat(rib.getRoutes(Prefix.ZERO), containsInAnyOrder(nh1, nh2better));

      assertThat(
          rib.multipathRemoveRouteGetDelta(nh2better).getMultipathDelta(),
          equalTo(RibDelta.builder().remove(nh2better, Reason.WITHDRAW).add(nh2worse).build()));
      assertThat(rib.getRoutes(), containsInAnyOrder(nh1, nh2worse));
      assertThat(rib.getRoutes(Prefix.ZERO), containsInAnyOrder(nh1, nh2worse));
    }
    {
      Bgpv4Rib rib = makeRib.get();

      rib.mergeRoute(nh2worse);
      assertThat(rib.getRoutes(), contains(nh2worse));
      assertThat(rib.getRoutes(Prefix.ZERO), contains(nh2worse));

      assertThat(
          rib.multipathMergeRouteGetDelta(nh2better).getMultipathDelta(),
          equalTo(RibDelta.builder().remove(nh2worse, Reason.REPLACE).add(nh2better).build()));
      assertThat(rib.getRoutes(), contains(nh2better));
      assertThat(rib.getRoutes(Prefix.ZERO), contains(nh2better));

      assertThat(
          rib.multipathMergeRouteGetDelta(nh3best).getMultipathDelta(),
          equalTo(RibDelta.builder().remove(nh2better, Reason.REPLACE).add(nh3best).build()));
      assertThat(rib.getRoutes(), contains(nh3best));
      assertThat(rib.getRoutes(Prefix.ZERO), contains(nh3best));

      assertThat(
          rib.multipathRemoveRouteGetDelta(nh3best).getMultipathDelta(),
          equalTo(RibDelta.builder().remove(nh3best, Reason.WITHDRAW).add(nh2better).build()));
      assertThat(rib.getRoutes(), contains(nh2better));
      assertThat(rib.getRoutes(Prefix.ZERO), contains(nh2better));
    }
  }

  @Test
  void testMultipathMergeAndRemove_multipath() {
    Bgpv4Rib bgpRib =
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
    Bgpv4Route.Builder rb = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);

    Bgpv4Route good =
        rb.setOriginatorIp(Ip.parse("1.1.1.40"))
            .setNextHop(NextHopIp.of(Ip.parse("1.1.1.40")))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.40")))
            .build();
    Bgpv4Route better =
        rb.setOriginatorIp(Ip.parse("1.1.1.30"))
            .setNextHop(NextHopIp.of(Ip.parse("1.1.1.30")))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.30")))
            .build();
    Bgpv4Route best =
        rb.setOriginatorIp(Ip.parse("1.1.1.20"))
            .setNextHop(NextHopIp.of(Ip.parse("1.1.1.20")))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.20")))
            .build();
    {
      // Merge into empty RIB
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathMergeRouteGetDelta(good);
      RibDelta<Bgpv4Route> expected = RibDelta.adding(good);
      assertThat(delta.getBestPathDelta(), equalTo(expected));
      assertThat(delta.getMultipathDelta(), equalTo(expected));
    }
    {
      // Merge an equally good route that replaces the best path
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathMergeRouteGetDelta(best);
      RibDelta<Bgpv4Route> expectedBestPath =
          RibDelta.<Bgpv4Route>builder()
              .remove(good, RouteAdvertisement.Reason.REPLACE)
              .add(best)
              .build();
      // Good route is still multipath-best, so should not be removed in multipath delta
      RibDelta<Bgpv4Route> expectedMultipath = RibDelta.adding(best);
      assertThat(delta.getBestPathDelta(), equalTo(expectedBestPath));
      assertThat(delta.getMultipathDelta(), equalTo(expectedMultipath));
    }
    {
      // Merge an equally good route that does not replace the best path
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathMergeRouteGetDelta(better);
      assertThat(delta.getBestPathDelta(), equalTo(RibDelta.empty()));
      assertThat(delta.getMultipathDelta(), equalTo(RibDelta.adding(better)));
    }
    {
      // Remove non-best route
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathRemoveRouteGetDelta(good);
      assertThat(delta.getBestPathDelta(), equalTo(RibDelta.empty()));
      assertThat(
          delta.getMultipathDelta(), equalTo(RibDelta.of(RouteAdvertisement.withdrawing(good))));
    }
    {
      // Remove best route
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathRemoveRouteGetDelta(best);
      RibDelta<Bgpv4Route> expectedBestPath =
          RibDelta.<Bgpv4Route>builder()
              .remove(best, RouteAdvertisement.Reason.WITHDRAW)
              .add(better)
              .build();
      RibDelta<Bgpv4Route> expectedMultipath = RibDelta.of(RouteAdvertisement.withdrawing(best));
      assertThat(delta.getBestPathDelta(), equalTo(expectedBestPath));
      assertThat(delta.getMultipathDelta(), equalTo(expectedMultipath));
    }
    {
      // Remove last route
      BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathRemoveRouteGetDelta(better);
      RibDelta<Bgpv4Route> expected = RibDelta.of(RouteAdvertisement.withdrawing(better));
      assertThat(delta.getBestPathDelta(), equalTo(expected));
      assertThat(delta.getMultipathDelta(), equalTo(expected));
    }
  }

  /** Asserts {@link BgpRib#shouldCompareMed} gives {@code expected} in both argument orders. */
  private static void assertShouldCompareMed(
      MedComparisonScope scope, AsPath lhs, AsPath rhs, boolean expected) {
    assertThat(BgpRib.shouldCompareMed(scope, lhs, rhs), equalTo(expected));
    assertThat(BgpRib.shouldCompareMed(scope, rhs, lhs), equalTo(expected));
  }

  @Test
  void testShouldCompareMed() {
    AsPath empty = AsPath.empty();
    AsPath as1 = AsPath.ofSingletonAsSets(1L, 2L);
    AsPath as1Other = AsPath.ofSingletonAsSets(1L, 3L, 4L);
    AsPath as5 = AsPath.ofSingletonAsSets(5L, 2L);
    AsPath confedThenAs1 = AsPath.ofAsSets(AsSet.confed(65001L), AsSet.of(1L), AsSet.of(2L));
    AsPath confedOnly = AsPath.ofAsSets(AsSet.confed(65001L));
    AsPath otherConfedOnly = AsPath.ofAsSets(AsSet.confed(65002L));
    AsPath asSetFirst = AsPath.ofAsSets(AsSet.of(1L, 5L), AsSet.of(2L));
    AsPath subAs1ThenAs1 = AsPath.ofAsSets(AsSet.confed(65001L), AsSet.of(1L));
    AsPath subAs1ThenAs5 = AsPath.ofAsSets(AsSet.confed(65001L), AsSet.of(5L));
    AsPath subAs2ThenAs5 = AsPath.ofAsSets(AsSet.confed(65002L), AsSet.of(5L));
    // An AS_CONFED_SET first: no single first confederation sub-AS
    AsPath confedSetThenAs1 = AsPath.ofAsSets(AsSet.confed(65001L, 65002L), AsSet.of(1L));
    AsPath confedSetThenAs5 = AsPath.ofAsSets(AsSet.confed(65001L, 65002L), AsSet.of(5L));

    for (MedComparisonScope scope : MedComparisonScope.values()) {
      if (scope == ALWAYS) {
        continue;
      }
      assertShouldCompareMed(scope, as1, as1Other, true);
      assertShouldCompareMed(scope, as1, as5, false);
      // Confederation segments are skipped
      assertShouldCompareMed(scope, confedThenAs1, as1, true);
      assertShouldCompareMed(scope, confedSetThenAs1, as1, true);
      assertShouldCompareMed(scope, empty, as1, false);
      assertShouldCompareMed(scope, confedOnly, as1, false);
      // A leading AS_SET has no single neighboring AS
      assertShouldCompareMed(scope, asSetFirst, asSetFirst, false);
      assertShouldCompareMed(scope, asSetFirst, as1, false);
      assertShouldCompareMed(scope, subAs1ThenAs1, subAs2ThenAs5, false);
    }

    // Routes originated within the local AS
    assertShouldCompareMed(NEIGHBOR_AS, empty, empty, true);
    assertShouldCompareMed(NEIGHBOR_AS_OR_CONFEDERATION, empty, empty, true);

    // Paths with no AS outside the local confederation
    assertShouldCompareMed(NEIGHBOR_AS, confedOnly, otherConfedOnly, false);
    assertShouldCompareMed(NEIGHBOR_AS, empty, confedOnly, false);
    assertShouldCompareMed(NEIGHBOR_AS_OR_CONFEDERATION, confedOnly, otherConfedOnly, true);
    assertShouldCompareMed(NEIGHBOR_AS_OR_CONFEDERATION, empty, confedOnly, true);
    assertShouldCompareMed(
        NEIGHBOR_AS_OR_CONFEDERATION_OR_SUB_AS, confedOnly, otherConfedOnly, true);

    // Paths that begin with the same confederation sub-AS, but have different neighboring ASes
    assertShouldCompareMed(NEIGHBOR_AS, subAs1ThenAs1, subAs1ThenAs5, false);
    assertShouldCompareMed(NEIGHBOR_AS_OR_CONFEDERATION, subAs1ThenAs1, subAs1ThenAs5, false);
    assertShouldCompareMed(
        NEIGHBOR_AS_OR_CONFEDERATION_OR_SUB_AS, subAs1ThenAs1, subAs1ThenAs5, true);
    // A leading AS_CONFED_SET is not a single sub-AS
    assertShouldCompareMed(
        NEIGHBOR_AS_OR_CONFEDERATION_OR_SUB_AS, confedSetThenAs1, confedSetThenAs5, false);

    assertShouldCompareMed(ALWAYS, as1, as5, true);
    assertShouldCompareMed(ALWAYS, asSetFirst, empty, true);
  }

  @Test
  void testMultipathMerge_bestPathReplacedByWorseRouteFromSameNeighbor() {
    // https://github.com/batfish/batfish/issues/10549
    Bgpv4Rib bgpRib =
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
    Bgpv4Route.Builder rb = Bgpv4Route.testBuilder().setNetwork(Prefix.parse("10.0.0.0/24"));
    Bgpv4Route fromA =
        rb.setOriginatorIp(Ip.parse("1.0.0.1"))
            .setNextHop(NextHopIp.of(Ip.parse("1.0.0.1")))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.0.0.1")))
            .setLocalPreference(100)
            .build();
    Bgpv4Route fromBOld =
        rb.setOriginatorIp(Ip.parse("2.0.0.1"))
            .setNextHop(NextHopIp.of(Ip.parse("2.0.0.1")))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("2.0.0.1")))
            .setLocalPreference(200)
            .build();
    // Same neighbor, worse than fromA only by router ID tie-break.
    Bgpv4Route fromBNew = rb.setLocalPreference(100).build();

    bgpRib.mergeRoute(fromA);
    bgpRib.mergeRoute(fromBOld);
    assertThat(bgpRib.getBestPathRoutes(), contains(fromBOld));

    // fromBNew evicts fromBOld without a withdrawal, and fromA becomes the best path.
    BgpRib.MultipathRibDelta<Bgpv4Route> delta = bgpRib.multipathMergeRouteGetDelta(fromBNew);
    assertThat(bgpRib.getBestPathRoutes(), contains(fromA));
    assertThat(
        delta.getBestPathDelta(),
        equalTo(
            RibDelta.<Bgpv4Route>builder().remove(fromBOld, Reason.REPLACE).add(fromA).build()));
    assertThat(
        delta.getMultipathDelta(),
        equalTo(
            RibDelta.<Bgpv4Route>builder()
                .remove(fromBOld, Reason.WITHDRAW)
                .add(fromA)
                .add(fromBNew)
                .build()));
  }

  @Test
  void testBestPathComparator() {
    BgpRib<Bgpv4Route> rib =
        new Bgpv4Rib(
            null,
            BgpTieBreaker.ROUTER_ID,
            1,
            null,
            false,
            MedComparisonScope.NEIGHBOR_AS,
            LocalOriginationTypeTieBreaker.NO_PREFERENCE,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            ResolutionRestriction.alwaysTrue());
    Bgpv4Route.Builder rb =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.ZERO)
            .setNextHop(NextHopDiscard.instance())
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.IBGP);
    /*
    Create routes to compare. With non-ARRIVAL_ORDER tiebreaker, preference should be:
    1. Lowest originator IP
    2. Shortest cluster list
    3. Best ReceivedFrom
    4. Lowest path-id (null considered lowest)
    */
    List<Ip> decreasingIps = ImmutableList.of(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.0"));
    List<Set<Long>> decreasingLengthClusterLists =
        ImmutableList.of(ImmutableSet.of(1L), ImmutableSet.of());
    List<Integer> decreasingPathIds = Arrays.asList(2, 1, null);
    List<Bgpv4Route> ordered = new ArrayList<>();
    for (Ip originatorIp : decreasingIps) {
      rb.setOriginatorIp(originatorIp);
      for (Set<Long> clusterList : decreasingLengthClusterLists) {
        rb.setClusterList(clusterList);
        for (Ip receivedFromIp : decreasingIps) {
          rb.setReceivedFrom(ReceivedFromIp.of(receivedFromIp));
          for (Integer pathId : decreasingPathIds) {
            ordered.add(rb.setPathId(pathId).build());
          }
        }
      }
    }

    for (int i = 0; i < ordered.size(); i++) {
      for (int j = 0; j < ordered.size(); j++) {
        assertThat(
            String.format("i=%d lhs=%s j=%d rhs=%s", i, ordered.get(i), j, ordered.get(j)),
            Integer.signum(rib.bestPathComparator(ordered.get(i), (ordered.get(j)))),
            equalTo(Integer.signum(i - j)));
      }
    }
  }

  @Test
  void testBestPathComparatorClusterListLength() {
    BgpRib<Bgpv4Route> rib =
        new Bgpv4Rib(
            null,
            BgpTieBreaker.CLUSTER_LIST_LENGTH,
            1,
            null,
            false,
            MedComparisonScope.NEIGHBOR_AS,
            LocalOriginationTypeTieBreaker.NO_PREFERENCE,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            ResolutionRestriction.alwaysTrue());
    Bgpv4Route.Builder rb =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.ZERO)
            .setNextHop(NextHopDiscard.instance())
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.IBGP);
    Bgpv4Route shorterClusterList =
        rb.setClusterList(ImmutableSet.of(1L))
            .setOriginatorIp(Ip.parse("10.255.0.9"))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("10.0.2.1")))
            .build();
    Bgpv4Route lowerOriginatorId =
        rb.setClusterList(ImmutableSet.of(1L, 2L))
            .setOriginatorIp(Ip.parse("10.255.0.1"))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("10.0.1.1")))
            .build();

    assertThat(rib.bestPathComparator(shorterClusterList, lowerOriginatorId), equalTo(1));
  }

  @Test
  void testCompareReceivedFrom() {
    // Preference order:
    //  1. Lowest receivedFromIp
    //  2. Best ReceivedFrom subtype (least -> most preferred: Interface, Ip, Self)
    //  3. String comparison on ReceivedFromInterface if applicable

    // r1 and r2 break tie on ReceivedFrom subtype
    ReceivedFrom r1 = ReceivedFromInterface.of("foo1", Ip.parse("169.254.0.2"));
    ReceivedFrom r2 = ReceivedFromIp.of(Ip.parse("169.254.0.2"));

    // r3 and r4 break tie on interface name
    ReceivedFrom r3 = ReceivedFromInterface.of("foo1", Ip.parse("169.254.0.1"));
    ReceivedFrom r4 = ReceivedFromInterface.of("foo2", Ip.parse("169.254.0.1"));

    // lowest IP so far
    ReceivedFrom r5 = ReceivedFromIp.of(Ip.parse("10.0.0.1"));
    // always lowest IP
    ReceivedFrom r6 = ReceivedFromSelf.instance();
    List<ReceivedFrom> ordered = ImmutableList.of(r1, r2, r3, r4, r5, r6);
    for (int i = 0; i < ordered.size(); i++) {
      for (int j = 0; j < ordered.size(); j++) {
        assertThat(
            String.format("i=%d lhs=%s j=%d rhs=%s", i, ordered.get(i), j, ordered.get(j)),
            Integer.signum(BgpRib.compareReceivedFrom(ordered.get(i), (ordered.get(j)))),
            equalTo(Integer.signum(i - j)));
      }
    }
  }

  @Test
  void testBestPathComparator_ClusterListAsIgpCost() {
    BgpRib<Bgpv4Route> rib =
        new Bgpv4Rib(
            null,
            BgpTieBreaker.ROUTER_ID,
            1,
            null,
            true,
            MedComparisonScope.NEIGHBOR_AS,
            LocalOriginationTypeTieBreaker.NO_PREFERENCE,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            ResolutionRestriction.alwaysTrue());
    Bgpv4Route.Builder rb =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.ZERO)
            .setNextHop(NextHopDiscard.instance())
            .setOriginType(OriginType.IGP)
            .setOriginatorIp(Ip.ZERO)
            .setProtocol(RoutingProtocol.IBGP);
    /*
    Create routes to compare. With non-ARRIVAL_ORDER tiebreaker, preference should be:
        1. Shortest Cluster List
        2. Lowest originator IP
        3. Lowest receivedFromIp
    */
    List<Ip> decreasingIps = ImmutableList.of(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.0"));
    List<Set<Long>> decreasingLengthClusterLists =
        ImmutableList.of(ImmutableSet.of(1L, 2L), ImmutableSet.of(1L), ImmutableSet.of());
    List<Bgpv4Route> ordered = new ArrayList<>();
    for (Set<Long> clusterList : decreasingLengthClusterLists) {
      rb.setClusterList(clusterList);
      for (Ip originatorIp : decreasingIps) {
        rb.setOriginatorIp(originatorIp);
        for (Ip receivedFromIp : decreasingIps) {
          ordered.add(rb.setReceivedFrom(ReceivedFromIp.of(receivedFromIp)).build());
        }
      }
    }

    for (int i = 0; i < ordered.size(); i++) {
      for (int j = 0; j < ordered.size(); j++) {
        assertThat(
            Integer.signum(rib.comparePreference(ordered.get(i), (ordered.get(j)))),
            equalTo(Integer.signum(i - j)));
      }
    }
  }

  @Test
  void testBestPathComparator_Default() {
    BgpRib<Bgpv4Route> rib =
        new Bgpv4Rib(
            null,
            BgpTieBreaker.ROUTER_ID,
            1,
            null,
            false,
            MedComparisonScope.NEIGHBOR_AS,
            LocalOriginationTypeTieBreaker.NO_PREFERENCE,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            ResolutionRestriction.alwaysTrue());
    Bgpv4Route.Builder rb =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.ZERO)
            .setNextHop(NextHopDiscard.instance())
            .setOriginType(OriginType.IGP)
            .setOriginatorIp(Ip.ZERO)
            .setProtocol(RoutingProtocol.IBGP);
    /*
    Create routes to compare. With non-ARRIVAL_ORDER tiebreaker, preference should be:
        1. Lowest originator IP
        2. Shortest Cluster List
        3. Lowest receivedFromIp
    */
    List<Ip> decreasingIps = ImmutableList.of(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.0"));
    List<Set<Long>> decreasingLengthClusterLists =
        ImmutableList.of(ImmutableSet.of(1L, 2L), ImmutableSet.of(1L), ImmutableSet.of());
    List<Bgpv4Route> ordered = new ArrayList<>();

    for (Ip originatorIp : decreasingIps) {
      rb.setOriginatorIp(originatorIp);
      for (Set<Long> clusterList : decreasingLengthClusterLists) {
        rb.setClusterList(clusterList);
        for (Ip receivedFromIp : decreasingIps) {
          ordered.add(rb.setReceivedFrom(ReceivedFromIp.of(receivedFromIp)).build());
        }
      }
    }

    for (int i = 0; i < ordered.size(); i++) {
      for (int j = 0; j < ordered.size(); j++) {
        assertThat(
            Integer.signum(rib.comparePreference(ordered.get(i), (ordered.get(j)))),
            equalTo(Integer.signum(i - j)));
      }
    }
  }

  @Test
  void testArrivalOrderRemovesBackupRoutesToo() {
    Bgpv4Rib bestPathRib =
        new Bgpv4Rib(
            null,
            BgpTieBreaker.ARRIVAL_ORDER,
            999,
            MultipathEquivalentAsPathMatchMode.PATH_LENGTH,
            false,
            MedComparisonScope.NEIGHBOR_AS,
            LocalOriginationTypeTieBreaker.NO_PREFERENCE,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
            ResolutionRestriction.alwaysTrue());

    Bgpv4Route best =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.ZERO)
            .setNextHop(NextHopDiscard.instance())
            .setLocalPreference(1000L)
            .setOriginType(OriginType.IGP)
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.1")))
            .setProtocol(RoutingProtocol.IBGP)
            .build();
    Bgpv4Route worse =
        best.toBuilder()
            .setLocalPreference(best.getLocalPreference() - 5)
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.2")))
            .build();

    // SETUP, tested for setup correctly.
    // 1. Insert best and make sure it's best.
    bestPathRib.mergeRoute(best);
    assertThat(bestPathRib.getRoutes(), contains(best));
    assertThat(bestPathRib.getArrivalTimeForTesting(), aMapWithSize(1));
    // 2. Insert worse and make sure it's not best.
    bestPathRib.mergeRoute(worse);
    assertThat(bestPathRib.getRoutes(), contains(best));
    assertThat(bestPathRib.getArrivalTimeForTesting(), aMapWithSize(2));

    // TEST
    bestPathRib.removeRoute(worse);
    assertThat(bestPathRib.getRoutes(), contains(best));
    assertThat(bestPathRib.getArrivalTimeForTesting(), aMapWithSize(1));
    assertThat(bestPathRib.getArrivalTimeForTesting(), hasKey(best));
  }

  private static Bgpv4Rib bestPathRib() {
    return new Bgpv4Rib(
        null,
        BgpTieBreaker.ROUTER_ID,
        1,
        null,
        false,
        MedComparisonScope.NEIGHBOR_AS,
        LocalOriginationTypeTieBreaker.NO_PREFERENCE,
        NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
        NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP,
        ResolutionRestriction.alwaysTrue());
  }

  @Test
  void testGetBestPathRoutes_sameInstanceWhenUnchanged() {
    Bgpv4Rib rib = bestPathRib();
    assertSame(rib.getBestPathRoutes(), rib.getBestPathRoutes());

    rib.mergeRoute(Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO).build());
    Set<Bgpv4Route> first = rib.getBestPathRoutes();
    assertSame(first, rib.getBestPathRoutes());
  }

  @Test
  void testGetBestPathRoutes_newBestPath() {
    Bgpv4Rib rib = bestPathRib();
    Bgpv4Route.Builder rb = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    Bgpv4Route good =
        rb.setLocalPreference(20).setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.1"))).build();
    Bgpv4Route best =
        rb.setLocalPreference(40).setReceivedFrom(ReceivedFromIp.of(Ip.parse("3.3.3.3"))).build();
    Bgpv4Route otherPrefix = rb.setNetwork(Prefix.parse("10.0.0.0/8")).build();

    rib.mergeRoute(good);
    assertThat(rib.getBestPathRoutes(), contains(good));

    // A better path for the same prefix replaces it
    rib.mergeRoute(best);
    assertThat(rib.getBestPathRoutes(), contains(best));

    // A path for a new prefix is added
    rib.mergeRoute(otherPrefix);
    assertThat(rib.getBestPathRoutes(), containsInAnyOrder(best, otherPrefix));
  }

  @Test
  void testGetBestPathRoutes_worsePathLeavesBestPathUnchanged() {
    Bgpv4Rib rib = bestPathRib();
    Bgpv4Route.Builder rb = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    Bgpv4Route best =
        rb.setLocalPreference(40).setReceivedFrom(ReceivedFromIp.of(Ip.parse("3.3.3.3"))).build();
    Bgpv4Route worse =
        rb.setLocalPreference(20).setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.1"))).build();

    rib.mergeRoute(best);
    Set<Bgpv4Route> before = rib.getBestPathRoutes();

    rib.mergeRoute(worse);
    Set<Bgpv4Route> after = rib.getBestPathRoutes();
    assertThat(after, equalTo(before));
    assertThat(after, contains(best));

    // Removing the worse path also leaves the best path unchanged
    rib.removeRoute(worse);
    assertThat(rib.getBestPathRoutes(), equalTo(before));
  }

  @Test
  void testGetBestPathRoutes_removeBestPath() {
    Bgpv4Rib rib = bestPathRib();
    Bgpv4Route.Builder rb = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    Bgpv4Route best =
        rb.setLocalPreference(40).setReceivedFrom(ReceivedFromIp.of(Ip.parse("3.3.3.3"))).build();
    Bgpv4Route worse =
        rb.setLocalPreference(20).setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.1"))).build();

    rib.mergeRoute(best);
    rib.mergeRoute(worse);
    assertThat(rib.getBestPathRoutes(), contains(best));

    // The runner-up takes over
    rib.removeRoute(best);
    assertThat(rib.getBestPathRoutes(), contains(worse));

    // Removing the last path for the prefix leaves no best path
    rib.removeRoute(worse);
    assertThat(rib.getBestPathRoutes(), empty());
  }

  @Test
  void testGetBestPathRoutes_returnedSetIsNotMutatedLater() {
    Bgpv4Rib rib = bestPathRib();
    Bgpv4Route.Builder rb = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    Bgpv4Route good =
        rb.setLocalPreference(20).setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.1"))).build();
    Bgpv4Route best =
        rb.setLocalPreference(40).setReceivedFrom(ReceivedFromIp.of(Ip.parse("3.3.3.3"))).build();

    rib.mergeRoute(good);
    Set<Bgpv4Route> held = rib.getBestPathRoutes();

    rib.mergeRoute(best);
    rib.removeRoute(good);
    assertThat(rib.getBestPathRoutes(), contains(best));
    assertThat(held, contains(good));
  }

  @Test
  void testBestPathRoutes_severalRoutesForAPrefix() {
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
    Bgpv4Route.Builder rb = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    Bgpv4Route good =
        rb.setOriginatorIp(Ip.parse("1.1.1.40"))
            .setNextHop(NextHopIp.of(Ip.parse("1.1.1.40")))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.40")))
            .build();
    Bgpv4Route best =
        rb.setOriginatorIp(Ip.parse("1.1.1.20"))
            .setNextHop(NextHopIp.of(Ip.parse("1.1.1.20")))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.20")))
            .build();
    // Worse than good and with its next hop, so while good is there this route is not among the
    // RIB's routes and merging it makes no delta.
    Bgpv4Route goodNextHop =
        rb.setOriginatorIp(Ip.parse("1.1.1.50"))
            .setNextHop(NextHopIp.of(Ip.parse("1.1.1.40")))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.50")))
            .build();
    Bgpv4Route otherPrefix = rb.setNetwork(Prefix.parse("10.0.0.0/8")).build();

    assertThat(rib.getNumBestPathRoutes(), equalTo(0));

    rib.mergeRoute(good);
    assertThat(rib.getBestPathRoutes(), contains(good));
    assertThat(rib.getNumBestPathRoutes(), equalTo(1));

    assertThat(rib.mergeRouteGetDelta(goodNextHop), equalTo(RibDelta.empty()));
    assertThat(rib.getBestPathRoutes(), contains(good));
    assertThat(rib.getNumBestPathRoutes(), equalTo(1));

    rib.mergeRoute(best);
    assertThat(rib.getBestPathRoutes(), contains(best));
    assertThat(rib.getNumBestPathRoutes(), equalTo(1));

    rib.mergeRoute(otherPrefix);
    assertThat(rib.getBestPathRoutes(), containsInAnyOrder(best, otherPrefix));
    assertThat(rib.getNumBestPathRoutes(), equalTo(2));

    // Back down to one route for the prefix, and then none
    rib.removeRoute(best);
    assertThat(rib.getBestPathRoutes(), containsInAnyOrder(good, otherPrefix));
    rib.removeRoute(good);
    assertThat(rib.getBestPathRoutes(), containsInAnyOrder(goodNextHop, otherPrefix));
    assertThat(rib.getNumBestPathRoutes(), equalTo(2));
    rib.removeRoute(goodNextHop);
    assertThat(rib.getBestPathRoutes(), contains(otherPrefix));
    assertThat(rib.getNumBestPathRoutes(), equalTo(1));
    rib.removeRoute(otherPrefix);
    assertThat(rib.getBestPathRoutes(), empty());
    assertThat(rib.getNumBestPathRoutes(), equalTo(0));
  }
}
