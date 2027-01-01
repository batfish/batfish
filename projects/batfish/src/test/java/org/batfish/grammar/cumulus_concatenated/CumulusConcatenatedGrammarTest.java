package org.batfish.grammar.cumulus_concatenated;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.batfish.common.util.Resources.readResource;
import static org.batfish.datamodel.OriginMechanism.REDISTRIBUTE;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasNextHop;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasPrefix;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasProtocol;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasHostname;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasAddress;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasInterfaceType;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasMtu;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasSpeed;
import static org.batfish.datamodel.matchers.MapMatchers.hasKeys;
import static org.batfish.datamodel.routing_policy.Common.SUMMARY_ONLY_SUPPRESSION_POLICY_NAME;
import static org.batfish.datamodel.routing_policy.Environment.Direction.OUT;
import static org.batfish.main.BatfishTestUtils.DUMMY_SNAPSHOT_1;
import static org.batfish.main.BatfishTestUtils.configureBatfishTestSettings;
import static org.batfish.representation.frr.FrrConversions.DEFAULT_LOOPBACK_MTU;
import static org.batfish.representation.frr.FrrConversions.DEFAULT_PORT_MTU;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.MoreCollectors;
import com.google.common.graph.ValueGraph;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import javax.annotation.Nonnull;
import org.antlr.v4.runtime.ParserRuleContext;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.BatfishLogger;
import org.batfish.common.NetworkSnapshot;
import org.batfish.common.Warnings;
import org.batfish.common.bdd.IpSpaceToBDD;
import org.batfish.common.plugin.IBatfish;
import org.batfish.config.Settings;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AclIpSpace;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.BddTestbed;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpPeerConfigId;
import org.batfish.datamodel.BgpProcess;
import org.batfish.datamodel.BgpSessionProperties;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConnectedRoute;
import org.batfish.datamodel.DataPlane;
import org.batfish.datamodel.EmptyIpSpace;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.InterfaceType;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.LinkLocalAddress;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.OspfExternalType2Route;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.ReceivedFromSelf;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.StaticRoute;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.datamodel.bgp.BgpAggregate;
import org.batfish.datamodel.bgp.BgpConfederation;
import org.batfish.datamodel.bgp.community.StandardCommunity;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopVtep;
import org.batfish.datamodel.routing_policy.Environment.Direction;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.grammar.GrammarSettings;
import org.batfish.grammar.silent_syntax.SilentSyntaxCollection;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.main.TestrigText;
import org.batfish.representation.cumulus_concatenated.CumulusConcatenatedConfiguration;
import org.batfish.representation.frr.BgpVrfAddressFamilyAggregateNetworkConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CumulusConcatenatedGrammarTest {
  private static final String INTERFACES_DELIMITER = "# This file describes the network interfaces";
  private static final String PORTS_DELIMITER = "# ports.conf --";
  private static final String FRR_DELIMITER = "frr version 4.0+cl3u8";

  private static final String TESTCONFIGS_PREFIX =
      "org/batfish/grammar/cumulus_concatenated/testconfigs/";

  private static final String TESTRIGS_PREFIX =
      "org/batfish/grammar/cumulus_concatenated/testrigs/";

  @TempDir public File _folder;

  private final BddTestbed _bddTestbed = new BddTestbed(ImmutableMap.of(), ImmutableMap.of());
  private final IpSpaceToBDD _dstIpBdd = _bddTestbed.getDstIpBdd();

  private static CumulusConcatenatedConfiguration parseFromTextWithSettings(
      String src, Settings settings) {
    CumulusConcatenatedCombinedParser parser = new CumulusConcatenatedCombinedParser(src, settings);
    ParserRuleContext tree =
        Batfish.parse(parser, new BatfishLogger(BatfishLogger.LEVELSTR_FATAL, false), settings);
    CumulusConcatenatedControlPlaneExtractor extractor =
        new CumulusConcatenatedControlPlaneExtractor(
            src, new Warnings(), "", settings, null, false, new SilentSyntaxCollection());
    extractor.processParseTree(DUMMY_SNAPSHOT_1, tree);
    return SerializationUtils.clone(
        (CumulusConcatenatedConfiguration) extractor.getVendorConfiguration());
  }

  private static CumulusConcatenatedConfiguration parse(String src) {
    Settings settings = new Settings();
    settings.setDisableUnrecognized(true);
    settings.setThrowOnLexerError(true);
    settings.setThrowOnParserError(true);

    return parseFromTextWithSettings(src, settings);
  }

  private static CumulusConcatenatedConfiguration parseLines(String... lines) {
    return parse(String.join("\n", lines) + "\n");
  }

  private static CumulusConcatenatedConfiguration parseVendorConfig(String filename) {
    Settings settings = new Settings();
    configureBatfishTestSettings(settings);
    return parseVendorConfig(filename, settings);
  }

  private static CumulusConcatenatedConfiguration parseVendorConfig(
      String filename, GrammarSettings settings) {
    String src = readResource(TESTCONFIGS_PREFIX + filename, UTF_8);
    CumulusConcatenatedCombinedParser parser = new CumulusConcatenatedCombinedParser(src, settings);
    CumulusConcatenatedControlPlaneExtractor extractor =
        new CumulusConcatenatedControlPlaneExtractor(
            src,
            new Warnings(),
            filename,
            parser.getSettings(),
            null,
            false,
            new SilentSyntaxCollection());
    ParserRuleContext tree =
        Batfish.parse(parser, new BatfishLogger(BatfishLogger.LEVELSTR_FATAL, false), settings);
    extractor.processParseTree(DUMMY_SNAPSHOT_1, tree);
    CumulusConcatenatedConfiguration config =
        (CumulusConcatenatedConfiguration) extractor.getVendorConfiguration();
    config.setFilename(TESTCONFIGS_PREFIX + filename);
    return config;
  }

  private Batfish getBatfishForConfigurationNames(String... configurationNames) throws IOException {
    String[] names =
        Arrays.stream(configurationNames).map(s -> TESTCONFIGS_PREFIX + s).toArray(String[]::new);
    return BatfishTestUtils.getBatfishForTextConfigs(_folder, names);
  }

  private SortedMap<String, Configuration> parseTextConfigs(String... configurationNames)
      throws IOException {
    IBatfish iBatfish = getBatfishForConfigurationNames(configurationNames);
    return iBatfish.loadConfigurations(iBatfish.getSnapshot());
  }

  private @Nonnull Configuration parseConfig(String hostname) throws IOException {
    Map<String, Configuration> configs = parseTextConfigs(hostname);
    String canonicalHostname = hostname.toLowerCase();
    assertThat(configs, hasEntry(equalTo(canonicalHostname), hasHostname(canonicalHostname)));
    return configs.get(canonicalHostname);
  }

  private @Nonnull Bgpv4Route processRouteIn(RoutingPolicy routingPolicy, Bgpv4Route route) {
    Bgpv4Route.Builder builder = route.toBuilder();
    assertTrue(routingPolicy.process(route, builder, Direction.IN));
    return builder.build();
  }

  @Test
  void testEvpnAdvertiseIpv4Unicast() throws IOException {
    /*
     * Two leaves with VRFs BLUE and RED, each with an L3 VNI:
     * - r1 BLUE advertises its static routes through RM-EXPORT, which permits 192.0.2.0/26 with
     *   set lines, denies 192.0.2.64/26, permits 192.0.2.128/26, and does not match 192.0.2.192/26
     * - r1 RED advertises through an undefined route-map, which filters nothing
     * - r2 advertises without a route-map
     */
    String r1 = "evpn_type5_r1";
    String r2 = "evpn_type5_r2";
    Batfish batfish = getBatfishForConfigurationNames(r1, r2);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());

    assertThat(
        dp.getRibs().get(r2, "BLUE").getRoutes(),
        containsInAnyOrder(
            hasPrefix(Prefix.parse("198.51.100.0/26")),
            allOf(
                hasPrefix(Prefix.parse("192.0.2.0/26")),
                hasProtocol(RoutingProtocol.BGP),
                hasNextHop(NextHopVtep.of(104001, Ip.parse("10.255.0.1")))),
            allOf(
                hasPrefix(Prefix.parse("192.0.2.128/26")),
                hasProtocol(RoutingProtocol.BGP),
                hasNextHop(NextHopVtep.of(104001, Ip.parse("10.255.0.1"))))));
    assertThat(
        dp.getRibs().get(r2, "RED").getRoutes(),
        contains(
            allOf(
                hasPrefix(Prefix.parse("203.0.113.0/26")),
                hasNextHop(NextHopVtep.of(104002, Ip.parse("10.255.0.1"))))));
    assertThat(
        dp.getRibs().get(r1, "BLUE").getRoutes(),
        hasItem(
            allOf(
                hasPrefix(Prefix.parse("198.51.100.0/26")),
                hasProtocol(RoutingProtocol.BGP),
                hasNextHop(NextHopVtep.of(104001, Ip.parse("10.255.0.2"))))));

    // The route-map's set lines apply to the type-5 route.
    Bgpv4Route imported =
        dp.getBgpRoutes().get(r2, "BLUE").stream()
            .filter(r -> r.getNetwork().equals(Prefix.parse("192.0.2.0/26")))
            .collect(MoreCollectors.onlyElement());
    assertThat(imported.getMetric(), equalTo(50L));
    assertThat(imported.getAsPath(), equalTo(AsPath.ofSingletonAsSets(65101L, 65101L, 65101L)));
    // FRR removes the route targets from the routes it imports into a VRF.
    assertThat(
        imported.getCommunities().getCommunities(), contains(StandardCommunity.of(65101, 10)));
  }

  @Test
  void testConcatenation() {
    CumulusConcatenatedConfiguration cfg = parseVendorConfig("concatenation");
    assertThat(cfg.getHostname(), equalTo("hostname"));
  }

  @Test
  void testConcatenationWithLeadingGarbage() {
    CumulusConcatenatedConfiguration cfg = parseVendorConfig("concatenation_with_leading_garbage");
    assertThat(cfg.getHostname(), equalTo("hostname"));
  }

  @Test
  void testConcatenationWithMissingHostname() {
    CumulusConcatenatedConfiguration cfg = parseVendorConfig("concatenation_with_missing_hostname");
    assertThat(cfg.getHostname(), emptyString());
  }

  @Test
  void testPortsUnrecognized() {
    Settings settings = new Settings();
    configureBatfishTestSettings(settings);
    settings.setDisableUnrecognized(false);
    settings.setThrowOnLexerError(false);
    settings.setThrowOnParserError(false);
    CumulusConcatenatedConfiguration cfg = parseVendorConfig("ports_unrecognized", settings);
    assertThat(cfg.getHostname(), equalTo("hostname"));
  }

  @Test
  void testBgpRedistribution() throws IOException {
    /*
     * Config contains two VRFs:
     * - VRF1 has static route 1.1.1.1/32 and redistributes static into BGP unconditionally
     * - VRF2 has static routes 1.1.1.1/32 and 2.2.2.2/32, and redistributes static into BGP with a
     *   route-map that only permits 1.1.1.1/32
     * - Both VRFs' BGP RIBs should contain 1.1.1.1/32 as a local route.
     */
    String hostname = "bgp_redistribution";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());
    Prefix staticPrefix1 = Prefix.parse("1.1.1.1/32");
    Prefix staticPrefix2 = Prefix.parse("2.2.2.2/32");

    // Sanity check: Both VRFs' main RIBs should contain the static route to 1.1.1.1/32,
    // and VRF2 should also have 2.2.2.2/32
    Set<AbstractRoute> vrf1Routes = dp.getRibs().get(hostname, "VRF1").getRoutes();
    Set<AbstractRoute> vrf2Routes = dp.getRibs().get(hostname, "VRF2").getRoutes();
    assertThat(
        vrf1Routes, contains(allOf(hasPrefix(staticPrefix1), hasProtocol(RoutingProtocol.STATIC))));
    assertThat(
        vrf2Routes,
        contains(
            allOf(hasPrefix(staticPrefix1), hasProtocol(RoutingProtocol.STATIC)),
            allOf(hasPrefix(staticPrefix2), hasProtocol(RoutingProtocol.STATIC))));

    // Both VRFs should have 1.1.1.1/32 in BGP (and not 2.2.2.2/32)
    int bgpAdmin =
        batfish
            .loadConfigurations(batfish.getSnapshot())
            .get(hostname)
            .getVrfs()
            .get("VRF1")
            .getBgpProcess()
            .getAdminCost(RoutingProtocol.BGP);
    Bgpv4Route bgpRouteVrf1 =
        Bgpv4Route.builder()
            .setNetwork(staticPrefix1)
            .setNonRouting(true)
            .setAdmin(bgpAdmin)
            .setLocalPreference(100)
            .setNextHop(NextHopDiscard.instance())
            .setOriginMechanism(REDISTRIBUTE)
            .setOriginType(OriginType.INCOMPLETE)
            .setOriginatorIp(Ip.parse("10.10.10.1"))
            .setProtocol(RoutingProtocol.BGP)
            .setReceivedFrom(ReceivedFromSelf.instance()) // indicates local origination
            .setSrcProtocol(RoutingProtocol.STATIC)
            .setWeight(32768)
            .build();
    Bgpv4Route bgpRouteVrf2 =
        bgpRouteVrf1.toBuilder().setOriginatorIp(Ip.parse("10.10.10.2")).build();
    Set<Bgpv4Route> vrf1BgpRoutes = dp.getBgpRoutes().get(hostname, "VRF1");
    Set<Bgpv4Route> vrf2BgpRoutes = dp.getBgpRoutes().get(hostname, "VRF2");
    assertThat(vrf1BgpRoutes, contains(bgpRouteVrf1));
    assertThat(vrf2BgpRoutes, contains(bgpRouteVrf2));
  }

  @Test
  void testBgpAddressFamilyNeighborIpv4AdvertiseInactiveConversion() throws IOException {
    Configuration c = parseConfig("bgp_advertise_inactive");
    assertTrue(
        c.getDefaultVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("10.0.0.1"))
            .getIpv4UnicastAddressFamily()
            .getAddressFamilyCapabilities()
            .getAdvertiseInactive());
  }

  @Test
  void testVrf() {
    CumulusConcatenatedConfiguration c =
        parseLines(
            "hostname",
            INTERFACES_DELIMITER,
            // declare vrf1
            "iface vrf1",
            "  vrf-table auto",
            PORTS_DELIMITER,
            FRR_DELIMITER,
            // add definition
            "vrf vrf1",
            "  vni 1000",
            "exit-vrf");
    assertThat(c.getFrrConfiguration().getVrfs().get("vrf1").getVni(), equalTo(1000));
  }

  @Test
  void testVniVrfBgpProcesses() throws IOException {
    Configuration c = parseConfig("bgp_vnis");
    Vrf vrf1 = c.getVrfs().get("vrf1");
    Vrf vrf2 = c.getVrfs().get("vrf2");
    Vrf vrf3 = c.getVrfs().get("vrf3");

    // default vrf has an L2 VNI associated with an interface in vrf 1
    // vrf2 has an L3 VNI
    // vrf3 has neither
    assertFalse(c.getDefaultVrf().getLayer2Vnis().isEmpty());
    assertTrue(c.getDefaultVrf().getLayer3Vnis().isEmpty());
    assertTrue(vrf1.getLayer2Vnis().isEmpty());
    assertTrue(vrf1.getLayer3Vnis().isEmpty());
    assertTrue(vrf2.getLayer2Vnis().isEmpty());
    assertFalse(vrf2.getLayer3Vnis().isEmpty());
    assertTrue(vrf3.getLayer2Vnis().isEmpty());
    assertTrue(vrf3.getLayer3Vnis().isEmpty());

    // For VRFs with L3 VNIs and the default vrf, BGP processes should exist and have nonnull
    // redistribution policies
    // TODO: should be testing for leak configs instead
    assertThat(
        c.getDefaultVrf().getBgpProcess(), hasProperty("redistributionPolicy", notNullValue()));
    assertNull(vrf1.getBgpProcess());
    assertThat(vrf2.getBgpProcess(), hasProperty("redistributionPolicy", notNullValue()));
    assertNull(vrf3.getBgpProcess());
  }

  @Test
  void testBgpConfederationConversion() throws IOException {
    Configuration c = parseConfig("bgp_confederation");
    BgpProcess bgpProcess = c.getDefaultVrf().getBgpProcess();
    assertThat(
        bgpProcess.getConfederation(), equalTo(new BgpConfederation(12, ImmutableSet.of(65000L))));
    BgpActivePeerConfig neighbor = bgpProcess.getActiveNeighbors().get(Ip.parse("1.1.1.1"));
    assertThat(neighbor.getConfederationAsn(), equalTo(12L));
    assertThat(neighbor.getLocalAs(), equalTo(65000L));
  }

  @Test
  void testInterfaces() throws IOException {
    Configuration c = parseConfig("interface_test");

    assertThat(c.getAllInterfaces().keySet(), contains("lo", "swp1", "swp2"));

    Interface lo = c.getAllInterfaces().get("lo");
    assertThat(
        lo,
        allOf(
            hasAddress("1.1.1.1/32"),
            hasMtu(DEFAULT_LOOPBACK_MTU),
            hasInterfaceType(InterfaceType.LOOPBACK)));

    Interface swp1 = c.getAllInterfaces().get("swp1");
    assertThat(
        swp1,
        allOf(
            hasAddress("2.2.2.2/24"),
            hasMtu(DEFAULT_PORT_MTU),
            hasInterfaceType(InterfaceType.PHYSICAL)));

    Interface swp2 = c.getAllInterfaces().get("swp2");
    assertThat(
        swp2,
        allOf(hasAddress("3.3.3.3/24"), hasSpeed(10E9D), hasInterfaceType(InterfaceType.PHYSICAL)));
  }

  @Test
  void testStaticRoute() {
    CumulusConcatenatedConfiguration vsConfig = parseVendorConfig("static_route");
    Configuration viConfig = vsConfig.toVendorIndependentConfigurations().get(0);
    assertThat(
        viConfig.getDefaultVrf().getStaticRoutes(),
        equalTo(
            ImmutableSet.of(
                StaticRoute.testBuilder()
                    .setNetwork(Prefix.parse("1.1.1.1/24"))
                    .setNextHopIp(Ip.parse("10.0.0.1"))
                    .setAdministrativeCost(100)
                    .build(),
                StaticRoute.testBuilder()
                    .setNetwork(Prefix.parse("3.3.3.3/24"))
                    .setNextHopInterface("null_interface")
                    .setAdministrativeCost(1)
                    .build(),
                StaticRoute.testBuilder()
                    .setNetwork(Prefix.parse("4.4.4.4/24"))
                    .setNextHopInterface("Eth0")
                    .setAdministrativeCost(1)
                    .build(),
                StaticRoute.testBuilder()
                    .setNetwork(Prefix.parse("6.6.6.6/24"))
                    .setNextHopInterface("null_interface")
                    .setAdministrativeCost(1)
                    .build(),
                StaticRoute.testBuilder()
                    .setNetwork(Prefix.parse("7.7.7.7/24"))
                    .setNextHopInterface("null_interface")
                    .setAdministrativeCost(250)
                    .build())));
    assertThat(
        viConfig.getVrfs().get("VRF").getStaticRoutes(),
        equalTo(
            ImmutableSet.of(
                StaticRoute.testBuilder()
                    .setNetwork(Prefix.parse("2.2.2.2/24"))
                    .setNextHopIp(Ip.parse("10.0.0.2"))
                    .setAdministrativeCost(1)
                    .build(),
                StaticRoute.testBuilder()
                    .setNetwork(Prefix.parse("5.5.5.5/24"))
                    .setNextHopInterface("eth0-1")
                    .setAdministrativeCost(1)
                    .build())));
  }

  @Test
  void testBgpSessionUpdateSource() throws IOException {
    String testrigName = "bgp_update_source";
    List<String> configurationNames = ImmutableList.of("n1", "n2");

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);

    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);

    ValueGraph<BgpPeerConfigId, BgpSessionProperties> bgpTopology =
        batfish.getTopologyProvider().getBgpTopology(snapshot).getGraph();

    String vrf = "default";
    // Edge one direction
    assertThat(
        bgpTopology
            .adjacentNodes(new BgpPeerConfigId("n1", vrf, Prefix.parse("10.0.0.2/32"), false))
            .iterator()
            .next(),
        equalTo(new BgpPeerConfigId("n2", vrf, Prefix.parse("10.0.0.1/32"), false)));

    // Edge the other direction
    assertThat(
        bgpTopology
            .adjacentNodes(new BgpPeerConfigId("n2", vrf, Prefix.parse("10.0.0.1/32"), false))
            .iterator()
            .next(),
        equalTo(new BgpPeerConfigId("n1", vrf, Prefix.parse("10.0.0.2/32"), false)));
  }

  @Test
  void testSetCommunityAdditive() throws IOException {
    Ip origNextHopIp = Ip.parse("192.0.2.254");
    Bgpv4Route base =
        Bgpv4Route.testBuilder()
            .setAsPath(AsPath.ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(origNextHopIp)
            .setNetwork(Prefix.parse("10.20.30.0/31"))
            .setTag(0L)
            .build();
    Configuration c = parseConfig("set_community_additive_test");
    RoutingPolicy rp1 = c.getRoutingPolicies().get("RM_SET_ADDITIVE_TEST_1");
    RoutingPolicy rp2 = c.getRoutingPolicies().get("RM_SET_ADDITIVE_TEST_2");
    RoutingPolicy rp3 = c.getRoutingPolicies().get("RM_SET_ADDITIVE_TEST_3");
    Bgpv4Route inRoute =
        base.toBuilder().setCommunities(ImmutableSet.of(StandardCommunity.of(4, 4))).build();
    Bgpv4Route outputRoute1 = processRouteIn(rp1, inRoute);
    Bgpv4Route outputRoute2 = processRouteIn(rp2, inRoute);
    Bgpv4Route outputRoute3 = processRouteIn(rp3, inRoute);
    assertThat(
        outputRoute1.getCommunities().getCommunities(),
        containsInAnyOrder(
            StandardCommunity.of(2, 2), StandardCommunity.of(3, 3), StandardCommunity.of(4, 4)));
    assertThat(
        outputRoute2.getCommunities().getCommunities(), contains(StandardCommunity.of(1, 1)));
    assertThat(
        outputRoute3.getCommunities().getCommunities(),
        containsInAnyOrder(
            StandardCommunity.of(2, 2), StandardCommunity.of(3, 3), StandardCommunity.of(4, 4)));
  }

  @Test
  void testSetCommunityContinue() throws IOException {
    Ip origNextHopIp = Ip.parse("192.0.2.254");
    Bgpv4Route base =
        Bgpv4Route.testBuilder()
            .setAsPath(AsPath.ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(origNextHopIp)
            .setNetwork(Prefix.parse("10.20.30.0/31"))
            .setTag(0L)
            .build();
    Configuration c = parseConfig("set_community_additive_continue");
    RoutingPolicy rp1 = c.getRoutingPolicies().get("RM_SET_ADDITIVE_TEST_1");
    Bgpv4Route inRoute =
        base.toBuilder().setCommunities(ImmutableSet.of(StandardCommunity.of(4, 4))).build();
    Bgpv4Route outputRoute1 = processRouteIn(rp1, inRoute);
    assertThat(
        outputRoute1.getCommunities().getCommunities(),
        containsInAnyOrder(
            StandardCommunity.of(2, 2),
            StandardCommunity.of(3, 3),
            StandardCommunity.of(4, 4),
            StandardCommunity.of(7, 7)));
  }

  @Test
  void testSetMetric() throws IOException {
    Ip origNextHopIp = Ip.parse("192.0.2.254");
    Bgpv4Route base =
        Bgpv4Route.testBuilder()
            .setAsPath(AsPath.ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(origNextHopIp)
            .setNetwork(Prefix.parse("10.20.30.0/31"))
            .setTag(0L)
            .setMetric(2L)
            .build();
    Configuration c = parseConfig("set_metric_test");
    RoutingPolicy rp1 = c.getRoutingPolicies().get("RM_METRIC_TEST");
    RoutingPolicy rp2 = c.getRoutingPolicies().get("RM_METRIC_PLUS_TEST");
    RoutingPolicy rp3 = c.getRoutingPolicies().get("RM_METRIC_MINUS_TEST");
    RoutingPolicy rp4 = c.getRoutingPolicies().get("RM_METRIC_OVERFLOW_TEST");
    RoutingPolicy rp5 = c.getRoutingPolicies().get("RM_METRIC_UNDERFLOW_TEST");
    Bgpv4Route inRoute =
        base.toBuilder().setCommunities(ImmutableSet.of(StandardCommunity.of(4, 4))).build();
    Bgpv4Route outputRoute1 = processRouteIn(rp1, inRoute);
    Bgpv4Route outputRoute2 = processRouteIn(rp2, inRoute);
    Bgpv4Route outputRoute3 = processRouteIn(rp3, inRoute);
    Bgpv4Route outputRoute4 = processRouteIn(rp4, inRoute);
    Bgpv4Route outputRoute5 = processRouteIn(rp5, inRoute);
    assertThat(outputRoute1.getMetric(), equalTo(10L));
    assertThat(outputRoute2.getMetric(), equalTo(3L));
    assertThat(outputRoute3.getMetric(), equalTo(1L));
    assertThat(outputRoute4.getMetric(), equalTo(0xFFFFFFFFL));
    assertThat(outputRoute5.getMetric(), equalTo(0L));
  }

  @Test
  void testSetCommListDelete() throws IOException {
    Ip origNextHopIp = Ip.parse("192.0.2.254");
    Bgpv4Route base =
        Bgpv4Route.testBuilder()
            .setAsPath(AsPath.ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(origNextHopIp)
            .setNetwork(Prefix.parse("10.20.30.0/31"))
            .setTag(0L)
            .build();
    Configuration c = parseConfig("set_comm_list_delete_test");
    Bgpv4Route inRoute =
        base.toBuilder()
            .setCommunities(
                ImmutableSet.of(
                    StandardCommunity.of(1, 1),
                    StandardCommunity.of(1, 2),
                    StandardCommunity.of(2, 1),
                    StandardCommunity.of(2, 2),
                    StandardCommunity.of(3, 1),
                    StandardCommunity.of(3, 2)))
            .build();

    // RMs using expanded comm-lists.
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("RM_EXPANDED_TEST_DELETE_ALL_COMMUNITIES");
      assertThat(processRouteIn(rp, inRoute).getCommunities().getCommunities(), empty());
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("RM_EXPANDED_TEST_DELETE_COMM_BEGIN_WITH_1");
      assertThat(
          processRouteIn(rp, inRoute).getCommunities().getCommunities(),
          contains(
              StandardCommunity.of(2, 1),
              StandardCommunity.of(2, 2),
              StandardCommunity.of(3, 1),
              StandardCommunity.of(3, 2)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("RM_EXPANDED_TEST_DELETE_COMM_BEGIN_WITH_2");
      assertThat(
          processRouteIn(rp, inRoute).getCommunities().getCommunities(),
          contains(
              StandardCommunity.of(1, 1),
              StandardCommunity.of(1, 2),
              StandardCommunity.of(3, 1),
              StandardCommunity.of(3, 2)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("RM_EXPANDED_TEST_DELETE_COMM_BEGIN_WITH_3");
      assertThat(
          processRouteIn(rp, inRoute).getCommunities().getCommunities(),
          contains(
              StandardCommunity.of(1, 1),
              StandardCommunity.of(1, 2),
              StandardCommunity.of(2, 1),
              StandardCommunity.of(2, 2)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("RM_EXPANDED_TEST_DELETE_COMM_DENY_PERMIT");
      assertThat(
          processRouteIn(rp, inRoute).getCommunities().getCommunities(),
          contains(
              StandardCommunity.of(1, 1),
              StandardCommunity.of(1, 2),
              StandardCommunity.of(3, 1),
              StandardCommunity.of(3, 2)));
    }

    // RMs using standard comm-lists.
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("RM_STANDARD_TEST_DELETE_COMM_1_1");
      assertThat(
          processRouteIn(rp, inRoute).getCommunities().getCommunities(),
          contains(
              StandardCommunity.of(1, 2),
              StandardCommunity.of(2, 1),
              StandardCommunity.of(2, 2),
              StandardCommunity.of(3, 1),
              StandardCommunity.of(3, 2)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("RM_STANDARD_TEST_DELETE_COMM_2_1");
      assertThat(
          processRouteIn(rp, inRoute).getCommunities().getCommunities(),
          contains(
              StandardCommunity.of(1, 1),
              StandardCommunity.of(1, 2),
              StandardCommunity.of(2, 2),
              StandardCommunity.of(3, 1),
              StandardCommunity.of(3, 2)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("RM_STANDARD_TEST_DELETE_COMM_3_1");
      assertThat(
          processRouteIn(rp, inRoute).getCommunities().getCommunities(),
          contains(
              StandardCommunity.of(1, 1),
              StandardCommunity.of(1, 2),
              StandardCommunity.of(2, 1),
              StandardCommunity.of(2, 2),
              StandardCommunity.of(3, 2)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("RM_STANDARD_TEST_DELETE_COMM_DENY_PERMIT");
      assertThat(
          processRouteIn(rp, inRoute).getCommunities().getCommunities(),
          contains(
              StandardCommunity.of(1, 1),
              StandardCommunity.of(2, 1),
              StandardCommunity.of(2, 2),
              StandardCommunity.of(3, 1),
              StandardCommunity.of(3, 2)));
    }
  }

  @Test
  void testCommSetMatchExpr() throws IOException {
    Ip origNextHopIp = Ip.parse("192.0.2.254");
    Bgpv4Route base =
        Bgpv4Route.testBuilder()
            .setAsPath(AsPath.ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(origNextHopIp)
            .setNetwork(Prefix.parse("10.20.30.0/31"))
            .setTag(0L)
            .build();
    Configuration c = parseConfig("comm_set_match_expr_test");

    // Route-map with match on comm-list with single community.
    // Input route has the same community.
    {
      Bgpv4Route inRoute =
          base.toBuilder().setCommunities(ImmutableSet.of(StandardCommunity.of(1, 1))).build();

      // Use standard comm-lists.
      RoutingPolicy rp = c.getRoutingPolicies().get("Standard_RM1");
      assertThat(processRouteIn(rp, inRoute).getMetric(), equalTo(1L));

      // Use expanded comm-lists.
      rp = c.getRoutingPolicies().get("Expanded_RM1");
      assertThat(processRouteIn(rp, inRoute).getMetric(), equalTo(1L));
    }

    // Route-map with match on comm-list with multiple communities.
    // Input route has the same communities.
    {
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(1, 1), StandardCommunity.of(2, 2)))
              .build();

      // Use standard comm-lists.
      RoutingPolicy rp = c.getRoutingPolicies().get("Standard_RM2");
      assertThat(processRouteIn(rp, inRoute).getMetric(), equalTo(2L));

      // Use expanded comm-lists.
      rp = c.getRoutingPolicies().get("Expanded_RM2");
      assertThat(processRouteIn(rp, inRoute).getMetric(), equalTo(2L));
    }

    // Route-map with match on comm-list with single community.
    // Input route has additional communities.
    {
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(
                      StandardCommunity.of(1, 1),
                      StandardCommunity.of(2, 2),
                      StandardCommunity.of(3, 3)))
              .build();

      // Use standard comm-lists.
      RoutingPolicy rp = c.getRoutingPolicies().get("Standard_RM2");
      assertThat(processRouteIn(rp, inRoute).getMetric(), equalTo(2L));

      // Use expanded comm-lists.
      rp = c.getRoutingPolicies().get("Expanded_RM2");
      assertThat(processRouteIn(rp, inRoute).getMetric(), equalTo(2L));
    }

    // Route-map with match on comm-list with communities.
    // Input route partially matches comm-list.
    {
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(1, 1), StandardCommunity.of(3, 3)))
              .build();

      // Use standard comm-lists.
      RoutingPolicy rp = c.getRoutingPolicies().get("Standard_RM2");
      Bgpv4Route.Builder builder = inRoute.toBuilder();
      rp.process(inRoute, builder, Direction.IN);
      assertThat(builder.build().getMetric(), equalTo(0L));

      // Use expanded comm-lists.
      rp = c.getRoutingPolicies().get("Expanded_RM2");
      builder = inRoute.toBuilder();
      rp.process(inRoute, builder, Direction.IN);
      assertThat(builder.build().getMetric(), equalTo(0L));
    }

    // Route-map with match on comm-list with deny and permit statements on communities.
    // Input route has a community that matches the deny followed by permit.
    {
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(1, 1), StandardCommunity.of(2, 2)))
              .build();

      // Use standard comm-lists.
      RoutingPolicy rp = c.getRoutingPolicies().get("Standard_RM3");
      Bgpv4Route.Builder builder = inRoute.toBuilder();
      rp.process(inRoute, builder, Direction.IN);
      assertThat(builder.build().getMetric(), equalTo(0L));

      // Use expanded comm-lists.
      rp = c.getRoutingPolicies().get("Expanded_RM3");
      builder = inRoute.toBuilder();
      rp.process(inRoute, builder, Direction.IN);
      assertThat(builder.build().getMetric(), equalTo(0L));
    }

    // Test a route-map with expanded comm-lists against an input route whose communities don't
    // satisfy its regex.
    {
      Bgpv4Route inRoute =
          base.toBuilder().setCommunities(ImmutableSet.of(StandardCommunity.of(3, 3))).build();

      RoutingPolicy rp = c.getRoutingPolicies().get("Expanded_RM1");
      Bgpv4Route.Builder builder = inRoute.toBuilder();
      rp.process(inRoute, builder, Direction.IN);
      assertThat(builder.build().getMetric(), equalTo(0L));
    }
  }

  @Test
  void testInterfaceDefinition() throws IOException {
    Configuration c = parseConfig("interface_definition_test");
    assertThat(
        c.getActiveInterfaces()
            .get("eth1")
            .getVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("10.20.40.0"))
            .getIpv4UnicastAddressFamily()
            .getExportPolicySources(),
        hasSize(1));
    assertThat(
        c.getActiveInterfaces()
            .get("bond2")
            .getVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("10.20.50.0"))
            .getIpv4UnicastAddressFamily()
            .getExportPolicySources(),
        hasSize(1));
    assertThat(
        c.getActiveInterfaces()
            .get("eth3")
            .getVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("10.20.60.0"))
            .getIpv4UnicastAddressFamily()
            .getExportPolicySources(),
        hasSize(1));
    assertThat(
        c.getActiveInterfaces()
            .get("bond4")
            .getVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("10.20.70.0"))
            .getIpv4UnicastAddressFamily()
            .getExportPolicySources(),
        hasSize(1));
  }

  @Test
  void testOptionalAddressFamily() throws IOException {
    Configuration c = parseConfig("optional_address_family_identifier");
    assertThat(
        c.getActiveInterfaces()
            .get("eth1")
            .getVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("10.20.50.0"))
            .getIpv4UnicastAddressFamily()
            .getExportPolicySources(),
        hasSize(1));
    assertThat(
        c.getActiveInterfaces()
            .get("eth2")
            .getVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("10.20.60.0"))
            .getIpv4UnicastAddressFamily()
            .getExportPolicySources(),
        hasSize(1));
  }

  @Test
  void testOspfAreaNetwork() throws IOException {
    Configuration c = parseConfig("ospf-network-area");
    assertThat(c.getAllInterfaces().get("eth1").getOspfAreaName(), equalTo(10L));
  }

  @Test
  void testLocalAs() throws IOException {
    Configuration c = parseConfig("local_as_test");
    org.batfish.datamodel.Vrf defaultVrf = c.getDefaultVrf();
    Long neighbor_ip_local_as =
        defaultVrf.getBgpProcess().getActiveNeighbors().get(Ip.parse("2.2.2.2")).getLocalAs();
    assertThat(neighbor_ip_local_as, equalTo(10L));
    Long neighbor_iface_local_as =
        defaultVrf.getBgpProcess().getInterfaceNeighbors().get("bond2").getLocalAs();
    assertThat(neighbor_iface_local_as, equalTo(10L));
  }

  @Test
  void testRouteMapMatchTagNonBgp() throws IOException {
    Configuration c = parseConfig("frr-match-tag-non-bgp");
    RoutingPolicy policy = c.getRoutingPolicies().get("SET_METRIC");
    // Don't crash
    policy.process(
        new ConnectedRoute(Prefix.parse("1.1.1.0/24"), "iface"),
        OspfExternalType2Route.builder(),
        OUT);
  }

  @Test
  void testIpReuse() throws IOException {
    Configuration c = parseConfig("ip_reuse");

    assertThat(
        c.getAllInterfaces(), hasKeys("swp1", "swp2", "swp3", "swp4", "swp5", "lo", "v1", "v2"));
    {
      Interface iface = c.getAllInterfaces().get("swp1");
      assertThat(iface.getAddress(), equalTo(ConcreteInterfaceAddress.parse("10.1.1.2/32")));
      assertThat(
          iface.getAllAddresses(),
          contains(
              ConcreteInterfaceAddress.parse("10.0.0.2/32"),
              ConcreteInterfaceAddress.parse("10.1.1.2/32")));
      assertThat(
          iface.getAdditionalArpIps().accept(_dstIpBdd),
          equalTo(
              AclIpSpace.union(Ip.parse("10.0.0.1").toIpSpace(), Ip.parse("10.1.1.1").toIpSpace())
                  .accept(_dstIpBdd)));
    }
    {
      Interface iface = c.getAllInterfaces().get("swp2");
      assertThat(iface.getAddress(), equalTo(ConcreteInterfaceAddress.parse("10.0.0.1/32")));
      assertThat(iface.getAllAddresses(), contains(ConcreteInterfaceAddress.parse("10.0.0.1/32")));
      assertThat(
          iface.getAdditionalArpIps().accept(_dstIpBdd),
          equalTo(
              AclIpSpace.union(Ip.parse("10.1.1.1").toIpSpace(), Ip.parse("10.1.1.2").toIpSpace())
                  .accept(_dstIpBdd)));
    }
    {
      Interface iface = c.getAllInterfaces().get("swp3");
      assertThat(iface.getAddress(), equalTo(ConcreteInterfaceAddress.parse("10.1.1.1/32")));
      assertThat(iface.getAllAddresses(), contains(ConcreteInterfaceAddress.parse("10.1.1.1/32")));
      assertThat(
          iface.getAdditionalArpIps().accept(_dstIpBdd),
          equalTo(
              AclIpSpace.union(Ip.parse("10.0.0.1").toIpSpace(), Ip.parse("10.0.0.2").toIpSpace())
                  .accept(_dstIpBdd)));
    }
    {
      Interface iface = c.getAllInterfaces().get("swp4");
      assertThat(iface.getAddress(), equalTo(ConcreteInterfaceAddress.parse("10.0.0.1/32")));
      assertThat(iface.getAllAddresses(), contains(ConcreteInterfaceAddress.parse("10.0.0.1/32")));
      assertThat(
          iface.getAdditionalArpIps().accept(_dstIpBdd),
          equalTo(EmptyIpSpace.INSTANCE.accept(_dstIpBdd)));
    }
    {
      Interface iface = c.getAllInterfaces().get("swp5");
      assertThat(iface.getAddress(), equalTo(ConcreteInterfaceAddress.parse("10.1.1.1/32")));
      assertThat(iface.getAllAddresses(), contains(ConcreteInterfaceAddress.parse("10.1.1.1/32")));
      assertThat(
          iface.getAdditionalArpIps().accept(_dstIpBdd),
          equalTo(EmptyIpSpace.INSTANCE.accept(_dstIpBdd)));
    }
  }

  // https://github.com/batfish/batfish/issues/7819
  @Test
  void testIpReuse_differentAddressSamePrefix() throws IOException {
    assertThrows(
        AssertionError.class,
        () -> {
          Configuration c = parseConfig("ip_reuse_different_address_same_prefix");
          assertThat(
              c.getAllInterfaces().get("swp1").getAllAddresses(),
              contains(ConcreteInterfaceAddress.parse("10.2.1.1/24")));
          assertThat(
              c.getAllInterfaces().get("swp2").getAllAddresses(),
              contains(ConcreteInterfaceAddress.parse("10.2.1.2/24")));
        });
  }

  @Test
  void testOspfAddresses() throws IOException {
    Configuration c = parseConfig("ip_reuse");
    assertThat(
        c.getAllInterfaces(), hasKeys("swp1", "swp2", "swp3", "swp4", "swp5", "lo", "v1", "v2"));
    {
      Interface iface = c.getAllInterfaces().get("swp1");
      assertNotNull(iface.getOspfSettings());
      assertThat(
          iface.getOspfSettings().getOspfAddresses().getAddresses(),
          contains(
              ConcreteInterfaceAddress.parse("10.0.0.1/32"),
              ConcreteInterfaceAddress.parse("10.0.0.2/32"),
              ConcreteInterfaceAddress.parse("10.1.1.1/32"),
              ConcreteInterfaceAddress.parse("10.1.1.2/32")));
    }
    {
      Interface iface = c.getAllInterfaces().get("swp2");
      assertNotNull(iface.getOspfSettings());
      assertThat(
          iface.getOspfSettings().getOspfAddresses().getAddresses(),
          contains(
              ConcreteInterfaceAddress.parse("10.0.0.1/32"),
              ConcreteInterfaceAddress.parse("10.1.1.1/32"),
              ConcreteInterfaceAddress.parse("10.1.1.2/32")));
    }
    {
      Interface iface = c.getAllInterfaces().get("swp3");
      assertNotNull(iface.getOspfSettings());
      assertThat(
          iface.getOspfSettings().getOspfAddresses().getAddresses(),
          contains(
              ConcreteInterfaceAddress.parse("10.0.0.1/32"),
              ConcreteInterfaceAddress.parse("10.0.0.2/32"),
              ConcreteInterfaceAddress.parse("10.1.1.1/32")));
    }
    {
      Interface iface = c.getAllInterfaces().get("swp4");
      assertNull(iface.getOspfSettings());
    }
    {
      Interface iface = c.getAllInterfaces().get("swp5");
      // TODO: support OSPF in another VRF
      assertNull(iface.getOspfSettings());
    }
  }

  @Test
  void testOspfUnnumberedLLAs() throws IOException {
    Configuration c = parseConfig("ospf_link_local");
    assertThat(c.getAllInterfaces(), hasKeys("swp1", "swp2", "swp3", "swp4", "swp5", "swp6", "lo"));
    {
      Interface iface = c.getAllInterfaces().get("swp1");
      assertThat(iface.getAddress(), equalTo(ConcreteInterfaceAddress.parse("10.0.0.1/32")));
      assertThat(
          iface.getAllAddresses(),
          containsInAnyOrder(
              equalTo(ConcreteInterfaceAddress.parse("10.0.0.1/32")),
              instanceOf(LinkLocalAddress.class)));
    }
    {
      Interface iface = c.getAllInterfaces().get("swp2");
      assertThat(iface.getAddress(), instanceOf(LinkLocalAddress.class));
      assertThat(iface.getAllAddresses(), contains(instanceOf(LinkLocalAddress.class)));
    }
    {
      Interface iface = c.getAllInterfaces().get("swp3");
      assertNull(iface.getAddress());
      assertThat(iface.getAllAddresses(), empty());
    }
    {
      Interface iface = c.getAllInterfaces().get("swp4");
      assertNull(iface.getAddress());
      assertThat(iface.getAllAddresses(), empty());
    }
    {
      Interface iface = c.getAllInterfaces().get("swp5");
      assertNull(iface.getAddress());
      assertThat(iface.getAllAddresses(), empty());
    }
    {
      Interface iface = c.getAllInterfaces().get("swp6");
      assertNull(iface.getAddress());
      assertThat(iface.getAllAddresses(), empty());
    }
    {
      Interface iface = c.getAllInterfaces().get("lo");
      assertNull(iface.getAddress());
      assertThat(iface.getAllAddresses(), empty());
    }
  }

  @Test
  void testLoopbackInterfaceType() throws IOException {
    Configuration c = parseConfig("loopback");
    assertThat(c.getAllInterfaces(), hasKeys("lo"));
    assertThat(c.getAllInterfaces().get("lo").getInterfaceType(), equalTo(InterfaceType.LOOPBACK));
  }

  @Test
  void testAggregateAddressExtraction() {
    String hostname = "frr-aggregate-address";
    CumulusConcatenatedConfiguration vc = parseVendorConfig(hostname);
    Map<Prefix, BgpVrfAddressFamilyAggregateNetworkConfiguration> aggs =
        vc.getFrrConfiguration()
            .getBgpProcess()
            .getDefaultVrf()
            .getIpv4Unicast()
            .getAggregateNetworks();
    assertThat(aggs, aMapWithSize(9));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.1.0.0/16")),
            equalTo(
                new BgpVrfAddressFamilyAggregateNetworkConfiguration(
                    false, false, null, null, false, null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.2.0.0/16")),
            equalTo(
                new BgpVrfAddressFamilyAggregateNetworkConfiguration(
                    false, false, null, "rm1", false, null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.1.0.0/16")),
            equalTo(
                new BgpVrfAddressFamilyAggregateNetworkConfiguration(
                    true, false, null, null, false, null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.2.0.0/16")),
            equalTo(
                new BgpVrfAddressFamilyAggregateNetworkConfiguration(
                    true, false, null, "rm2", false, null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.1.0.0/16")),
            equalTo(
                new BgpVrfAddressFamilyAggregateNetworkConfiguration(
                    false, false, null, null, true, null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.2.0.0/16")),
            equalTo(
                new BgpVrfAddressFamilyAggregateNetworkConfiguration(
                    false, false, null, null, false, "sm1"))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.3.0.0/16")),
            equalTo(
                new BgpVrfAddressFamilyAggregateNetworkConfiguration(
                    false, false, null, null, true, "sm2"))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("4.0.0.0/16")),
            equalTo(
                new BgpVrfAddressFamilyAggregateNetworkConfiguration(
                    false, false, null, "undefined", false, "undefined"))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("5.0.0.0/16")),
            equalTo(
                new BgpVrfAddressFamilyAggregateNetworkConfiguration(
                    false, true, OriginType.INCOMPLETE, null, false, null))));
  }

  @Test
  void testAggregateAddressConversion() throws IOException {
    String hostname = "frr-aggregate-address";
    Configuration c = parseConfig(hostname);

    Map<Prefix, BgpAggregate> aggs = c.getDefaultVrf().getBgpProcess().getAggregates();
    assertThat(aggs, aMapWithSize(9));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.1.0.0/16")),
            equalTo(BgpAggregate.of(Prefix.parse("1.1.0.0/16"), null, null, null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.2.0.0/16")),
            equalTo(BgpAggregate.of(Prefix.parse("1.2.0.0/16"), null, null, "rm1"))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.1.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("2.1.0.0/16"),
                    null,
                    // TODO: generation policy should incorporate as-set
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.2.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("2.2.0.0/16"),
                    null,
                    // TODO: generation policy should incorporate as-set
                    null,
                    "rm2"))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.1.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("3.1.0.0/16"),
                    SUMMARY_ONLY_SUPPRESSION_POLICY_NAME,
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.2.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("3.2.0.0/16"),
                    // TODO: suppression policy should incorporate suppress-map
                    null,
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.3.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("3.3.0.0/16"),
                    // TODO: suppression policy should incorporate suppress-map and ignore
                    //       summary-only.
                    SUMMARY_ONLY_SUPPRESSION_POLICY_NAME,
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("4.0.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("4.0.0.0/16"),
                    // TODO: verify undefined route-map treated as omitted
                    null,
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("5.0.0.0/16")),
            // TODO: implement matching-med-only and origin
            equalTo(BgpAggregate.of(Prefix.parse("5.0.0.0/16"), null, null, null))));
  }

  @Test
  void testCommunityListReferenceTracking() throws IOException {
    String hostname = "community_list_reference_tracking";
    IBatfish batfish = getBatfishForConfigurationNames(hostname);

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertTrue(ccae.getUndefinedReferences().get("configs/" + hostname).isEmpty());
  }
}
