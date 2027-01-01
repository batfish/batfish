package org.batfish.vendor.arista.grammar;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.batfish.common.util.Resources.readResource;
import static org.batfish.datamodel.Names.generatedBgpPeerEvpnExportPolicyName;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasConfigurationFormat;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasNumReferrers;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasUndefinedReference;
import static org.batfish.datamodel.matchers.MapMatchers.hasKeys;
import static org.batfish.main.BatfishTestUtils.DUMMY_SNAPSHOT_1;
import static org.batfish.main.BatfishTestUtils.configureBatfishTestSettings;
import static org.batfish.vendor.arista.representation.AristaStructureType.EXTCOMMUNITY_LIST;
import static org.batfish.vendor.arista.representation.AristaStructureUsage.ROUTE_MAP_MATCH_EXTCOMMUNITY_LIST;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableSet;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.antlr.v4.runtime.ParserRuleContext;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.BatfishLogger;
import org.batfish.common.Warnings;
import org.batfish.common.matchers.ParseWarningMatchers;
import org.batfish.common.plugin.IBatfish;
import org.batfish.config.Settings;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.BgpSessionProperties;
import org.batfish.datamodel.BgpSessionProperties.SessionType;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.datamodel.bgp.community.Community;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.bgp.community.LargeCommunity;
import org.batfish.datamodel.bgp.community.StandardCommunity;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.routing_policy.Environment;
import org.batfish.datamodel.routing_policy.Environment.Direction;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.grammar.silent_syntax.SilentSyntaxCollection;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.vendor.arista.representation.AristaConfiguration;
import org.batfish.vendor.arista.representation.RouteMap;
import org.batfish.vendor.arista.representation.RouteMapClause;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@ParametersAreNonnullByDefault
class AristaRouteMapTest {
  private static final String TESTCONFIGS_PREFIX = "org/batfish/vendor/arista/grammar/testconfigs/";

  @TempDir public File _folder;

  private static @Nonnull AristaConfiguration parseVendorConfig(String hostname) {
    String src = readResource(TESTCONFIGS_PREFIX + hostname, UTF_8);
    Settings settings = new Settings();
    configureBatfishTestSettings(settings);
    AristaCombinedParser parser = new AristaCombinedParser(src, settings);
    Warnings warnings = new Warnings(true, true, true);
    AristaControlPlaneExtractor extractor =
        new AristaControlPlaneExtractor(
            src, parser, ConfigurationFormat.ARISTA, warnings, new SilentSyntaxCollection());
    ParserRuleContext tree =
        Batfish.parse(parser, new BatfishLogger(BatfishLogger.LEVELSTR_FATAL, false), settings);
    extractor.processParseTree(DUMMY_SNAPSHOT_1, tree);
    AristaConfiguration vendorConfiguration =
        (AristaConfiguration) extractor.getVendorConfiguration();
    vendorConfiguration.setFilename(TESTCONFIGS_PREFIX + hostname);
    // crash if not serializable
    AristaConfiguration cloned = SerializationUtils.clone(vendorConfiguration);
    // restore warnings after cloning.
    cloned.setWarnings(warnings);
    return cloned;
  }

  private @Nonnull Batfish getBatfishForConfigurationNames(String... configurationNames)
      throws IOException {
    String[] names =
        Arrays.stream(configurationNames).map(s -> TESTCONFIGS_PREFIX + s).toArray(String[]::new);
    return BatfishTestUtils.getBatfishForTextConfigs(_folder, names);
  }

