package org.batfish.dataplane.ibdp;

import static com.google.common.collect.MoreCollectors.onlyElement;
import static org.batfish.datamodel.BgpRoute.DEFAULT_LOCAL_PREFERENCE;
import static org.batfish.datamodel.BumTransportMethod.UNICAST_FLOOD_GROUP;
import static org.batfish.datamodel.Configuration.DEFAULT_VRF_NAME;
import static org.batfish.datamodel.OriginType.IGP;
import static org.batfish.datamodel.OriginType.INCOMPLETE;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasAdministrativeCost;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasNextHop;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasPrefix;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasProtocol;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasTag;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.isNonRouting;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.hasAsPath;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.hasCommunities;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.hasOriginType;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.hasWeight;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.isBgpv4RouteThat;
import static org.batfish.datamodel.vxlan.Layer2Vni.testBuilder;
import static org.batfish.dataplane.ibdp.BgpRoutingProcess.evpnRouteToBgpv4Route;
import static org.batfish.dataplane.ibdp.BgpRoutingProcess.initEvpnType3Route;
import static org.batfish.dataplane.ibdp.BgpRoutingProcess.processExternalBgpAdvertisementImport;
import static org.batfish.dataplane.ibdp.BgpRoutingProcess.toEvpnType5Route;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.ImmutableSortedSet;
import com.google.common.collect.Iterables;
import com.google.common.graph.MutableValueGraph;
import com.google.common.graph.ValueGraphBuilder;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AbstractRouteDecorator;
import org.batfish.datamodel.AnnotatedRoute;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpAdvertisement;
import org.batfish.datamodel.BgpAdvertisement.BgpAdvertisementType;
import org.batfish.datamodel.BgpPeerConfig;
import org.batfish.datamodel.BgpPeerConfigId;
import org.batfish.datamodel.BgpProcess;
import org.batfish.datamodel.BgpRoute;
import org.batfish.datamodel.BgpSessionProperties;
import org.batfish.datamodel.BgpVrfLeakConfig;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Bgpv4ToEvpnVrfLeakConfig;
import org.batfish.datamodel.BumTransportMethod;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.ConnectedRoute;
import org.batfish.datamodel.EvpnToBgpv4VrfLeakConfig;
import org.batfish.datamodel.EvpnType3Route;
import org.batfish.datamodel.EvpnType5Route;
import org.batfish.datamodel.GeneratedRoute;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.NetworkConfigurations;
import org.batfish.datamodel.NetworkFactory;
import org.batfish.datamodel.OriginMechanism;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.PrefixRange;
import org.batfish.datamodel.PrefixSpace;
import org.batfish.datamodel.ReceivedFromIp;
import org.batfish.datamodel.ReceivedFromSelf;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.StaticRoute;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.VrfLeakConfig;
import org.batfish.datamodel.bgp.AddressFamily.Type;
import org.batfish.datamodel.bgp.AddressFamilyCapabilities;
import org.batfish.datamodel.bgp.BgpAggregate;
import org.batfish.datamodel.bgp.BgpTopology;
import org.batfish.datamodel.bgp.BgpTopology.EdgeId;
import org.batfish.datamodel.bgp.EvpnAddressFamily;
import org.batfish.datamodel.bgp.Ipv4UnicastAddressFamily;
import org.batfish.datamodel.bgp.Layer2VniConfig;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.bgp.RouteDistinguisher;
import org.batfish.datamodel.bgp.VniConfig;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopInterface;
import org.batfish.datamodel.route.nh.NextHopVrf;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.expr.BgpPeerAddressNextHop;
import org.batfish.datamodel.routing_policy.expr.DestinationNetwork;
import org.batfish.datamodel.routing_policy.expr.ExplicitPrefixSet;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.LiteralOrigin;
import org.batfish.datamodel.routing_policy.expr.MatchPrefixSet;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.SetLocalPreference;
import org.batfish.datamodel.routing_policy.statement.SetNextHop;
import org.batfish.datamodel.routing_policy.statement.SetOrigin;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.batfish.datamodel.vxlan.Layer2Vni;
import org.batfish.dataplane.rib.Bgpv4Rib;
import org.batfish.dataplane.rib.Rib;
import org.batfish.dataplane.rib.RibDelta;
import org.batfish.dataplane.rib.RouteAdvertisement;
import org.batfish.dataplane.rib.RouteAdvertisement.Reason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests of {@link BgpRoutingProcess} */
class BgpRoutingProcessTest {

  private Configuration _c;
  private Vrf _vrf;
  private Vrf _vrf2;
  private BgpProcess _bgpProcess;
  private BgpProcess _bgpProcess2;
  private BgpRoutingProcess _routingProcess;
  private NetworkFactory _nf;

  @BeforeEach
  void setup() {
    _nf = new NetworkFactory();
    _c =
        _nf.configurationBuilder()
            .setConfigurationFormat(ConfigurationFormat.CISCO_IOS)
            .setHostname("c1")
            .build();
    _vrf = _nf.vrfBuilder().setOwner(_c).setName(DEFAULT_VRF_NAME).build();
    _vrf2 = _nf.vrfBuilder().setOwner(_c).setName("vrf2").build();
    _bgpProcess = BgpProcess.testBgpProcess(Ip.ZERO);
    _bgpProcess2 = BgpProcess.testBgpProcess(Ip.ZERO);
    _vrf.setBgpProcess(_bgpProcess);
    _vrf2.setBgpProcess(_bgpProcess2);
    _routingProcess =
        new BgpRoutingProcess(
            _bgpProcess, _c, DEFAULT_VRF_NAME, new Rib(), BgpTopology.EMPTY, new PrefixTracer());
  }

  @Test
  void testInitRibsEmpty() {
    // eBGP
    assertThat(_routingProcess._ebgpv4Rib.getUnannotatedRoutes(), empty());
    // Combined bgp
    assertThat(_routingProcess._bgpv4Rib.getUnannotatedRoutes(), empty());
  }

  /** An eBGP neighbor at {@code peerIp} whose IPv4 unicast family may advertise external. */
  private static BgpActivePeerConfig ebgpNeighbor(Ip peerIp, boolean advertiseExternal) {
    return BgpActivePeerConfig.builder()
        .setLocalIp(Ip.parse("1.1.1.2"))
        .setLocalAs(1L)
        .setRemoteAs(2L)
        .setPeerAddress(peerIp)
        .setIpv4UnicastAddressFamily(
            Ipv4UnicastAddressFamily.builder()
                .setAddressFamilyCapabilities(
                    AddressFamilyCapabilities.builder()
                        .setAdvertiseExternal(advertiseExternal)
                        .build())
                .build())
        .build();
  }

  /** A main RIB in which the advertisements' next hop resolves, so the BGP routes activate. */
  private static Rib mainRibResolvingNextHop() {
    Rib rib = new Rib();
    rib.mergeRoute(
        new AnnotatedRoute<>(
            new ConnectedRoute(Prefix.parse("2.2.2.0/24"), "eth0"), DEFAULT_VRF_NAME));
    return rib;
  }

  /** An external advertisement of {@code network} received over eBGP from {@code srcIp}. */
  private static BgpAdvertisement ebgpReceived(Ip srcIp, Prefix network) {
    return BgpAdvertisement.builder()
        .setType(BgpAdvertisementType.EBGP_RECEIVED)
        .setNetwork(network)
        .setNextHopIp(Ip.parse("2.2.2.2"))
        .setSrcIp(srcIp)
        .setSrcNode("neighbor")
        .setSrcVrf(DEFAULT_VRF_NAME)
        .setDstIp(Ip.parse("1.1.1.2"))
        .setDstNode("c1")
        .setDstVrf(DEFAULT_VRF_NAME)
        .setOriginatorIp(srcIp)
        .setOriginType(OriginType.EGP)
        .setSrcProtocol(RoutingProtocol.BGP)
        .setAsPath(AsPath.ofSingletonAsSets(2L))
        .setCommunities(ImmutableSortedSet.of())
        .setClusterList(ImmutableSortedSet.of())
        .build();
  }

