package org.batfish.dataplane;

import static org.batfish.datamodel.FlowDisposition.DELIVERED_TO_SUBNET;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasPrefix;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.hasAsPath;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.isEvpnType5RouteThat;
import static org.batfish.datamodel.matchers.HopMatchers.hasNodeName;
import static org.batfish.datamodel.matchers.TraceMatchers.hasDisposition;
import static org.batfish.datamodel.matchers.TraceMatchers.hasHops;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Table;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import org.batfish.common.NetworkSnapshot;
import org.batfish.common.plugin.TracerouteEngine;
import org.batfish.config.Settings;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AnnotatedRoute;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.EvpnRoute;
import org.batfish.datamodel.EvpnType5Route;
import org.batfish.datamodel.Flow;
import org.batfish.datamodel.GenericRib;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Names;
import org.batfish.datamodel.OriginMechanism;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.ReceivedFromSelf;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.bgp.RouteDistinguisher;
import org.batfish.datamodel.flow.Trace;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.routing_policy.Environment.Direction;
import org.batfish.dataplane.ibdp.IncrementalDataPlane;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.main.TestrigText;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** End-to-end dataplane test for testing BGP EVPN Type 5 Route propagation and Traceroute. */
class EvpnType5JuniperTest {

  private static final String TESTRIGS_PREFIX = "org/batfish/dataplane/testrigs/";
  private static final String TESTRIG_NAME = "bgp-evpn-type5-route-test";
  private static final List<String> TESTRIG_NODE_NAMES =
      ImmutableList.of("edge1", "router1", "node2-1", "node1-1");

  @TempDir public File _folder;