  private @Nonnull Configuration parseConfig(String hostname) {
    try {
      Map<String, Configuration> configs = parseTextConfigs(hostname);
      String canonicalHostname = hostname.toLowerCase();
      assertThat(configs, hasKey(canonicalHostname));
      Configuration c = configs.get(canonicalHostname);
      assertThat(c, hasConfigurationFormat(ConfigurationFormat.ARISTA));
      return c;
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  private @Nonnull Map<String, Configuration> parseTextConfigs(String... configurationNames)
      throws IOException {
    IBatfish iBatfish = getBatfishForConfigurationNames(configurationNames);
    return iBatfish.loadConfigurations(iBatfish.getSnapshot());
  }

  private static void assertRoutingPolicyDeniesRoute(
      RoutingPolicy routingPolicy, AbstractRoute route) {
    assertFalse(
        routingPolicy.process(
            route, Bgpv4Route.testBuilder().setNetwork(route.getNetwork()), Direction.OUT));
  }

  private static @Nonnull Bgpv4Route processRouteIn(RoutingPolicy routingPolicy, Bgpv4Route route) {
    Bgpv4Route.Builder builder = route.toBuilder();
    assertTrue(routingPolicy.process(route, builder, Direction.IN));
    return builder.build();
  }

  @Test
  void testRouteMap() {
    Configuration c = parseConfig("arista_route_map");
    final Ip origNextHopIp = Ip.parse("192.0.2.254");
    final Bgpv4Route baseBgpRoute =
        Bgpv4Route.testBuilder()
            .setAsPath(AsPath.ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(origNextHopIp)
            .setNetwork(Prefix.ZERO)
            .setTag(0L)
            .build();
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("SET_DISTANCE");
      assertThat(rp, notNullValue());
      Bgpv4Route processed = processRouteIn(rp, baseBgpRoute);
      assertThat(processed.getAdministrativeCost(), equalTo(180L));
    }
  }

  @Test
  void testSetAsPathReplacement() {
    Configuration c = parseConfig("arista_route_map_as_path_replacement");
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setAsPath(AsPath.ofSingletonAsSets(65001L, 65011L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHop(NextHopDiscard.instance())
            .setNetwork(Prefix.ZERO)
            .build();
    // session from the remote node (65001) to this node (local-as 65100)
    BgpSessionProperties session =
        BgpSessionProperties.builder()
            .setLocalAs(65100L)
            .setRemoteAs(65001L)
            .setLocalIp(Ip.parse("10.0.0.0"))
            .setRemoteIp(Ip.parse("10.0.0.1"))
            .setSessionType(SessionType.EBGP_SINGLEHOP)
            .build();
    RoutingPolicy list = c.getRoutingPolicies().get("LIST");
    RoutingPolicy none = c.getRoutingPolicies().get("NONE");
    RoutingPolicy auto = c.getRoutingPolicies().get("AUTO");

    for (Direction direction : Direction.values()) {
      assertThat(
          processRoute(c, list, route, session, direction),
          equalTo(AsPath.ofSingletonAsSets(65098L, 65097L)));
      assertThat(processRoute(c, none, route, session, direction), equalTo(AsPath.empty()));
    }
    // auto is the neighbor's AS inbound and the session's local AS outbound
    assertThat(
        processRoute(c, auto, route, session, Direction.IN),
        equalTo(AsPath.ofSingletonAsSets(65001L)));
    assertThat(
        processRoute(c, auto, route, session, Direction.OUT),
        equalTo(AsPath.ofSingletonAsSets(65100L)));

    // Without a BGP session, as in redistribution, the route has no AS path to replace.
    Bgpv4Route local = route.toBuilder().setAsPath(AsPath.empty()).build();
    assertThat(
        processRoute(c, list, local, null, Direction.OUT),
        equalTo(AsPath.ofSingletonAsSets(65098L, 65097L)));
    assertThat(processRoute(c, none, local, null, Direction.OUT), equalTo(AsPath.empty()));
    assertThat(processRoute(c, auto, local, null, Direction.OUT), equalTo(AsPath.empty()));
  }

  private static @Nonnull AsPath processRoute(
      Configuration c,
      RoutingPolicy policy,
      Bgpv4Route route,
      @Nullable BgpSessionProperties session,
      Direction direction) {
    Bgpv4Route.Builder builder = route.toBuilder();
    Environment environment =
        Environment.builder(c)
            .setOriginalRoute(route)
            .setOutputRoute(builder)
            .setBgpSessionProperties(session)
            .setDirection(direction)
            .build();
    assertTrue(policy.call(environment).getBooleanValue());
    return builder.build().getAsPath();
  }

  @Test
  void testMisconfiguredRouteMapExtraction() {
    AristaConfiguration c = parseVendorConfig("arista_route_map_misconfigured");
    RouteMap map = c.getRouteMaps().get("MAP");
    assertThat(map, notNullValue());
    assertThat(map.getClauses(), hasKeys(10, 30, 40));
    // Undefined continue is extracted.
    RouteMapClause clause10 = map.getClauses().get(10);
    assertThat(clause10.getContinueLine().getTarget(), equalTo(20));
    // Loop continue not even extracted.
    RouteMapClause clause30 = map.getClauses().get(30);
    assertThat(clause30.getContinueLine(), nullValue());
    // Warnings
    assertThat(
        c.getWarnings().getParseWarnings(),
        hasItem(
            ParseWarningMatchers.hasComment(
                "Route-map MAP entry 30: continue 10 introduces a loop")));
  }

  @Test
  void testMisconfiguredRouteMapConversion() {
    Configuration c = parseConfig("arista_route_map_misconfigured");
    final Bgpv4Route testRoute =
        Bgpv4Route.testBuilder()
            .setAsPath(AsPath.ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHop(NextHopDiscard.instance())
            .setNetwork(Prefix.ZERO)
            .setTag(1L)
            .build();
    RoutingPolicy rp = c.getRoutingPolicies().get("MAP");
    assertThat(rp, notNullValue());
    {
      // Tag 1 is matched by first term, and the continue is ignored.
      Bgpv4Route processed = processRouteIn(rp, testRoute);
      assertThat(processed.getLocalPreference(), equalTo(75L));
    }
    {
      // Not tag 1 is not matched by first term, and the unconditional deny is applied.
      // Loop does not happen (continue 10), nor does term 40 get applied.
      assertRoutingPolicyDeniesRoute(rp, testRoute.toBuilder().setTag(0L).build());
    }
  }

  @Test
  void testSetExtcommunityRt() {
    Configuration c = parseConfig("arista_route_map_set_extcommunity_rt");
    Community marker = StandardCommunity.of(100, 1);
    Community rt1 = ExtendedCommunity.target(1L, 1L);
    Community rt2 = ExtendedCommunity.target(2L, 2L);
    Community rt20 = ExtendedCommunity.target(20L, 20L);
    Community rt30 = ExtendedCommunity.target(30L, 30L);
    Community soo = ExtendedCommunity.of(0x0003, 3L, 3L);
    Community encapsulation = ExtendedCommunity.encapsulation(8);
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHop(NextHopDiscard.instance())
            .setNetwork(Prefix.ZERO)
            .setCommunities(ImmutableSet.of(marker, rt1, rt2, soo, encapsulation))
            .build();

    assertThat(
        communitiesAfter(c, "REPLACE", route), containsInAnyOrder(marker, encapsulation, rt20));
    assertThat(
        communitiesAfter(c, "REPLACE_TWO", route),
        containsInAnyOrder(marker, encapsulation, rt20, rt30));
    assertThat(
        communitiesAfter(c, "ADDITIVE", route),
        containsInAnyOrder(marker, encapsulation, soo, rt1, rt2, rt20));
    assertThat(
        communitiesAfter(c, "DELETE", route), containsInAnyOrder(marker, encapsulation, soo, rt2));
    assertThat(
        communitiesAfter(c, "FORMS", route),
        containsInAnyOrder(
            marker,
            encapsulation,
            ExtendedCommunity.of(0x0102, Ip.parse("10.0.0.1"), 2L),
            ExtendedCommunity.target((1L << 16) + 2, 3L),
            ExtendedCommunity.target(4200000000L, 4L),
            ExtendedCommunity.target(5L, 100000L)));
    assertThat(
        communitiesAfter(c, "WITH_COMMUNITY", route),
        containsInAnyOrder(StandardCommunity.of(100, 2), encapsulation, rt20));
    assertThat(
        communitiesAfter(c, "TWO_LINES", route),
        containsInAnyOrder(marker, encapsulation, soo, rt2, rt20));
    assertThat(
        communitiesAfter(c, "OUT_OF_RANGE", route),
        containsInAnyOrder(marker, encapsulation, rt20));

    Community soo30 = ExtendedCommunity.of(0x0003, 30L, 30L);
    assertThat(communitiesAfter(c, "SOO", route), containsInAnyOrder(marker, encapsulation, soo30));
    assertThat(
        communitiesAfter(c, "RT_SOO", route),
        containsInAnyOrder(marker, encapsulation, rt20, soo30));
    assertThat(
        communitiesAfter(c, "SOO_ADDITIVE", route),
        containsInAnyOrder(marker, encapsulation, soo, rt1, rt2, rt20, soo30));
    assertThat(
        communitiesAfter(c, "SOO_DELETE", route),
        containsInAnyOrder(marker, encapsulation, rt1, rt2));
    assertThat(
        communitiesAfter(c, "SOO_FORMS", route),
        containsInAnyOrder(
            marker,
            encapsulation,
            ExtendedCommunity.of(0x0103, Ip.parse("10.0.0.1"), 2L),
            ExtendedCommunity.of(0x0203, 4200000000L, 4L)));
    assertThat(
        communitiesAfter(c, "SOO_OUT_OF_RANGE", route),
        containsInAnyOrder(marker, encapsulation, rt20));
  }

  @Test
  void testMatchExtcommunity() {
    Configuration c = parseConfig("arista_route_map_match_extcommunity");
    Community rt1 = ExtendedCommunity.target(1L, 1L);
    Community rt2 = ExtendedCommunity.target(2L, 2L);
    Community soo = ExtendedCommunity.of(0x0003, 3L, 3L);
    Community rtIp = ExtendedCommunity.of(0x0102, Ip.parse("10.0.0.1"), 2L);
    Community rtLong = ExtendedCommunity.target(4200000000L, 4L);

    assertMatches(c, "RT1", rt1);
    assertMatches(c, "RT1", rt1, rt2);
    assertDenies(c, "RT1");
    assertDenies(c, "RT1", rt2);
    // A site of origin is not a route target.
    assertDenies(c, "RT1", ExtendedCommunity.of(0x0003, 1L, 1L));

    // Every community on a line must be present.
    assertMatches(c, "BOTH", rt1, soo);
    assertDenies(c, "BOTH", rt1);
    assertDenies(c, "BOTH", soo);

    // The first line that matches decides.
    assertMatches(c, "DENY_FIRST", rt1);
    assertDenies(c, "DENY_FIRST", rt1, rt2);

    assertMatches(c, "FORMS", rtIp);
    assertMatches(c, "FORMS", rtLong);
    assertDenies(c, "FORMS", rt1);

    // Any one of the named lists.
    assertMatches(c, "EITHER", rt1, soo);
    assertMatches(c, "EITHER", rtIp);
    assertDenies(c, "EITHER", rt1);

    assertDenies(c, "UNDEFINED", rt1);
    // The only line of BAD is invalid.
    assertDenies(c, "BAD", rt1);
  }

  @Test
  void testMatchExtcommunityStructures() throws IOException {
    String hostname = "arista_route_map_match_extcommunity";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + hostname;

    assertThat(ccae, hasNumReferrers(filename, EXTCOMMUNITY_LIST, "BOTH", 2));
    assertThat(ccae, hasNumReferrers(filename, EXTCOMMUNITY_LIST, "UNUSED", 0));
    assertThat(
        ccae,
        hasUndefinedReference(
            filename, EXTCOMMUNITY_LIST, "NOPE", ROUTE_MAP_MATCH_EXTCOMMUNITY_LIST));
  }

  @Test
  void testMatchExtcommunityWarnings() {
    AristaConfiguration vc = parseVendorConfig("arista_route_map_match_extcommunity");
    assertThat(
        vc.getWarnings().getParseWarnings(),
        contains(
            ParseWarningMatchers.hasComment(
                "RISK: Invalid route target: 4200000000:100000 (the number after the colon is at"
                    + " most 65535 here)")));
  }

  private static void assertMatches(Configuration c, String routeMap, Community... communities) {
    processRouteIn(c.getRoutingPolicies().get(routeMap), routeWith(communities));
  }

  private static void assertDenies(Configuration c, String routeMap, Community... communities) {
    assertRoutingPolicyDeniesRoute(c.getRoutingPolicies().get(routeMap), routeWith(communities));
  }

  private static @Nonnull Bgpv4Route routeWith(Community... communities) {
    return Bgpv4Route.testBuilder()
        .setOriginatorIp(Ip.ZERO)
        .setOriginType(OriginType.INCOMPLETE)
        .setProtocol(RoutingProtocol.BGP)
        .setNextHop(NextHopDiscard.instance())
        .setNetwork(Prefix.ZERO)
        .setCommunities(ImmutableSet.copyOf(communities))
        .build();
  }

  @Test
  void testSetCommunityCombined() {
    Configuration c = parseConfig("arista_route_map_set_community_combined");
    Community c3 = StandardCommunity.of(3, 3);
    Community c7 = StandardCommunity.of(7, 7);
    Community c8 = StandardCommunity.of(8, 8);
    Community c100 = StandardCommunity.of(100, 1);
    Bgpv4Route route = routeWith(c3, c100);

    assertThat(communitiesAfter(c, "ADD_DELETE", route), containsInAnyOrder(c3, c7));
    // The delete applies after the additive line.
    assertThat(communitiesAfter(c, "ADD_DELETE_SAME", route), containsInAnyOrder(c3, c100));
    assertThat(communitiesAfter(c, "LIST_ADD_DELETE", route), containsInAnyOrder(c3, c7));
    assertThat(communitiesAfter(c, "ADD_LIST_DELETE", route), containsInAnyOrder(c3, c7));
    assertThat(communitiesAfter(c, "ADD_LIST_ADD", route), containsInAnyOrder(c3, c100, c7, c8));
    assertThat(
        communitiesAfter(c, "WITH_EXTCOMMUNITY", route),
        containsInAnyOrder(c3, c7, ExtendedCommunity.target(20L, 20L)));
  }

  @Test
  void testSetLargeCommunity() {
    Configuration c = parseConfig("arista_route_map_set_large_community");
    Community standard = StandardCommunity.of(100, 1);
    Community extended = ExtendedCommunity.target(1L, 1L);
    Community large1 = LargeCommunity.of(1, 1, 1);
    Community large2 = LargeCommunity.of(2, 2, 2);
    Community set = LargeCommunity.of(65001, 1, 1);
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHop(NextHopDiscard.instance())
            .setNetwork(Prefix.ZERO)
            .setCommunities(ImmutableSet.of(standard, extended, large1, large2))
            .build();

    assertThat(communitiesAfter(c, "REPLACE", route), containsInAnyOrder(standard, extended, set));
    assertThat(
        communitiesAfter(c, "REPLACE_TWO", route),
        containsInAnyOrder(
            standard, extended, set, LargeCommunity.of(4294967295L, 4294967295L, 4294967295L)));
    assertThat(
        communitiesAfter(c, "ADDITIVE", route),
        containsInAnyOrder(standard, extended, large1, large2, set));
    assertThat(
        communitiesAfter(c, "DELETE", route), containsInAnyOrder(standard, extended, large2));
    assertThat(communitiesAfter(c, "NONE", route), containsInAnyOrder(standard, extended));
    assertThat(
        communitiesAfter(c, "WITH_OTHERS", route),
        containsInAnyOrder(StandardCommunity.of(100, 2), ExtendedCommunity.target(20L, 20L), set));
  }

  private static @Nonnull Set<Community> communitiesAfter(
      Configuration c, String routeMap, Bgpv4Route route) {
    return processRouteIn(c.getRoutingPolicies().get(routeMap), route)
        .getCommunities()
        .getCommunities();
  }

  @Test
  void testSetExtcommunityRtWarnings() {
    AristaConfiguration vc = parseVendorConfig("arista_route_map_set_extcommunity_rt");
    assertThat(
        vc.getWarnings().getParseWarnings(),
        contains(
            ParseWarningMatchers.hasComment(
                "RISK: Invalid route target: 4200000000:100000 (the number after the colon is at"
                    + " most 65535 here)"),
            ParseWarningMatchers.hasComment(
                "RISK: Invalid route target: 0.0.1.6:100000 (the number after the colon is at most"
                    + " 65535 here)"),
            ParseWarningMatchers.hasComment(
                "RISK: Invalid site of origin: 4200000000:100000 (the number after the colon is at"
                    + " most 65535 here)")));
  }

  @Test
  void testEvpnNeighborRouteMapOut() {
    Configuration c = parseConfig("arista_bgp_evpn_route_map_out");
    RoutingPolicy policy =
        c.getRoutingPolicies().get(generatedBgpPeerEvpnExportPolicyName("default", "10.255.0.2"));
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHop(NextHopDiscard.instance())
            .setNetwork(Prefix.ZERO)
            .setCommunities(
                ImmutableSet.of(StandardCommunity.of(100, 1), ExtendedCommunity.target(1L, 1L)))
            .build();
    Bgpv4Route.Builder builder = route.toBuilder();
    assertTrue(policy.process(route, builder, Direction.OUT));
    assertThat(
        builder.build().getCommunities().getCommunities(),
        containsInAnyOrder(StandardCommunity.of(100, 1), ExtendedCommunity.target(20L, 20L)));
    // RT-OUT denies what it does not match.
    assertRoutingPolicyDeniesRoute(
        policy, route.toBuilder().setCommunities(ImmutableSet.of()).build());
  }
}