  @Test
  void testMedComparisonScopeReachesRibs() {
    _bgpProcess.setMedComparisonScope(MedComparisonScope.ALWAYS);
    BgpRoutingProcess proc =
        new BgpRoutingProcess(
            _bgpProcess, _c, DEFAULT_VRF_NAME, new Rib(), BgpTopology.EMPTY, new PrefixTracer());
    // Different neighboring ASes; the lower MED and the lower originator IP disagree.
    Bgpv4Route.Builder rb =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("10.0.0.0/8"))
            .setProtocol(RoutingProtocol.BGP)
            .setOriginType(OriginType.IGP);
    Bgpv4Route lowerMed =
        rb.setAsPath(AsPath.ofSingletonAsSets(1L))
            .setMetric(10)
            .setOriginatorIp(Ip.parse("2.2.2.2"))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("2.2.2.2")))
            .build();
    Bgpv4Route lowerOriginator =
        rb.setAsPath(AsPath.ofSingletonAsSets(2L))
            .setMetric(100)
            .setOriginatorIp(Ip.parse("1.1.1.1"))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("1.1.1.1")))
            .build();
    for (Bgpv4Rib rib : ImmutableList.of(proc._bgpv4Rib, proc._ebgpv4Rib)) {
      rib.mergeRoute(lowerOriginator);
      rib.mergeRoute(lowerMed);
      assertThat(rib.getBestPathRoutes(), contains(lowerMed));
    }
  }

  @Test
  void testEbgpRibLeftEmptyWithoutAdvertiseExternal() {
    Ip srcIp = Ip.parse("1.1.1.1");
    _bgpProcess.setNeighbors(ImmutableMap.of(srcIp, ebgpNeighbor(srcIp, false)));
    BgpRoutingProcess proc =
        new BgpRoutingProcess(
            _bgpProcess,
            _c,
            DEFAULT_VRF_NAME,
            mainRibResolvingNextHop(),
            BgpTopology.EMPTY,
            new PrefixTracer());

    proc.processExternalBgpAdvertisement(ebgpReceived(srcIp, Prefix.parse("10.0.0.0/8")));

    assertThat(proc._bgpv4Rib.getUnannotatedRoutes(), hasSize(1));
    assertThat(proc._ebgpv4Rib.getUnannotatedRoutes(), empty());
  }

  @Test
  void testEbgpRibMaintainedWithAdvertiseExternal() {
    Ip srcIp = Ip.parse("1.1.1.1");
    _bgpProcess.setNeighbors(ImmutableMap.of(srcIp, ebgpNeighbor(srcIp, true)));
    BgpRoutingProcess proc =
        new BgpRoutingProcess(
            _bgpProcess,
            _c,
            DEFAULT_VRF_NAME,
            mainRibResolvingNextHop(),
            BgpTopology.EMPTY,
            new PrefixTracer());

    proc.processExternalBgpAdvertisement(ebgpReceived(srcIp, Prefix.parse("10.0.0.0/8")));

    assertThat(proc._bgpv4Rib.getUnannotatedRoutes(), hasSize(1));
    assertThat(
        proc._ebgpv4Rib.getUnannotatedRoutes(), equalTo(proc._bgpv4Rib.getUnannotatedRoutes()));
  }

  /** A neighbor at {@code peerIp} in AS {@code remoteAs} (local AS 1), maybe a reflector client. */
  private static BgpActivePeerConfig neighbor(Ip peerIp, long remoteAs, boolean rrClient) {
    return BgpActivePeerConfig.builder()
        .setLocalIp(Ip.parse("1.1.1.2"))
        .setLocalAs(1L)
        .setRemoteAs(remoteAs)
        .setPeerAddress(peerIp)
        .setIpv4UnicastAddressFamily(
            Ipv4UnicastAddressFamily.builder().setRouteReflectorClient(rrClient).build())
        .build();
  }

  /**
   * Whether the route from an external advertisement of {@code type} on a session to {@code
   * neighbor} is marked as received from a route reflector client.
   */
  private boolean externalRouteFromClient(BgpActivePeerConfig neighbor, BgpAdvertisementType type) {
    Ip srcIp = neighbor.getPeerAddress();
    _bgpProcess.setNeighbors(ImmutableMap.of(srcIp, neighbor));
    BgpRoutingProcess proc =
        new BgpRoutingProcess(
            _bgpProcess,
            _c,
            DEFAULT_VRF_NAME,
            mainRibResolvingNextHop(),
            BgpTopology.EMPTY,
            new PrefixTracer());
    BgpAdvertisement advert =
        BgpAdvertisement.builder()
            .setType(type)
            .setNetwork(Prefix.parse("10.0.0.0/8"))
            .setNextHopIp(Ip.parse("2.2.2.2"))
            .setSrcIp(srcIp)
            .setSrcNode("neighbor")
            .setSrcVrf(DEFAULT_VRF_NAME)
            .setDstIp(Ip.parse("1.1.1.2"))
            .setDstNode("c1")
            .setDstVrf(DEFAULT_VRF_NAME)
            .setOriginatorIp(srcIp)
            .setOriginType(OriginType.IGP)
            .setSrcProtocol(RoutingProtocol.BGP)
            .setAsPath(type.isEbgp() ? AsPath.ofSingletonAsSets(2L) : AsPath.empty())
            .setCommunities(ImmutableSortedSet.of())
            .setClusterList(ImmutableSortedSet.of())
            .build();

    proc.processExternalBgpAdvertisement(advert);

    assertThat(proc._bgpv4Rib.getUnannotatedRoutes(), hasSize(1));
    return ((Bgpv4Route) Iterables.getOnlyElement(proc._bgpv4Rib.getUnannotatedRoutes()))
        .getReceivedFromRouteReflectorClient();
  }

  @Test
  void testExternalIbgpAdvertisementFromAReflectorClientIsFromAClient() {
    Ip srcIp = Ip.parse("1.1.1.1");
    for (BgpAdvertisementType type :
        ImmutableList.of(BgpAdvertisementType.IBGP_RECEIVED, BgpAdvertisementType.IBGP_SENT)) {
      assertTrue(externalRouteFromClient(neighbor(srcIp, 1L, true), type), type.toString());
    }
  }

  @Test
  void testExternalIbgpAdvertisementFromANonClientIsNotFromAClient() {
    Ip srcIp = Ip.parse("1.1.1.1");
    for (BgpAdvertisementType type :
        ImmutableList.of(BgpAdvertisementType.IBGP_RECEIVED, BgpAdvertisementType.IBGP_SENT)) {
      assertFalse(externalRouteFromClient(neighbor(srcIp, 1L, false), type), type.toString());
    }
  }

  @Test
  void testExternalEbgpAdvertisementIsNeverFromAClient() {
    // Route reflection is iBGP only, even if the session is (mis)configured as a client.
    Ip srcIp = Ip.parse("1.1.1.1");
    for (BgpAdvertisementType type :
        ImmutableList.of(BgpAdvertisementType.EBGP_RECEIVED, BgpAdvertisementType.EBGP_SENT)) {
      assertFalse(externalRouteFromClient(neighbor(srcIp, 2L, true), type), type.toString());
    }
  }

  @Test
  void testPreallocatePathIdsDeterministic() {
    Prefix prefix = Prefix.parse("10.0.0.0/24");
    Bgpv4Route route1 =
        Bgpv4Route.testBuilder()
            .setNetwork(prefix)
            .setNextHop(NextHopInterface.of("Ethernet1"))
            .build();
    Bgpv4Route route2 =
        Bgpv4Route.testBuilder()
            .setNetwork(prefix)
            .setNextHop(NextHopInterface.of("Ethernet2"))
            .build();
    Map<Prefix, Integer> forwardGenerators = new HashMap<>();
    Map<AbstractRouteDecorator, Integer> forwardAssignments = new HashMap<>();
    Map<Prefix, Integer> reverseGenerators = new HashMap<>();
    Map<AbstractRouteDecorator, Integer> reverseAssignments = new HashMap<>();

    BgpRoutingProcess.preallocatePathIds(
        Stream.of(route1, route2), forwardGenerators, forwardAssignments);
    BgpRoutingProcess.preallocatePathIds(
        Stream.of(route2, route1), reverseGenerators, reverseAssignments);

    assertThat(reverseGenerators, equalTo(forwardGenerators));
    assertThat(reverseAssignments, equalTo(forwardAssignments));

    Map<Prefix, Integer> existingGenerators = new HashMap<>();
    existingGenerators.put(prefix, 1);
    Map<AbstractRouteDecorator, Integer> existingAssignments = new HashMap<>();
    existingAssignments.put(route1, 1);

    BgpRoutingProcess.preallocatePathIds(
        Stream.of(route2, route1), existingGenerators, existingAssignments);

    assertThat(existingAssignments, equalTo(ImmutableMap.of(route1, 1, route2, 2)));
  }

  @Test
  void testInitEvpnType3Route() {
    Ip ip = Ip.parse("1.1.1.1");
    ExtendedCommunity routeTarget = ExtendedCommunity.target(1, 1);
    RouteDistinguisher routeDistinguisher = RouteDistinguisher.from(ip, 1);
    int vni = 10001;
    EvpnType3Route route =
        initEvpnType3Route(
            Layer2Vni.testBuilder()
                .setVlan(1)
                .setVni(vni)
                .setBumTransportMethod(BumTransportMethod.UNICAST_FLOOD_GROUP)
                .setSourceAddress(ip)
                .build(),
            ImmutableSortedSet.of(routeTarget),
            routeDistinguisher,
            ip);
    assertThat(
        route,
        equalTo(
            EvpnType3Route.builder()
                .setRouteDistinguisher(routeDistinguisher)
                .setCommunities(ImmutableSet.of(routeTarget))
                .setVni(vni)
                .setProtocol(RoutingProtocol.BGP)
                .setOriginMechanism(OriginMechanism.GENERATED)
                .setOriginType(OriginType.IGP)
                .setLocalPreference(DEFAULT_LOCAL_PREFERENCE)
                .setVniIp(ip)
                .setOriginatorIp(ip)
                .setNextHop(NextHopDiscard.instance())
                .setReceivedFrom(ReceivedFromSelf.instance())
                .build()));
  }

  @Test
  void testInitEvpnRoutes() {
    // Setup
    Ip localIp = Ip.parse("2.2.2.2");
    int vni = 10001;
    int vni2 = 10002;
    Layer2VniConfig.Builder vniConfigBuilder =
        Layer2VniConfig.builder()
            .setVni(vni)
            .setVrf(DEFAULT_VRF_NAME)
            .setRouteDistinguisher(RouteDistinguisher.from(_bgpProcess.getRouterId(), 1))
            .setRouteTarget(ExtendedCommunity.target(65500, vni))
            .setImportRouteTarget(VniConfig.importRtPatternForAnyAs(vni));
    Layer2VniConfig vniConfig1 = vniConfigBuilder.build();
    Layer2VniConfig vniConfig2 =
        vniConfigBuilder
            .setVni(vni2)
            .setVrf(DEFAULT_VRF_NAME)
            .setRouteDistinguisher(RouteDistinguisher.from(_bgpProcess.getRouterId(), 2))
            .setRouteTarget(ExtendedCommunity.target(65500, vni2))
            .build();
    BgpActivePeerConfig evpnPeer =
        BgpActivePeerConfig.builder()
            .setPeerAddress(Ip.parse("1.1.1.1"))
            .setRemoteAs(1L)
            .setLocalIp(localIp)
            .setLocalAs(2L)
            .setEvpnAddressFamily(
                EvpnAddressFamily.builder()
                    .setL2Vnis(ImmutableSet.of(vniConfig1, vniConfig2))
                    .setL3Vnis(ImmutableSet.of())
                    .setPropagateUnmatched(true)
                    .build())
            .build();
    _bgpProcess.getActiveNeighbors().put(localIp, evpnPeer);
    _vrf.addLayer2Vni(
        testBuilder()
            .setVni(vni)
            .setVlan(1)
            .setBumTransportMethod(UNICAST_FLOOD_GROUP)
            .setSourceAddress(localIp)
            .build());
    _vrf.addLayer2Vni(
        testBuilder()
            .setVni(vni2)
            .setVlan(2)
            .setBumTransportMethod(UNICAST_FLOOD_GROUP)
            .setSourceAddress(localIp)
            .build());

    Node node = new Node(_c);
    BgpRoutingProcess defaultProc =
        node.getVirtualRouterOrThrow(DEFAULT_VRF_NAME).getBgpRoutingProcess();

    // Test
    defaultProc.initLocalEvpnRoutes();

    // The VRF/process that the neighbor is in
    assertThat(
        defaultProc.getEvpnType3Routes(),
        containsInAnyOrder(
            EvpnType3Route.builder()
                .setVniIp(localIp)
                .setRouteDistinguisher(RouteDistinguisher.from(_bgpProcess.getRouterId(), 1))
                .setCommunities(ImmutableSet.of(ExtendedCommunity.target(65500, vni)))
                .setVni(vni)
                .setLocalPreference(DEFAULT_LOCAL_PREFERENCE)
                .setOriginMechanism(OriginMechanism.GENERATED)
                .setOriginType(OriginType.IGP)
                .setProtocol(RoutingProtocol.BGP)
                .setOriginatorIp(_bgpProcess.getRouterId())
                .setReceivedFrom(ReceivedFromSelf.instance())
                .setNextHop(NextHopDiscard.instance())
                .build(),
            EvpnType3Route.builder()
                .setVniIp(localIp)
                .setRouteDistinguisher(RouteDistinguisher.from(_bgpProcess.getRouterId(), 2))
                .setCommunities(ImmutableSet.of(ExtendedCommunity.target(65500, vni2)))
                .setVni(vni2)
                .setLocalPreference(DEFAULT_LOCAL_PREFERENCE)
                .setOriginMechanism(OriginMechanism.GENERATED)
                .setOriginType(OriginType.IGP)
                .setReceivedFrom(ReceivedFromSelf.instance())
                .setProtocol(RoutingProtocol.BGP)
                .setOriginatorIp(_bgpProcess.getRouterId())
                .setNextHop(NextHopDiscard.instance())
                .build()));
  }

  @Test
  void testQueueInitializationAddressFamiliesMustOverlap() {
    Ip ip1 = Ip.parse("1.1.1.1");
    Ip ip2 = Ip.parse("2.2.2.2");
    long localAs = 1;
    long remoteAs = 1;
    BgpActivePeerConfig peer1 =
        BgpActivePeerConfig.builder()
            .setLocalIp(ip1)
            .setLocalAs(localAs)
            .setRemoteAs(remoteAs)
            .setPeerAddress(ip2)
            .setIpv4UnicastAddressFamily(Ipv4UnicastAddressFamily.builder().build())
            .build();

    BgpProcess bgpProc = BgpProcess.testBgpProcess(Ip.ZERO);
    bgpProc.setNeighbors(ImmutableSortedMap.of(ip1, peer1));
    MutableValueGraph<BgpPeerConfigId, BgpSessionProperties> graph =
        ValueGraphBuilder.directed().build();

    BgpPeerConfigId peer1Id =
        new BgpPeerConfigId(_c.getHostname(), DEFAULT_VRF_NAME, ip1.toPrefix(), false);
    BgpPeerConfigId peer2Id =
        new BgpPeerConfigId("someHost", DEFAULT_VRF_NAME, ip1.toPrefix(), false);
    BgpSessionProperties.Builder sessionBuilderForward =
        BgpSessionProperties.builder()
            .setRemoteAs(remoteAs)
            .setLocalAs(localAs)
            .setRemoteIp(ip2)
            .setLocalIp(ip1)
            .setAddressFamilies(ImmutableSet.of(Type.EVPN));
    BgpSessionProperties.Builder sessionBuilderReverse =
        BgpSessionProperties.builder()
            .setRemoteAs(localAs)
            .setLocalAs(remoteAs)
            .setRemoteIp(ip1)
            .setLocalIp(ip2)
            .setAddressFamilies(ImmutableSet.of(Type.EVPN));
    graph.putEdgeValue(peer1Id, peer2Id, sessionBuilderForward.build());
    graph.putEdgeValue(peer2Id, peer1Id, sessionBuilderReverse.build());

    BgpTopology topology = new BgpTopology(graph);
    BgpRoutingProcess routingProcess =
        new BgpRoutingProcess(
            bgpProc, _c, DEFAULT_VRF_NAME, new Rib(), topology, new PrefixTracer());

    // No compatible peers for IPv4
    assertThat(
        routingProcess
            .getEdgeIdStream(graph, BgpPeerConfig::getIpv4UnicastAddressFamily, Type.IPV4_UNICAST)
            .collect(Collectors.toSet()),
        empty());

    // Replace session to include IPv4 AF. Let routingProcess know we made the new topology
    graph.putEdgeValue(
        peer1Id,
        peer2Id,
        sessionBuilderForward.setAddressFamilies(ImmutableSet.of(Type.IPV4_UNICAST)).build());
    graph.putEdgeValue(
        peer2Id,
        peer1Id,
        sessionBuilderReverse.setAddressFamilies(ImmutableSet.of(Type.IPV4_UNICAST)).build());
    topology = new BgpTopology(graph);
    routingProcess.updateTopology(topology);

    assertThat(
        routingProcess
            .getEdgeIdStream(graph, BgpPeerConfig::getIpv4UnicastAddressFamily, Type.IPV4_UNICAST)
            .collect(Collectors.toSet()),
        contains(new EdgeId(peer2Id, peer1Id)));
  }

  /** Ensure that we send out EVPN type 3 routes to newly established BGP sessions */
  @Test
  void testResendInitializationOnTopologyUpdate() {
    // Setup
    long localAs = 2;
    long peerAs = 1;
    Ip localIp = Ip.parse("2.2.2.2");
    Ip peerIp = Ip.parse("1.1.1.1");
    int vni = 10001;
    Layer2VniConfig.Builder vniConfigBuilder =
        Layer2VniConfig.builder()
            .setVni(vni)
            .setVrf(DEFAULT_VRF_NAME)
            .setRouteDistinguisher(RouteDistinguisher.from(_bgpProcess.getRouterId(), 2))
            .setRouteTarget(ExtendedCommunity.target(65500, vni))
            .setImportRouteTarget(VniConfig.importRtPatternForAnyAs(vni));
    Layer2VniConfig vniConfig1 = vniConfigBuilder.build();
    String policyName = "POL";
    BgpActivePeerConfig evpnPeer =
        BgpActivePeerConfig.builder()
            .setPeerAddress(peerIp)
            .setRemoteAs(peerAs)
            .setLocalIp(localIp)
            .setLocalAs(localAs)
            .setEvpnAddressFamily(
                EvpnAddressFamily.builder()
                    .setL2Vnis(ImmutableSet.of(vniConfig1))
                    .setL3Vnis(ImmutableSet.of())
                    .setPropagateUnmatched(true)
                    .setExportPolicy(policyName)
                    .build())
            .build();
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName(policyName)
        .setStatements(Collections.singletonList(Statements.ExitAccept.toStaticStatement()))
        .build();
    _bgpProcess.getActiveNeighbors().put(peerIp, evpnPeer);
    _vrf.addLayer2Vni(
        testBuilder()
            .setVni(vni)
            .setVlan(1)
            .setBumTransportMethod(UNICAST_FLOOD_GROUP)
            .setSourceAddress(localIp)
            .build());
    _vrf2.addLayer2Vni(
        testBuilder()
            .setVni(vni)
            .setVlan(2)
            .setBumTransportMethod(UNICAST_FLOOD_GROUP)
            .setSourceAddress(localIp)
            .build());

    Node node = new Node(_c);
    BgpRoutingProcess routingProcNode1 =
        node.getVirtualRouterOrThrow(DEFAULT_VRF_NAME).getBgpRoutingProcess();

    /////////// Node 2

    Configuration c2 =
        _nf.configurationBuilder()
            .setConfigurationFormat(ConfigurationFormat.CISCO_IOS)
            .setHostname("c2")
            .build();
    Vrf vrf2 = _nf.vrfBuilder().setOwner(c2).setName(DEFAULT_VRF_NAME).build();
    BgpProcess bgp2 = BgpProcess.testBgpProcess(Ip.MAX);
    vrf2.setBgpProcess(bgp2);
    BgpActivePeerConfig node2Peer =
        BgpActivePeerConfig.builder()
            .setPeerAddress(localIp)
            .setRemoteAs(localAs)
            .setLocalIp(peerIp)
            .setLocalAs(peerAs)
            .setEvpnAddressFamily(
                EvpnAddressFamily.builder()
                    .setL2Vnis(ImmutableSet.of())
                    .setL3Vnis(ImmutableSet.of())
                    .setPropagateUnmatched(true)
                    .build())
            .build();
    bgp2.getActiveNeighbors().put(localIp, node2Peer);
    Node node2 = new Node(c2);
    BgpRoutingProcess routingProcNode2 =
        node2.getVirtualRouterOrThrow(DEFAULT_VRF_NAME).getBgpRoutingProcess();
    routingProcNode2.initialize(node2);

    /*
    Test:
    1. initalize
    2. execute one iteration/clear initialization state
    3. Update topology
    4. Ensure BGP rib state (at least type 3 routes) are sent to new neighbors.
    */
    routingProcNode1.initialize(node);
    routingProcNode1.executeIteration(
        ImmutableMap.of(), NetworkConfigurations.of(ImmutableMap.of()));
    // Update topology
    MutableValueGraph<BgpPeerConfigId, BgpSessionProperties> graph =
        ValueGraphBuilder.directed().build();
    BgpPeerConfigId peer1Id =
        new BgpPeerConfigId(_c.getHostname(), DEFAULT_VRF_NAME, peerIp.toPrefix(), false);
    BgpPeerConfigId peer2Id =
        new BgpPeerConfigId("c2", DEFAULT_VRF_NAME, localIp.toPrefix(), false);
    BgpSessionProperties.Builder sessionBuilderForward =
        BgpSessionProperties.builder()
            .setRemoteAs(localAs)
            .setLocalAs(peerAs)
            .setRemoteIp(localIp)
            .setLocalIp(peerIp)
            .setAddressFamilies(ImmutableSet.of(Type.EVPN));
    BgpSessionProperties.Builder sessionBuilderReverse =
        BgpSessionProperties.builder()
            .setRemoteAs(peerAs)
            .setLocalAs(localAs)
            .setRemoteIp(peerIp)
            .setLocalIp(localIp)
            .setAddressFamilies(ImmutableSet.of(Type.EVPN));
    graph.putEdgeValue(
        peer1Id,
        peer2Id,
        sessionBuilderForward.setAddressFamilies(ImmutableSet.of(Type.EVPN)).build());
    graph.putEdgeValue(
        peer2Id,
        peer1Id,
        sessionBuilderReverse.setAddressFamilies(ImmutableSet.of(Type.EVPN)).build());
    routingProcNode1.updateTopology(new BgpTopology(graph));
    routingProcNode2.updateTopology(new BgpTopology(graph));
    Map<String, Node> nodes =
        ImmutableSortedMap.of(
            node.getConfiguration().getHostname(),
            node,
            node2.getConfiguration().getHostname(),
            node2);
    routingProcNode1.executeIteration(
        nodes,
        NetworkConfigurations.of(
            ImmutableMap.of(
                node.getConfiguration().getHostname(),
                node.getConfiguration(),
                node2.getConfiguration().getHostname(),
                node2.getConfiguration())));

    assertThat(
        routingProcNode2._evpnType3IncomingRoutes.get(new BgpTopology.EdgeId(peer1Id, peer2Id)),
        not(empty()));
  }

  /**
   * Check that redistribution does not affect local RIB if the redistribution policy is not
   * defined.
   */
  @Test
  void testRedistributionNoPolicy() {
    _routingProcess.redistribute(
        RibDelta.adding(
            new AnnotatedRoute<>(
                StaticRoute.testBuilder().setNetwork(Prefix.ZERO).build(), _vrf.getName())));
    assertThat(_routingProcess.getV4Routes(), empty());
  }

  /**
   * Check that redistribution affects the RIB if the redistribution policy is defined and allows
   * the route.
   */
  @Test
  void testRedistributionWithPolicy() {
    // Make up a policy
    RoutingPolicy policy =
        RoutingPolicy.builder()
            .setOwner(_c)
            .setName("redistribute_policy")
            .addStatement(
                new If(
                    new MatchProtocol(RoutingProtocol.CONNECTED),
                    ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
                    ImmutableList.of(Statements.ExitReject.toStaticStatement())))
            .build();
    // If BGP has a redistribution policy, config must export from BGP RIB
    _c.setExportBgpFromBgpRib(true);
    _bgpProcess.setRedistributionPolicy(policy.getName());
    // re-init routing process after modifying configuration.
    _routingProcess =
        new BgpRoutingProcess(
            _bgpProcess, _c, DEFAULT_VRF_NAME, new Rib(), BgpTopology.EMPTY, new PrefixTracer());

    Prefix prefix = Prefix.parse("1.1.1.0/24");

    // Process denied route
    _routingProcess.redistribute(
        RibDelta.adding(
            new AnnotatedRoute<>(
                StaticRoute.testBuilder().setNetwork(prefix).build(), _vrf.getName())));
    assertThat(_routingProcess.getV4Routes(), empty());

    // Fake up end of round before other test
    _routingProcess.endOfRound();

    // Process allowed route
    _routingProcess.redistribute(
        RibDelta.adding(
            new AnnotatedRoute<>(
                ConnectedRoute.builder()
                    .setNetwork(prefix)
                    .setNextHop(NextHopInterface.of("foo"))
                    .build(),
                _vrf.getName())));
    assertThat(
        _routingProcess.getV4Routes(),
        contains(
            isBgpv4RouteThat(
                allOf(
                    hasNextHop(NextHopDiscard.instance()),
                    hasPrefix(prefix),
                    hasProtocol(RoutingProtocol.BGP),
                    isNonRouting(true)))));
  }

  /**
   * Check that redistribution installs two routes in the BGP RIB if both redistribution policy and
   * network policy are defined and allow the route. Assume the transformed routes are distinct.
   */
  @Test
  void testRedistributionNetworkAndRedistributionPolicy() {
    Prefix prefix = Prefix.strict("10.0.0.0/24");
    // Policy redistributing by protocol
    RoutingPolicy policyProtocol =
        RoutingPolicy.builder()
            .setOwner(_c)
            .setName("redistribute_connected")
            .addStatement(
                new If(
                    new MatchProtocol(RoutingProtocol.CONNECTED),
                    ImmutableList.of(
                        new SetOrigin(new LiteralOrigin(IGP, null)),
                        Statements.ExitAccept.toStaticStatement()),
                    ImmutableList.of(Statements.ExitReject.toStaticStatement())))
            .build();
    // Policy redistributing by network
    RoutingPolicy policyNetwork =
        RoutingPolicy.builder()
            .setOwner(_c)
            .setName("network_10_0_0_0_24")
            .addStatement(
                new If(
                    new MatchPrefixSet(
                        DestinationNetwork.instance(),
                        new ExplicitPrefixSet(new PrefixSpace(PrefixRange.fromPrefix(prefix)))),
                    ImmutableList.of(
                        new SetOrigin(new LiteralOrigin(INCOMPLETE, null)),
                        Statements.ExitAccept.toStaticStatement()),
                    ImmutableList.of(Statements.ExitReject.toStaticStatement())))
            .build();
    // If BGP has a redistribution or network policy, config must export from BGP RIB
    _c.setExportBgpFromBgpRib(true);
    _bgpProcess.setRedistributionPolicy(policyProtocol.getName());
    _bgpProcess.setIndependentNetworkPolicy(policyNetwork.getName());
    // re-init routing process after modifying configuration.
    _routingProcess =
        new BgpRoutingProcess(
            _bgpProcess, _c, DEFAULT_VRF_NAME, new Rib(), BgpTopology.EMPTY, new PrefixTracer());

    AnnotatedRoute<AbstractRoute> route =
        new AnnotatedRoute<>(
            ConnectedRoute.builder()
                .setNetwork(prefix)
                .setNextHop(NextHopInterface.of("foo"))
                .build(),
            _vrf.getName());

    _routingProcess.redistribute(RibDelta.adding(route));

    assertThat(
        _routingProcess.getV4Routes(),
        contains(
            isBgpv4RouteThat(
                allOf(
                    hasNextHop(NextHopDiscard.instance()),
                    hasPrefix(prefix),
                    hasProtocol(RoutingProtocol.BGP),
                    isNonRouting(true),
                    hasOriginType(IGP)))));
    assertThat(
        _routingProcess.getV4BackupRoutes(),
        containsInAnyOrder(
            isBgpv4RouteThat(
                allOf(
                    hasNextHop(NextHopDiscard.instance()),
                    hasPrefix(prefix),
                    hasProtocol(RoutingProtocol.BGP),
                    isNonRouting(true),
                    hasOriginType(IGP))),
            isBgpv4RouteThat(
                allOf(
                    hasNextHop(NextHopDiscard.instance()),
                    hasPrefix(prefix),
                    hasProtocol(RoutingProtocol.BGP),
                    isNonRouting(true),
                    hasOriginType(INCOMPLETE)))));
  }

  @Test
  void testMainRibIndependentNetworkPolicy() {
    Prefix prefix1 = Prefix.strict("10.0.0.0/8");
    RoutingPolicy policyNetwork =
        RoutingPolicy.builder()
            .setOwner(_c)
            .setName("main_rib_independent")
            .addStatement(
                new If(
                    new MatchPrefixSet(
                        DestinationNetwork.instance(),
                        new ExplicitPrefixSet(new PrefixSpace(PrefixRange.fromPrefix(prefix1)))),
                    ImmutableList.of(
                        new SetOrigin(new LiteralOrigin(OriginType.IGP, null)),
                        Statements.ExitAccept.toStaticStatement()),
                    ImmutableList.of(Statements.ExitReject.toStaticStatement())))
            .build();
    // If BGP has a redistribution or network policy, config must export from BGP RIB
    _c.setExportBgpFromBgpRib(true);

    _bgpProcess.setMainRibIndependentNetworkPolicy(policyNetwork.getName());
    _bgpProcess.addUnconditionalNetworkStatements(prefix1);

    _routingProcess =
        new BgpRoutingProcess(
            _bgpProcess, _c, DEFAULT_VRF_NAME, new Rib(), BgpTopology.EMPTY, new PrefixTracer());

    Node node = new Node(_c);
    _routingProcess.initialize(node);
    _routingProcess.executeIteration(
        ImmutableMap.of(), NetworkConfigurations.of(ImmutableMap.of()));
    assertThat(
        _routingProcess._bgpv4Rib.getUnannotatedRoutes(),
        contains(
            isBgpv4RouteThat(
                allOf(hasPrefix(prefix1), hasProtocol(RoutingProtocol.BGP), isNonRouting(true)))));
  }

  @Test
  void testCrossVrfImport() {
    // Make up a policy
    Prefix allowedPrefix1 = Prefix.parse("1.1.1.0/24");
    Prefix allowedPrefix2 = Prefix.parse("1.1.1.0/25");
    RoutingPolicy policy =
        RoutingPolicy.builder()
            .setOwner(_c)
            .setName("redistribute_policy")
            .addStatement(
                new If(
                    new MatchPrefixSet(
                        DestinationNetwork.instance(),
                        new ExplicitPrefixSet(
                            new PrefixSpace(
                                new PrefixRange(allowedPrefix1, new SubRange(24, 32))))),
                    ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
                    ImmutableList.of(Statements.ExitReject.toStaticStatement())))
            .build();
    _bgpProcess.setRedistributionPolicy(policy.getName());
    // re-init routing process after modifying configuration.
    _routingProcess =
        new BgpRoutingProcess(
            _bgpProcess, _c, DEFAULT_VRF_NAME, new Rib(), BgpTopology.EMPTY, new PrefixTracer());

    String otherVrf = "otherVrf";
    // Process denied prefix, specify policy
    Prefix deniedPrefix = Prefix.parse("2.2.2.0/24");
    ExtendedCommunity routeTarget = ExtendedCommunity.target(1, 1);
    _routingProcess.importCrossVrfV4Routes(
        Stream.of(
            RouteAdvertisement.adding(
                Bgpv4Route.testBuilder()
                    .setNetwork(deniedPrefix)
                    .setSrcProtocol(RoutingProtocol.BGP)
                    .build())),
        BgpVrfLeakConfig.builder()
            .setImportPolicy(policy.getName())
            .setImportFromVrf(otherVrf)
            .setAttachRouteTargets(routeTarget)
            .setAdmin(0)
            .setWeight(0)
            .build());
    assertThat(
        _routingProcess
            .getBgpv4DeltaBuilder()
            .build()
            .getRoutesStream()
            .collect(Collectors.toList()),
        empty());

    // Process allowed prefixes from IGP/BGP with policy
    int igpLeakAdmin = 6;
    int igpLeakWeight = 5;
    _routingProcess.importCrossVrfV4Routes(
        Stream.of(
            RouteAdvertisement.adding(
                Bgpv4Route.testBuilder()
                    .setNetwork(allowedPrefix1)
                    .setSrcProtocol(RoutingProtocol.OSPF)
                    .build()),
            RouteAdvertisement.adding(
                Bgpv4Route.testBuilder()
                    .setNetwork(allowedPrefix2)
                    .setSrcProtocol(RoutingProtocol.BGP)
                    .build())),
        BgpVrfLeakConfig.builder()
            .setImportPolicy(policy.getName())
            .setImportFromVrf(otherVrf)
            .setAdmin(igpLeakAdmin)
            .setAttachRouteTargets(routeTarget)
            .setWeight(igpLeakWeight)
            .build());
    assertThat(
        _routingProcess
            .getBgpv4DeltaBuilder()
            .build()
            .getRoutesStream()
            .collect(Collectors.toList()),
        containsInAnyOrder(
            isBgpv4RouteThat(
                allOf(
                    // leaked IGP route
                    hasAdministrativeCost(igpLeakAdmin),
                    hasWeight(igpLeakWeight),
                    hasPrefix(allowedPrefix1),
                    hasNextHop(NextHopVrf.of(otherVrf)),
                    isNonRouting(false),
                    hasCommunities(routeTarget))),
            isBgpv4RouteThat(
                allOf(
                    // leaked BGP route
                    hasAdministrativeCost(not(equalTo(igpLeakAdmin))),
                    hasWeight(not(equalTo(igpLeakWeight))),
                    hasPrefix(allowedPrefix2),
                    hasNextHop(NextHopVrf.of(otherVrf)),
                    isNonRouting(false),
                    hasCommunities(routeTarget)))));

    // Process denied prefix, but because no policy is specified, allow it
    _routingProcess.importCrossVrfV4Routes(
        Stream.of(
            RouteAdvertisement.adding(
                Bgpv4Route.testBuilder()
                    .setNetwork(deniedPrefix)
                    .setSrcProtocol(RoutingProtocol.BGP)
                    .build())),
        BgpVrfLeakConfig.builder()
            .setAttachRouteTargets(routeTarget)
            .setImportFromVrf(otherVrf)
            .setAdmin(0)
            .setWeight(0)
            .build());
    assertThat(
        _routingProcess
            .getBgpv4DeltaBuilder()
            .build()
            .getRoutesStream()
            .collect(Collectors.toList()),
        hasItem(
            isBgpv4RouteThat(
                allOf(
                    hasPrefix(deniedPrefix),
                    hasNextHop(NextHopVrf.of(otherVrf)),
                    isNonRouting(false),
                    hasCommunities(routeTarget)))));

    // Finally check that routes imported from other vrfs won't be exported for leaking.
    // Fake up end of round
    _routingProcess.endOfRound();
    assertThat(_routingProcess.getRoutesToLeak().collect(Collectors.toList()), empty());
  }

  @Test
  void testCrossVrfWithdrawRemovesTheLeakedRoute() {
    // A leak rewrites the next hop to the source VRF, so what it merged is not the route the
    // source withdraws, and removing the source's route left the leaked one in place.
    BgpVrfLeakConfig leak =
        BgpVrfLeakConfig.builder().setImportFromVrf("otherVrf").setAdmin(0).setWeight(0).build();
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setSrcProtocol(RoutingProtocol.BGP)
            .build();
    _routingProcess.importCrossVrfV4Routes(Stream.of(RouteAdvertisement.adding(route)), leak);
    assertThat(_routingProcess._bgpv4Rib.getUnannotatedRoutes(), hasSize(1));

    _routingProcess.importCrossVrfV4Routes(Stream.of(RouteAdvertisement.withdrawing(route)), leak);
    assertThat(_routingProcess._bgpv4Rib.getUnannotatedRoutes(), empty());
  }

  private RoutingPolicy leakPolicy(String name, boolean accept) {
    return RoutingPolicy.builder()
        .setOwner(_c)
        .setName(name)
        .addStatement(
            accept
                ? Statements.ExitAccept.toStaticStatement()
                : Statements.ExitReject.toStaticStatement())
        .build();
  }

  /** A BGP process over the current configuration, so that it sees the policies defined on it. */
  private BgpRoutingProcess newRoutingProcess() {
    return new BgpRoutingProcess(
        _bgpProcess, _c, DEFAULT_VRF_NAME, new Rib(), BgpTopology.EMPTY, new PrefixTracer());
  }

  @Test
  void testCrossVrfLeaksFromOneSourceKeepTheirImportsApart() {
    // Two leaks from one VRF: one rule's rejection must not take back what the other imported.
    leakPolicy("accept", true);
    leakPolicy("reject", false);
    _routingProcess = newRoutingProcess();
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setSrcProtocol(RoutingProtocol.BGP)
            .build();
    BgpVrfLeakConfig.Builder leak =
        BgpVrfLeakConfig.builder().setImportFromVrf("otherVrf").setAdmin(0).setWeight(0);

    _routingProcess.importCrossVrfV4Routes(
        Stream.of(RouteAdvertisement.adding(route)), leak.setImportPolicy("accept").build());
    _routingProcess.importCrossVrfV4Routes(
        Stream.of(RouteAdvertisement.adding(route)), leak.setImportPolicy("reject").build());

    assertThat(_routingProcess._bgpv4Rib.getUnannotatedRoutes(), hasSize(1));
  }

  @Test
  void testCrossVrfLeaksStageOnlyTheirNetChange() {
    // Equal routes for one prefix leaked from two VRFs, so arrival order picks between them.
    // Withdrawing and re-adding each in turn moves the best path away and back, and the main RIB
    // must not be left holding the step in between.
    leakPolicy("accept", true);
    _routingProcess = newRoutingProcess();
    Prefix prefix = Prefix.parse("1.1.1.0/24");
    Bgpv4Route route =
        Bgpv4Route.testBuilder().setNetwork(prefix).setSrcProtocol(RoutingProtocol.BGP).build();
    BgpVrfLeakConfig fromA =
        BgpVrfLeakConfig.builder()
            .setImportFromVrf("vrfA")
            .setImportPolicy("accept")
            .setAdmin(0)
            .setWeight(0)
            .build();
    BgpVrfLeakConfig fromB =
        BgpVrfLeakConfig.builder()
            .setImportFromVrf("vrfB")
            .setImportPolicy("accept")
            .setAdmin(0)
            .setWeight(0)
            .build();
    _routingProcess.importCrossVrfV4Routes(Stream.of(RouteAdvertisement.adding(route)), fromA);
    _routingProcess.importCrossVrfV4Routes(Stream.of(RouteAdvertisement.adding(route)), fromB);
    _routingProcess.stageCrossVrfImports();
    Set<BgpRoute<?, ?>> mainRib = new HashSet<>();
    applyTo(mainRib, _routingProcess.getUpdatesForMainRib());

    _routingProcess.importCrossVrfV4Routes(
        Stream.of(RouteAdvertisement.withdrawing(route), RouteAdvertisement.adding(route)), fromA);
    _routingProcess.importCrossVrfV4Routes(
        Stream.of(RouteAdvertisement.withdrawing(route), RouteAdvertisement.adding(route)), fromB);
    _routingProcess.stageCrossVrfImports();
    applyTo(mainRib, _routingProcess.getUpdatesForMainRib());

    assertThat(
        mainRib, equalTo(ImmutableSet.copyOf(_routingProcess._bgpv4Rib.getUnannotatedRoutes())));
  }

  @Test
  void testALaterStagingReplacesWhatAnEarlierOneStaged() {
    // Peer processing stages before the leaks run, and a leak can then displace what it staged: a
    // route at local preference 100, then a better one at 200, with only the second selected.
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName("lp100")
        .addStatement(new SetLocalPreference(new LiteralLong(100)))
        .addStatement(Statements.ExitAccept.toStaticStatement())
        .build();
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName("lp200")
        .addStatement(new SetLocalPreference(new LiteralLong(200)))
        .addStatement(Statements.ExitAccept.toStaticStatement())
        .build();
    _routingProcess = newRoutingProcess();
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setSrcProtocol(RoutingProtocol.BGP)
            .build();
    BgpVrfLeakConfig.Builder leak = BgpVrfLeakConfig.builder().setAdmin(0).setWeight(0);
    _routingProcess.importCrossVrfV4Routes(
        Stream.of(RouteAdvertisement.adding(route)),
        leak.setImportFromVrf("vrfA").setImportPolicy("lp100").build());
    _routingProcess.stageCrossVrfImports();
    _routingProcess.importCrossVrfV4Routes(
        Stream.of(RouteAdvertisement.adding(route)),
        leak.setImportFromVrf("vrfB").setImportPolicy("lp200").build());
    _routingProcess.stageCrossVrfImports();

    Set<BgpRoute<?, ?>> mainRib = new HashSet<>();
    applyTo(mainRib, _routingProcess.getUpdatesForMainRib());
    assertThat(
        mainRib, equalTo(ImmutableSet.copyOf(_routingProcess._bgpv4Rib.getUnannotatedRoutes())));
  }

  @Test
  void testACrossVrfLeakReofferedUnchangedLeavesTheRibAlone() {
    // Re-offering a route the leak already imported as is must not withdraw and re-add it, which
    // costs as much as the import and resets its arrival order.
    _routingProcess = newRoutingProcess();
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setSrcProtocol(RoutingProtocol.BGP)
            .build();
    BgpVrfLeakConfig leak =
        BgpVrfLeakConfig.builder().setImportFromVrf("otherVrf").setAdmin(0).setWeight(0).build();
    _routingProcess.importCrossVrfV4Routes(Stream.of(RouteAdvertisement.adding(route)), leak);
    _routingProcess.endOfInnerRound();

    _routingProcess.importCrossVrfV4Routes(Stream.of(RouteAdvertisement.adding(route)), leak);
    _routingProcess.reevaluateCrossVrfV4Routes(leak);

    assertThat(_routingProcess.getBgpv4DeltaBuilder().build().getActions(), empty());
    assertThat(_routingProcess._bgpv4Rib.getUnannotatedRoutes(), hasSize(1));
  }

  /** A BGP process over the current configuration that {@link #_vrf2} leaks BGP routes from. */
  private BgpRoutingProcess newLeakSourceProcess() {
    _vrf2.setVrfLeakConfig(
        VrfLeakConfig.builder(true)
            .addBgpVrfLeakConfig(
                BgpVrfLeakConfig.builder()
                    .setImportFromVrf(DEFAULT_VRF_NAME)
                    .setAdmin(0)
                    .setWeight(0)
                    .build())
            .build());
    return newRoutingProcess();
  }

  @Test
  void testRoutesToLeakAreTheRoundsDeltaLessWhatThisVrfImported() {
    // A route this VRF itself imported from another VRF is in its delta like any other, but is not
    // offered on to the VRFs that leak from this one.
    _c.setExportBgpFromBgpRib(true);
    _bgpProcess.setRedistributionPolicy(leakPolicy("accept", true).getName());
    _routingProcess = newLeakSourceProcess();
    Prefix local = Prefix.parse("1.1.1.0/24");
    _routingProcess.redistribute(
        RibDelta.adding(
            new AnnotatedRoute<>(
                StaticRoute.testBuilder().setNetwork(local).build(), _vrf.getName())));
    Bgpv4Route imported =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("2.2.2.0/24"))
            .setSrcProtocol(RoutingProtocol.BGP)
            .build();
    BgpVrfLeakConfig leak =
        BgpVrfLeakConfig.builder().setImportFromVrf("otherVrf").setAdmin(0).setWeight(0).build();
    _routingProcess.importCrossVrfV4Routes(Stream.of(RouteAdvertisement.adding(imported)), leak);
    assertThat(_routingProcess.getBgpv4DeltaBuilder().build().getActions(), hasSize(2));

    _routingProcess.endOfInnerRound();

    assertThat(
        _routingProcess
            .getRoutesToLeak()
            .map(RouteAdvertisement::getRoute)
            .collect(Collectors.toList()),
        contains(isBgpv4RouteThat(hasPrefix(local))));
  }

  @Test
  void testRoutesToLeakAreFixedAtTheEndOfTheRound() {
    // Every VRF runs its iteration, leaks included, in one parallel step, so a VRF leaking from
    // this one may read what this one offers while this one is already importing for its next
    // round. What it reads must not depend on that.
    _routingProcess = newLeakSourceProcess();
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setSrcProtocol(RoutingProtocol.BGP)
            .build();
    BgpVrfLeakConfig leak =
        BgpVrfLeakConfig.builder().setImportFromVrf("otherVrf").setAdmin(0).setWeight(0).build();
    _routingProcess.importCrossVrfV4Routes(Stream.of(RouteAdvertisement.adding(route)), leak);
    _routingProcess.endOfInnerRound();
    assertThat(_routingProcess.getRoutesToLeak().collect(Collectors.toList()), empty());

    // Withdrawing the import takes the route out of what this VRF imported, so filtering the
    // previous round's delta against the live imports would now offer it.
    _routingProcess.importCrossVrfV4Routes(Stream.of(RouteAdvertisement.withdrawing(route)), leak);

    assertThat(_routingProcess.getRoutesToLeak().collect(Collectors.toList()), empty());
  }

  @Test
  void testAllPathsToLeakIncludeUnselectedPaths() {
    // The VRF has its own path for a prefix and imports a better one from EVPN. Its own path is
    // offered to EVPN until it goes away, whichever of the two is selected.
    _vrf2.setVrfLeakConfig(
        VrfLeakConfig.builder(true)
            .addBgpv4ToEvpnVrfLeakConfig(
                Bgpv4ToEvpnVrfLeakConfig.builder()
                    .setImportFromVrf(DEFAULT_VRF_NAME)
                    .setSrcVrfRouteDistinguisher(RouteDistinguisher.from(Ip.ZERO, 1))
                    .setLeakAllPaths(true)
                    .build())
            .build());
    _c.setExportBgpFromBgpRib(true);
    _bgpProcess.setRedistributionPolicy(leakPolicy("accept", true).getName());
    _routingProcess = newRoutingProcess();
    Prefix prefix = Prefix.parse("1.1.1.0/24");
    AnnotatedRoute<AbstractRoute> own =
        new AnnotatedRoute<>(StaticRoute.testBuilder().setNetwork(prefix).build(), _vrf.getName());
    EvpnType5Route imported =
        EvpnType5Route.builder()
            .setNetwork(prefix)
            .setRouteDistinguisher(RouteDistinguisher.from(Ip.ZERO, 2))
            .setVni(1)
            .setLocalPreference(500)
            .setOriginMechanism(OriginMechanism.LEARNED)
            .setOriginType(OriginType.IGP)
            .setOriginatorIp(Ip.ZERO)
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("10.0.0.1")))
            .setProtocol(RoutingProtocol.BGP)
            .setNextHop(NextHopDiscard.instance())
            .build();
    EvpnToBgpv4VrfLeakConfig fromEvpn =
        EvpnToBgpv4VrfLeakConfig.builder().setImportFromVrf("otherVrf").build();

    _routingProcess.importCrossVrfEvpnRoutesToV4(
        Stream.of(RouteAdvertisement.adding(imported)), fromEvpn, null);
    _routingProcess.endOfInnerRound();
    assertThat(_routingProcess.getAllPathsToLeak().collect(Collectors.toList()), empty());

    // Only a path that is not selected changes, which must still cause another round.
    _routingProcess.endOfInnerRound();
    assertFalse(_routingProcess.isDirty());
    _routingProcess.redistribute(RibDelta.adding(own));
    _routingProcess.endOfInnerRound();
    assertThat(_routingProcess.getRoutesToLeak().collect(Collectors.toList()), empty());
    RouteAdvertisement<Bgpv4Route> added =
        _routingProcess.getAllPathsToLeak().collect(onlyElement());
    assertThat(added.getReason(), equalTo(Reason.ADD));
    assertThat(added.getRoute().getSrcProtocol(), equalTo(RoutingProtocol.STATIC));
    assertTrue(_routingProcess.isDirty());

    // The VRF selects its own path, which EVPN already has.
    _routingProcess.importCrossVrfEvpnRoutesToV4(
        Stream.of(RouteAdvertisement.withdrawing(imported)), fromEvpn, null);
    _routingProcess.endOfInnerRound();
    assertThat(_routingProcess.getV4Routes(), contains(added.getRoute()));
    assertThat(
        _routingProcess
            .getAllPathsToLeak()
            .map(RouteAdvertisement::getRoute)
            .collect(Collectors.toList()),
        not(hasItem(added.getRoute())));

    _routingProcess.importCrossVrfEvpnRoutesToV4(
        Stream.of(RouteAdvertisement.adding(imported)), fromEvpn, null);
    _routingProcess.endOfInnerRound();
    _routingProcess.redistribute(RibDelta.of(RouteAdvertisement.withdrawing(own)));
    _routingProcess.endOfInnerRound();
    assertThat(
        _routingProcess.getAllPathsToLeak().collect(Collectors.toList()),
        contains(RouteAdvertisement.withdrawing(added.getRoute())));
  }

  @Test
  void testImportToEvpnKeepsPathsOfOneNeighborApart() {
    // Two paths from one neighbor that sends additional paths.
    Bgpv4Route.Builder rb =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("10.0.0.1")));
    Bgpv4Route better = rb.setPathId(1).setLocalPreference(200).build();
    Bgpv4Route worse = rb.setPathId(2).setLocalPreference(100).build();
    Bgpv4ToEvpnVrfLeakConfig leak =
        Bgpv4ToEvpnVrfLeakConfig.builder()
            .setImportFromVrf("otherVrf")
            .setSrcVrfRouteDistinguisher(RouteDistinguisher.from(Ip.ZERO, 1))
            .setLeakAllPaths(true)
            .build();
    NetworkConfigurations nc = NetworkConfigurations.of(ImmutableMap.of());

    _routingProcess.importCrossVrfV4RoutesToEvpn(
        Stream.of(RouteAdvertisement.adding(better), RouteAdvertisement.adding(worse)),
        leak,
        1,
        nc,
        ImmutableMap.of());
    assertThat(
        Iterables.getOnlyElement(_routingProcess.getEvpnRoutes()).getLocalPreference(),
        equalTo(200L));

    _routingProcess.importCrossVrfV4RoutesToEvpn(
        Stream.of(RouteAdvertisement.withdrawing(better)), leak, 1, nc, ImmutableMap.of());
    assertThat(
        Iterables.getOnlyElement(_routingProcess.getEvpnRoutes()).getLocalPreference(),
        equalTo(100L));

    _routingProcess.importCrossVrfV4RoutesToEvpn(
        Stream.of(RouteAdvertisement.withdrawing(worse)), leak, 1, nc, ImmutableMap.of());
    assertThat(_routingProcess.getEvpnRoutes(), empty());
  }

  private static void applyTo(Set<BgpRoute<?, ?>> rib, RibDelta<BgpRoute<?, ?>> delta) {
    for (RouteAdvertisement<BgpRoute<?, ?>> a : delta.getActions()) {
      if (a.isWithdrawn()) {
        rib.remove(a.getRoute());
      } else {
        rib.add(a.getRoute());
      }
    }
  }

  /**
   * Test that potential contributors are funneled past most specific aggregate to more general
   * aggregates.
   */
  @Test
  void testInitBgpAggregateRoutesFunnelContributors() {
    // Only allow the redistributed connected route to contribute to aggregate 1.0.0.0/16
    List<RouteAdvertisement<Bgpv4Route>> deltaAdverts = initBgpAggregatesTestHelper(32);

    // 1.0.0.0/16 should be activated by redistributed connected route 1.0.0.0/32 only
    assertThat(
        deltaAdverts.stream()
            .map(RouteAdvertisement::getRoute)
            .collect(ImmutableList.toImmutableList()),
        containsInAnyOrder(
            hasPrefix(Prefix.strict("1.0.0.0/16")), hasPrefix(Prefix.strict("1.0.0.0/24"))));
  }

  /** Test that aggregates can contribute to more general aggregates. */
  @Test
  void testInitBgpAggregateRoutesAllowAggregatesToContributeToOtherAggregates() {
    // Only allow the aggregate 1.0.0.0/24 to contribute to more general aggregate 1.0.0.0/16
    List<RouteAdvertisement<Bgpv4Route>> deltaAdverts = initBgpAggregatesTestHelper(24);

    // 1.0.0.0/16 should be activated by activated aggregate route 1.0.0.0/24
    assertThat(
        deltaAdverts.stream()
            .map(RouteAdvertisement::getRoute)
            .collect(ImmutableList.toImmutableList()),
        containsInAnyOrder(
            hasPrefix(Prefix.strict("1.0.0.0/16")), hasPrefix(Prefix.strict("1.0.0.0/24"))));
  }

  /** Test that generation policy must pass for aggregate to be activated. */
  @Test
  void testInitBgpAggregateRoutesMustPassGenerationPolicy() {
    // No route has prefix length 20, so the /16 should not be activated.
    List<RouteAdvertisement<Bgpv4Route>> deltaAdverts = initBgpAggregatesTestHelper(20);

    // 1.0.0.0/16 should not be activated
    assertThat(
        deltaAdverts.stream()
            .map(RouteAdvertisement::getRoute)
            .collect(ImmutableList.toImmutableList()),
        containsInAnyOrder(hasPrefix((Prefix.strict("1.0.0.0/24")))));
  }

  /**
   * With {@link BgpAggregate.AsPathMode#COMMON_SEQUENCE}, the aggregate's AS_PATH is the longest
   * common leading AS_SEQUENCE of its contributors, with the divergent tail dropped. Models Arista
   * EOS (batfish/batfish#10094).
   */
  @Test
  void testInitBgpAggregateRoutesCommonSequenceAsPath() {
    // Two contributors to 10.1.0.0/16 with divergent AS_PATHs sharing a leading 65000.
    _routingProcess._bgpv4Rib.mergeRoute(
        aggregateContributorRoute(
            Prefix.strict("10.1.1.0/24"), AsPath.ofSingletonAsSets(65000L, 65001L)));
    _routingProcess._bgpv4Rib.mergeRoute(
        aggregateContributorRoute(
            Prefix.strict("10.1.2.0/24"), AsPath.ofSingletonAsSets(65000L, 65003L)));
    _bgpProcess.addAggregate(
        BgpAggregate.of(
            Prefix.strict("10.1.0.0/16"),
            null,
            null,
            null,
            true,
            BgpAggregate.AsPathMode.COMMON_SEQUENCE));
    // Re-init routing process to pick up the aggregate.
    _routingProcess =
        new BgpRoutingProcess(
            _bgpProcess, _c, DEFAULT_VRF_NAME, new Rib(), BgpTopology.EMPTY, new PrefixTracer());
    _routingProcess._bgpv4Rib.mergeRoute(
        aggregateContributorRoute(
            Prefix.strict("10.1.1.0/24"), AsPath.ofSingletonAsSets(65000L, 65001L)));
    _routingProcess._bgpv4Rib.mergeRoute(
        aggregateContributorRoute(
            Prefix.strict("10.1.2.0/24"), AsPath.ofSingletonAsSets(65000L, 65003L)));

    RibDelta<Bgpv4Route> delta = _routingProcess.initBgpAggregateRoutes();

    assertThat(
        delta
            .getRoutesStream()
            .filter(r -> r.getNetwork().equals(Prefix.strict("10.1.0.0/16")))
            .collect(ImmutableList.toImmutableList()),
        contains(
            isBgpv4RouteThat(
                allOf(
                    hasPrefix(Prefix.strict("10.1.0.0/16")),
                    hasAsPath(equalTo(AsPath.ofSingletonAsSets(65000L)))))));
  }

  /**
   * When generating aggregates from the main RIB (Arista), a non-BGP contributor (e.g. a connected
   * route that falls under a 0.0.0.0/0 aggregate) must not zero out the AS_PATH derived from the
   * BGP contributors. Regression for batfish/batfish#10094: the device only aggregates BGP-table
   * routes, so connected routes carry no AS_PATH into the aggregate.
   */
  @Test
  void testInitBgpAggregateRoutesCommonSequenceIgnoresNonBgpContributors() {
    _c.setGenerateBgpAggregatesFromMainRib(true);
    _bgpProcess.addAggregate(
        BgpAggregate.of(
            Prefix.ZERO, null, null, null, true, BgpAggregate.AsPathMode.COMMON_SEQUENCE));
    Rib mainRib = new Rib();
    // A connected route and a BGP route both fall under the 0.0.0.0/0 aggregate.
    mainRib.mergeRoute(
        new AnnotatedRoute<>(
            ConnectedRoute.builder()
                .setNetwork(Prefix.strict("10.10.10.0/24"))
                .setNextHop(NextHopInterface.of("Ethernet1"))
                .build(),
            DEFAULT_VRF_NAME));
    mainRib.mergeRoute(
        new AnnotatedRoute<>(
            aggregateContributorRoute(
                Prefix.strict("10.1.1.0/24"), AsPath.ofSingletonAsSets(65001L)),
            DEFAULT_VRF_NAME));
    _routingProcess =
        new BgpRoutingProcess(
            _bgpProcess, _c, DEFAULT_VRF_NAME, mainRib, BgpTopology.EMPTY, new PrefixTracer());

    RibDelta<Bgpv4Route> delta = _routingProcess.initBgpAggregateRoutes();

    // The connected route's (empty) AS_PATH must not drag the aggregate path to empty.
    assertThat(
        delta
            .getRoutesStream()
            .filter(r -> r.getNetwork().equals(Prefix.ZERO))
            .collect(ImmutableList.toImmutableList()),
        contains(
            isBgpv4RouteThat(
                allOf(
                    hasPrefix(Prefix.ZERO),
                    hasAsPath(equalTo(AsPath.ofSingletonAsSets(65001L)))))));
  }

  /** With the default {@link BgpAggregate.AsPathMode#NONE}, the aggregate's AS_PATH is empty. */
  @Test
  void testInitBgpAggregateRoutesNoneAsPath() {
    _bgpProcess.addAggregate(BgpAggregate.of(Prefix.strict("10.1.0.0/16"), null, null, null));
    _routingProcess =
        new BgpRoutingProcess(
            _bgpProcess, _c, DEFAULT_VRF_NAME, new Rib(), BgpTopology.EMPTY, new PrefixTracer());
    _routingProcess._bgpv4Rib.mergeRoute(
        aggregateContributorRoute(
            Prefix.strict("10.1.1.0/24"), AsPath.ofSingletonAsSets(65000L, 65001L)));

    RibDelta<Bgpv4Route> delta = _routingProcess.initBgpAggregateRoutes();

    assertThat(
        delta
            .getRoutesStream()
            .filter(r -> r.getNetwork().equals(Prefix.strict("10.1.0.0/16")))
            .collect(ImmutableList.toImmutableList()),
        contains(
            isBgpv4RouteThat(
                allOf(
                    hasPrefix(Prefix.strict("10.1.0.0/16")), hasAsPath(equalTo(AsPath.empty()))))));
  }

  private static @Nonnull Bgpv4Route aggregateContributorRoute(Prefix network, AsPath asPath) {
    return Bgpv4Route.testBuilder()
        .setNetwork(network)
        .setAsPath(asPath)
        .setProtocol(RoutingProtocol.BGP)
        .setSrcProtocol(RoutingProtocol.BGP)
        .build();
  }

  /*
   * - Sets up a process with 2 aggregates: 1.0.0.0/16 and 1.0.0.0/24.
   * - Activation of 1.0.0.0/16 is controlled by prefixLengthContributingToAggregate16
   *   - only routes with provided prefix length will active it
   * - Redistributes connected route 1.0.0.0/32 into BGP
   * - Calls initBgpAggregates and returns the actions in resulting RIB delta.
   */
  private @Nonnull List<RouteAdvertisement<Bgpv4Route>> initBgpAggregatesTestHelper(
      int prefixLengthContributingToAggregate16) {
    // Setup
    _c.setExportBgpFromBgpRib(true);

    // Make up a redistribution policy
    RoutingPolicy policy =
        RoutingPolicy.builder()
            .setOwner(_c)
            .setName("redistribute_policy")
            .addStatement(
                new If(
                    new MatchProtocol(RoutingProtocol.CONNECTED),
                    ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
                    ImmutableList.of(Statements.ExitReject.toStaticStatement())))
            .build();
    _bgpProcess.setRedistributionPolicy(policy.getName());

    // Create policy only allowing specific prefix lengths to contribute to /16 aggregate
    String filterByPrefixLength = "filterByPrefixLength";
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName(filterByPrefixLength)
        .addStatement(
            new If(
                new MatchPrefixSet(
                    DestinationNetwork.instance(),
                    new ExplicitPrefixSet(
                        new PrefixSpace(
                            new PrefixRange(
                                Prefix.ZERO,
                                SubRange.singleton(prefixLengthContributingToAggregate16))))),
                ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
                ImmutableList.of(Statements.ExitReject.toStaticStatement())))
        .build();
    _bgpProcess.addAggregate(BgpAggregate.of(Prefix.strict("1.0.0.0/24"), null, null, null));
    _bgpProcess.addAggregate(
        BgpAggregate.of(Prefix.strict("1.0.0.0/16"), null, filterByPrefixLength, null));

    // re-init routing process after modifying configuration.
    _routingProcess =
        new BgpRoutingProcess(
            _bgpProcess, _c, DEFAULT_VRF_NAME, new Rib(), BgpTopology.EMPTY, new PrefixTracer());

    // Process allowed route
    _routingProcess.redistribute(
        RibDelta.adding(
            new AnnotatedRoute<>(
                ConnectedRoute.builder()
                    .setNetwork(Prefix.strict("1.0.0.0/32"))
                    .setNextHop(NextHopInterface.of("foo"))
                    .build(),
                _vrf.getName())));

    // Test
    List<RouteAdvertisement<Bgpv4Route>> deltaAdverts =
        _routingProcess.initBgpAggregateRoutes().stream().collect(ImmutableList.toImmutableList());

    // Initially, there should only be adds.
    deltaAdverts.forEach(advert -> assertThat(advert.getReason(), equalTo(Reason.ADD)));
    return deltaAdverts;
  }

  @Test
  void testProcessExternalBgpAdvertisementImport() {
    Ip neighborIp = Ip.parse("1.1.1.1");

    BgpActivePeerConfig peer =
        BgpActivePeerConfig.builder()
            .setLocalIp(Ip.parse("1.1.1.2"))
            .setLocalAs(1L)
            .setRemoteAs(2L)
            .setPeerAddress(neighborIp)
            .setIpv4UnicastAddressFamily(Ipv4UnicastAddressFamily.builder().build())
            .build();

    // Create a routing policy that sets next-hop peer-address, which relies on method under test
    // having created a BGP session properties object
    RoutingPolicy policy =
        RoutingPolicy.builder()
            .setOwner(_c)
            .setName("policy")
            .setStatements(
                Collections.singletonList(new SetNextHop(BgpPeerAddressNextHop.getInstance())))
            .build();

    Bgpv4Route.Builder routeBuilder =
        Bgpv4Route.builder()
            .setNetwork(Prefix.ZERO)
            .setOriginatorIp(neighborIp)
            .setOriginMechanism(OriginMechanism.LEARNED)
            .setOriginType(OriginType.EGP)
            .setProtocol(RoutingProtocol.BGP)
            .setReceivedFrom(ReceivedFromIp.of(neighborIp))
            .setNextHopIp(Ip.parse("2.2.2.2"));

    Bgpv4Route inputRoute = routeBuilder.build();
    Bgpv4Route.Builder outputRouteBuilder = routeBuilder;

    processExternalBgpAdvertisementImport(inputRoute, outputRouteBuilder, peer, policy, null);

    // policy application will overwrite the next hop ip
    assertThat(outputRouteBuilder.build().getNextHopIp(), equalTo(neighborIp));
  }

  /**
   * Test that external BGP advertisements with null originator IP don't crash. Both the "received"
   * path (EBGP_RECEIVED) and "sent" path (EBGP_SENT) build Bgpv4Routes that require non-null
   * originator IP; the code must fall back to srcIp.
   */
  @Test
  void testProcessExternalBgpAdvertisement_nullOriginatorIp() {
    Ip srcIp = Ip.parse("1.1.1.1");

    // Add a neighbor to the BGP process so processExternalBgpAdvertisement can find it
    BgpActivePeerConfig neighbor =
        BgpActivePeerConfig.builder()
            .setLocalIp(Ip.parse("1.1.1.2"))
            .setLocalAs(1L)
            .setRemoteAs(2L)
            .setPeerAddress(srcIp)
            .setIpv4UnicastAddressFamily(Ipv4UnicastAddressFamily.builder().build())
            .build();
    _bgpProcess.setNeighbors(ImmutableMap.of(srcIp, neighbor));

    // Before the fix, this threw IllegalArgumentException: Missing originatorIp
    for (BgpAdvertisementType type :
        ImmutableList.of(BgpAdvertisementType.EBGP_RECEIVED, BgpAdvertisementType.EBGP_SENT)) {
      BgpAdvertisement advert =
          BgpAdvertisement.builder()
              .setType(type)
              .setNetwork(Prefix.ZERO)
              .setNextHopIp(Ip.parse("2.2.2.2"))
              .setSrcIp(srcIp)
              .setSrcNode("neighbor")
              .setSrcVrf(DEFAULT_VRF_NAME)
              .setDstIp(Ip.parse("1.1.1.2"))
              .setDstNode("c1")
              .setDstVrf(DEFAULT_VRF_NAME)
              .setOriginType(OriginType.EGP)
              .setSrcProtocol(RoutingProtocol.BGP)
              .setAsPath(AsPath.empty())
              .setCommunities(ImmutableSortedSet.of())
              .setClusterList(ImmutableSortedSet.of())
              // originatorIp intentionally not set (null)
              .build();

      // Should not throw; originator IP should fall back to srcIp
      _routingProcess.processExternalBgpAdvertisement(advert);
    }
  }

  @Test
  void testToEvpnType5Route() {
    // ensure tag is copied
    Bgpv4Route inputRoute = Bgpv4Route.testBuilder().setTag(5L).setNetwork(Prefix.ZERO).build();
    assertThat(
        toEvpnType5Route(inputRoute, RouteDistinguisher.from(Ip.ZERO, 1), ImmutableSet.of(), 1),
        hasTag(5L));
  }

  @Test
  void testEvpnRouteToBgpv4Route() {
    // ensure tag is copied
    EvpnType5Route inputRoute =
        EvpnType5Route.builder()
            .setTag(5L)
            .setNetwork(Prefix.ZERO)
            .setRouteDistinguisher(RouteDistinguisher.from(Ip.ZERO, 1))
            .setVni(1)
            .setOriginMechanism(OriginMechanism.LEARNED)
            .setOriginType(OriginType.IGP)
            .setOriginatorIp(Ip.ZERO)
            .setReceivedFrom(ReceivedFromSelf.instance())
            .setProtocol(RoutingProtocol.BGP)
            .setNextHop(NextHopDiscard.instance())
            .build();
    assertThat(evpnRouteToBgpv4Route(inputRoute, 1).build(), hasTag(5L));
  }

  /**
   * A neighbor-specific generated route (e.g. default-originate) is advertised when the session
   * comes up and withdrawn when it deactivates, not re-advertised on every pull. Re-advertising
   * every round keeps the receiver dirty forever when several senders share a peer IP.
   */
  @Test
  void testNeighborGeneratedRouteAdvertisedOnceAndWithdrawnOnDeactivation() {
    Ip localIp = Ip.parse("1.1.1.1");
    Ip peerIp = Ip.parse("1.1.1.2");
    Prefix condition = Prefix.parse("10.0.0.0/24");
    // Generate the default route only while the main RIB has a route to the condition prefix.
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName("gen")
        .addStatement(
            new If(
                new MatchPrefixSet(
                    DestinationNetwork.instance(),
                    new ExplicitPrefixSet(new PrefixSpace(PrefixRange.fromPrefix(condition)))),
                ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
                ImmutableList.of(Statements.ReturnFalse.toStaticStatement())))
        .build();
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName("export")
        .addStatement(Statements.ExitAccept.toStaticStatement())
        .build();
    GeneratedRoute defaultRoute =
        GeneratedRoute.builder().setNetwork(Prefix.ZERO).setGenerationPolicy("gen").build();
    BgpActivePeerConfig ourPeer =
        BgpActivePeerConfig.builder()
            .setPeerAddress(peerIp)
            .setLocalIp(localIp)
            .setLocalAs(1L)
            .setRemoteAs(2L)
            .setGeneratedRoutes(ImmutableSet.of(defaultRoute))
            .setIpv4UnicastAddressFamily(
                Ipv4UnicastAddressFamily.builder().setExportPolicy("export").build())
            .build();
    _bgpProcess.getActiveNeighbors().put(peerIp, ourPeer);
    Rib mainRib = new Rib();
    Node node1 = new Node(_c);
    BgpRoutingProcess proc =
        new BgpRoutingProcess(
            _bgpProcess, _c, DEFAULT_VRF_NAME, mainRib, BgpTopology.EMPTY, new PrefixTracer());

    Configuration c2 =
        _nf.configurationBuilder()
            .setConfigurationFormat(ConfigurationFormat.CISCO_IOS)
            .setHostname("c2")
            .build();
    Vrf vrf2 = _nf.vrfBuilder().setOwner(c2).setName(DEFAULT_VRF_NAME).build();
    BgpProcess bgp2 = BgpProcess.testBgpProcess(peerIp);
    vrf2.setBgpProcess(bgp2);
    BgpActivePeerConfig remotePeer =
        BgpActivePeerConfig.builder()
            .setPeerAddress(localIp)
            .setLocalIp(peerIp)
            .setLocalAs(2L)
            .setRemoteAs(1L)
            .setIpv4UnicastAddressFamily(Ipv4UnicastAddressFamily.builder().build())
            .build();
    bgp2.getActiveNeighbors().put(localIp, remotePeer);
    Node node2 = new Node(c2);

    BgpPeerConfigId ourId =
        new BgpPeerConfigId(_c.getHostname(), DEFAULT_VRF_NAME, peerIp.toPrefix(), false);
    BgpPeerConfigId remoteId =
        new BgpPeerConfigId("c2", DEFAULT_VRF_NAME, localIp.toPrefix(), false);
    MutableValueGraph<BgpPeerConfigId, BgpSessionProperties> graph =
        ValueGraphBuilder.directed().build();
    graph.putEdgeValue(
        ourId,
        remoteId,
        BgpSessionProperties.builder()
            .setLocalAs(1L)
            .setRemoteAs(2L)
            .setLocalIp(localIp)
            .setRemoteIp(peerIp)
            .setAddressFamilies(ImmutableSet.of(Type.IPV4_UNICAST))
            .build());
    graph.putEdgeValue(
        remoteId,
        ourId,
        BgpSessionProperties.builder()
            .setLocalAs(2L)
            .setRemoteAs(1L)
            .setLocalIp(peerIp)
            .setRemoteIp(localIp)
            .setAddressFamilies(ImmutableSet.of(Type.IPV4_UNICAST))
            .build());
    BgpTopology topology = new BgpTopology(graph);
    Map<String, Node> nodes = ImmutableMap.of("c1", node1, "c2", node2);
    NetworkConfigurations nc = NetworkConfigurations.of(ImmutableMap.of("c1", _c, "c2", c2));
    proc.initialize(node1);
    proc.updateTopology(topology);
    BgpTopology.EdgeId edge = new BgpTopology.EdgeId(ourId, remoteId);

    // Condition holds: the new session gets the default route.
    mainRib.mergeRoute(
        new AnnotatedRoute<>(
            StaticRoute.testBuilder().setNetwork(condition).setAdmin(1).build(), DEFAULT_VRF_NAME));
    List<RouteAdvertisement<Bgpv4Route>> first =
        proc.getOutgoingRoutesForEdge(edge, nodes, topology, nc, true)
            .collect(ImmutableList.toImmutableList());
    assertThat(first, hasSize(1));
    assertThat(first.get(0).getRoute().getNetwork(), equalTo(Prefix.ZERO));
    assertThat(first.get(0).isWithdrawn(), equalTo(false));

    // Nothing changed: nothing to send.
    assertThat(
        proc.getOutgoingRoutesForEdge(edge, nodes, topology, nc, false)
            .collect(ImmutableList.toImmutableList()),
        empty());

    // The session survives a topology update: what it already holds is still remembered.
    proc.updateTopology(topology);
    assertThat(
        proc.getOutgoingRoutesForEdge(edge, nodes, topology, nc, false)
            .collect(ImmutableList.toImmutableList()),
        empty());

    // Condition no longer holds: the default route is withdrawn, once.
    mainRib.removeRoute(
        new AnnotatedRoute<>(
            StaticRoute.testBuilder().setNetwork(condition).setAdmin(1).build(), DEFAULT_VRF_NAME));
    List<RouteAdvertisement<Bgpv4Route>> third =
        proc.getOutgoingRoutesForEdge(edge, nodes, topology, nc, false)
            .collect(ImmutableList.toImmutableList());
    assertThat(third, hasSize(1));
    assertThat(third.get(0).getRoute().getNetwork(), equalTo(Prefix.ZERO));
    assertThat(third.get(0).isWithdrawn(), equalTo(true));
    assertThat(
        proc.getOutgoingRoutesForEdge(edge, nodes, topology, nc, false)
            .collect(ImmutableList.toImmutableList()),
        empty());
  }
}
