package org.batfish.grammar.flatjuniper;

import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.batfish.grammar.JunosGrammarTestUtils.getVendorConfiguration;
import static org.batfish.representation.juniper.RoutingInformationBase.RIB_IPV4_UNICAST;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.StaticRoute;
import org.batfish.datamodel.routing_policy.Environment.Direction;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.main.Batfish;
import org.batfish.representation.juniper.StaticRouteV4;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosStaticRouteAsPathTest {

  private static final Prefix PREFIX = Prefix.parse("198.51.100.0/24");
  private static final Prefix OTHER_PREFIX = Prefix.parse("203.0.113.0/24");
  private static final Prefix AS_SET_PREFIX = Prefix.parse("192.0.2.0/24");

  @TempDir public File _folder;

  @Test
  void testExportedPath() throws IOException {
    String hostname = "static-route-as-path";
    Batfish batfish = getBatfish(_folder, hostname);
    assertThat(getParseWarnings(batfish, hostname), empty());
    Configuration configuration = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    BgpActivePeerConfig peer =
        configuration
            .getDefaultVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("192.0.2.2"));
    RoutingPolicy exportPolicy =
        configuration
            .getRoutingPolicies()
            .get(peer.getIpv4UnicastAddressFamily().getExportPolicy());

    // The export policy's prepend goes in front of the static route's path.
    assertThat(
        export(exportPolicy, PREFIX),
        equalTo(AsPath.ofSingletonAsSets(65000L, 3333L, 111L, 1222L)));
    assertThat(export(exportPolicy, OTHER_PREFIX), equalTo(AsPath.ofSingletonAsSets(65000L)));
  }

  private static AsPath export(RoutingPolicy policy, Prefix prefix) {
    StaticRoute inputRoute = StaticRoute.testBuilder().setNetwork(prefix).build();
    Bgpv4Route.Builder outputRoute = Bgpv4Route.testBuilder().setNetwork(prefix);
    assertThat(policy.process(inputRoute, outputRoute, Direction.OUT), equalTo(true));
    return outputRoute.build().getAsPath();
  }

  @Test
  void testDefaultsAndAsSet() throws IOException {
    String hostname = "static-route-as-path-defaults";
    Batfish batfish = getBatfish(_folder, hostname);
    Map<Prefix, StaticRouteV4> routes =
        getVendorConfiguration(batfish, hostname)
            .getMasterLogicalSystem()
            .getDefaultRoutingInstance()
            .getRibs()
            .get(RIB_IPV4_UNICAST)
            .getStaticRoutes();
    assertThat(routes.get(PREFIX).getAsPath(), contains(3333L));
    assertThat(routes.get(OTHER_PREFIX).getAsPath(), contains(111L, 1222L));
    // AS sets are not supported, so the route's path is not set and it inherits the defaults'.
    assertThat(routes.get(AS_SET_PREFIX).getAsPath(), contains(3333L));
    assertThat(getParseWarnings(batfish, hostname), hasSize(1));
  }
}