  private Batfish loadTestrigAndComputeDataPlane() throws IOException {
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + TESTRIG_NAME, TESTRIG_NODE_NAMES)
                .build(),
            _folder);
    Settings settings = batfish.getSettings();
    settings.setDisableUnrecognized(false);
    settings.setHaltOnConvertError(false);
    settings.setHaltOnParseError(false);
    settings.setThrowOnLexerError(false);
    settings.setThrowOnParserError(false);
    batfish.computeDataPlane(batfish.getSnapshot());
    return batfish;
  }

  @Test
  void testEvpnType5RoutePropagation() throws IOException {
    Batfish batfish = loadTestrigAndComputeDataPlane();
    NetworkSnapshot snapshot = batfish.getSnapshot();

    IncrementalDataPlane dp = (IncrementalDataPlane) batfish.loadDataPlane(snapshot);
    Table<String, String, Set<EvpnRoute<?, ?>>> evpnRoutes = dp.getEvpnRoutes();
    Prefix targetPrefix = Prefix.parse("192.168.99.0/24");

    // edge1 distributes prefix via BGP to router1.TENANT-A (group 'edge')
    // router1.TENANT-A advertises the prefix as EVPN Type 5 route to node2-1
    Set<EvpnRoute<?, ?>> node2Routes = evpnRoutes.get("node2-1", Configuration.DEFAULT_VRF_NAME);
    assertThat(node2Routes, hasItem(isEvpnType5RouteThat(hasPrefix(targetPrefix))));

    // node2-1 redistributes to node1-1 as EVPN
    Set<EvpnRoute<?, ?>> node1Routes = evpnRoutes.get("node1-1", Configuration.DEFAULT_VRF_NAME);
    assertThat(node1Routes, hasItem(isEvpnType5RouteThat(hasPrefix(targetPrefix))));

    // node1-1 installs EVPN Type 5 into its TENANT-A RIB
    Map<String, java.util.SortedMap<String, GenericRib<AnnotatedRoute<AbstractRoute>>>> ribs =
        dp.getRibsForTesting();
    GenericRib<AnnotatedRoute<AbstractRoute>> node1MainRib = ribs.get("node1-1").get("TENANT-A");

    boolean foundInNode1 = false;
    for (AnnotatedRoute<AbstractRoute> route : node1MainRib.getRoutes()) {
      if (route.getNetwork().equals(targetPrefix)) {
        foundInNode1 = true;
        assertThat(route.getRoute().getTag(), equalTo(999L));
      }
    }
    assertTrue(
        foundInNode1,
        String.format("Route %s should be in %s %s", targetPrefix, "node1-1", "TENANT-A"));
  }

  @Test
  void testEvpnType5RoutePropagation_router1() throws IOException {
    Batfish batfish = loadTestrigAndComputeDataPlane();
    NetworkSnapshot snapshot = batfish.getSnapshot();

    IncrementalDataPlane dp = (IncrementalDataPlane) batfish.loadDataPlane(snapshot);
    Prefix targetPrefix = Prefix.parse("192.168.99.0/24");

    Map<String, java.util.SortedMap<String, GenericRib<AnnotatedRoute<AbstractRoute>>>> ribs =
        dp.getRibsForTesting();
    GenericRib<AnnotatedRoute<AbstractRoute>> router1MainRib = ribs.get("router1").get("TENANT-A");

    boolean foundInRouter1 = false;
    for (AnnotatedRoute<AbstractRoute> route : router1MainRib.getRoutes()) {
      if (route.getNetwork().equals(targetPrefix)) {
        foundInRouter1 = true;
      }
    }
    assertTrue(
        foundInRouter1,
        String.format("Route %s should be in %s %s", targetPrefix, "router1", "TENANT-A"));
  }

  @Test
  void testTracerouteNode1ToEdge1() throws IOException {
    Batfish batfish = loadTestrigAndComputeDataPlane();
    NetworkSnapshot snapshot = batfish.getSnapshot();

    TracerouteEngine tracerouteEngine = batfish.getTracerouteEngine(snapshot);

    Flow flow =
        Flow.builder()
            .setIngressNode("node1-1")
            .setIngressInterface("irb.100")
            .setSrcIp(Ip.parse("172.16.100.6"))
            .setDstIp(Ip.parse("192.168.99.10"))
            .build();

    Map<Flow, List<Trace>> tracesMap = tracerouteEngine.computeTraces(ImmutableSet.of(flow), false);
    List<Trace> traces = tracesMap.get(flow);

    assertNotNull(traces);
    assertFalse(traces.isEmpty());

    for (Trace trace : traces) {
      assertThat(trace, hasDisposition(DELIVERED_TO_SUBNET));
      assertThat(
          trace,
          hasHops(contains(hasNodeName("node1-1"), hasNodeName("router1"), hasNodeName("edge1"))));
    }
  }

  @Test
  void testEvpnType5RouteAsPath() throws IOException {
    Batfish batfish = loadTestrigAndComputeDataPlane();
    IncrementalDataPlane dp = (IncrementalDataPlane) batfish.loadDataPlane(batfish.getSnapshot());
    Set<EvpnRoute<?, ?>> routes = dp.getEvpnRoutes().get("node1-1", Configuration.DEFAULT_VRF_NAME);

    // router1 learns 192.168.99.0/24 from edge1 over eBGP in TENANT-A, and prepends its own AS when
    // it advertises it as a type 5 route.
    assertThat(
        routes,
        hasItem(
            isEvpnType5RouteThat(
                allOf(
                    hasPrefix(Prefix.parse("192.168.99.0/24")),
                    hasAsPath(equalTo(AsPath.ofSingletonAsSets(65100L, 65200L)))))));
    // router1's connected routes are not prepended.
    assertThat(
        routes,
        hasItem(
            isEvpnType5RouteThat(
                allOf(
                    hasPrefix(Prefix.parse("10.99.0.0/31")), hasAsPath(equalTo(AsPath.empty()))))));
    // router1's own EVPN RIB holds the route without its AS, which is added only on advertisement.
    assertThat(
        dp.getEvpnRoutes().get("router1", Configuration.DEFAULT_VRF_NAME),
        hasItem(
            isEvpnType5RouteThat(
                allOf(
                    hasPrefix(Prefix.parse("192.168.99.0/24")),
                    hasAsPath(equalTo(AsPath.ofSingletonAsSets(65200L)))))));
    // router1's own BGP route is unchanged.
    assertThat(
        dp.getBgpRoutes().get("router1", "TENANT-A"),
        hasItem(
            allOf(
                hasPrefix(Prefix.parse("192.168.99.0/24")),
                hasAsPath(equalTo(AsPath.ofSingletonAsSets(65200L))))));
  }

  @Test
  void testEvpnPeerExportPolicy() throws IOException {
    // Only an iBGP EVPN session with a local-as other than the router's AS makes Junos prepend.
    assertThat(evpnExport(65100, RoutingProtocol.BGP, RoutingProtocol.BGP, 65200), nullValue());
    AsPath learned = AsPath.ofSingletonAsSets(65200L);
    assertThat(
        evpnExport(65000, RoutingProtocol.BGP, RoutingProtocol.BGP, 65200),
        equalTo(AsPath.ofSingletonAsSets(65100L, 65200L)));
    // Routes redistributed or learned over iBGP are not prepended.
    assertThat(
        evpnExport(65000, RoutingProtocol.BGP, RoutingProtocol.CONNECTED, 65200), equalTo(learned));
    assertThat(
        evpnExport(65000, RoutingProtocol.IBGP, RoutingProtocol.BGP, 65200), equalTo(learned));
    // Nor are routes from the eBGP EVPN neighbor in AS 65002.
    assertThat(
        evpnExport(65000, RoutingProtocol.BGP, RoutingProtocol.BGP, 65002),
        equalTo(AsPath.ofSingletonAsSets(65002L)));
  }

  /**
   * Converts a router in AS 65100 with an iBGP EVPN session using {@code localAs} and an eBGP EVPN
   * session to AS 65002. If the iBGP session's EVPN address family has an export policy of its own,
   * returns the AS path that the policy gives a type 5 route with AS path {@code firstAs}.
   * Otherwise returns {@code null}.
   */
  private @Nullable AsPath evpnExport(
      long localAs, RoutingProtocol protocol, RoutingProtocol srcProtocol, long firstAs)
      throws IOException {
    String config =
        String.join(
            "\n",
            "set system host-name r1",
            "set interfaces lo0 unit 0 family inet address 10.0.0.1/32",
            "set routing-options router-id 10.0.0.1",
            "set routing-options autonomous-system 65100",
            "set protocols bgp group overlay type internal",
            "set protocols bgp group overlay local-address 10.0.0.1",
            // With a local-as equal to the router's AS, the group needs no local-as statement.
            localAs == 65100 ? "" : "set protocols bgp group overlay local-as " + localAs,
            "set protocols bgp group overlay family evpn signaling",
            "set protocols bgp group overlay neighbor 10.0.0.2",
            "set protocols bgp group dci type external",
            "set protocols bgp group dci local-address 10.0.0.1",
            "set protocols bgp group dci family evpn signaling",
            "set protocols bgp group dci neighbor 10.0.0.3 peer-as 65002",
            "set routing-instances T instance-type vrf",
            "set routing-instances T protocols evpn ip-prefix-routes vni 10",
            "");
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder().setConfigurationText(ImmutableMap.of("r1", config)).build(),
            _folder);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get("r1");
    String policy =
        c.getDefaultVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("10.0.0.2"))
            .getEvpnAddressFamily()
            .getExportPolicy();
    if (!policy.equals(
        Names.generatedBgpPeerEvpnExportPolicyName(
            Configuration.DEFAULT_VRF_NAME, "10.0.0.2/32"))) {
      return null;
    }
    EvpnType5Route route =
        EvpnType5Route.builder()
            .setNetwork(Prefix.parse("192.168.99.0/24"))
            .setAsPath(AsPath.ofSingletonAsSets(firstAs))
            .setNextHop(NextHopDiscard.instance())
            .setOriginatorIp(Ip.parse("10.0.0.1"))
            .setOriginMechanism(OriginMechanism.LEARNED)
            .setOriginType(OriginType.IGP)
            .setProtocol(protocol)
            .setReceivedFrom(ReceivedFromSelf.instance())
            .setRouteDistinguisher(RouteDistinguisher.from(1L, 1L))
            .setSrcProtocol(srcProtocol)
            .setVni(10)
            .build();
    // As on export in the data plane, the next hop is not yet set.
    EvpnType5Route.Builder out = route.toBuilder();
    out.clearNextHop();
    c.getRoutingPolicies().get(policy).processBgpRoute(route, out, null, Direction.OUT, null);
    return out.setNextHop(NextHopDiscard.instance()).build().getAsPath();
  }

  @Test
  void testEvpnType5RouteOriginatorIp() throws IOException {
    Batfish batfish = loadTestrigAndComputeDataPlane();
    NetworkSnapshot snapshot = batfish.getSnapshot();

    IncrementalDataPlane dp = (IncrementalDataPlane) batfish.loadDataPlane(snapshot);
    Prefix targetPrefix = Prefix.parse("192.168.99.0/24");

    Map<String, java.util.SortedMap<String, GenericRib<AnnotatedRoute<AbstractRoute>>>> ribs =
        dp.getRibsForTesting();
    GenericRib<AnnotatedRoute<AbstractRoute>> node1MainRib = ribs.get("node1-1").get("TENANT-A");

    Ip originatorIp = null;
    for (AnnotatedRoute<AbstractRoute> route : node1MainRib.getRoutes()) {
      if (route.getNetwork().equals(targetPrefix)
          && route.getRoute() instanceof org.batfish.datamodel.BgpRoute) {
        originatorIp = ((org.batfish.datamodel.BgpRoute<?, ?>) route.getRoute()).getOriginatorIp();
      }
    }

    assertNotNull(originatorIp, "Route should be present and be a BGP route");
    assertNotEquals(Ip.ZERO, originatorIp, "Originator IP should not be 0.0.0.0");

    // We expect the Originator ID to match router1's router ID (172.16.0.100).
    assertThat(originatorIp, org.hamcrest.Matchers.equalTo(Ip.parse("172.16.0.100")));
  }
}
