package org.batfish.grammar.flatjuniper;

import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Iterables;
import java.io.File;
import java.io.IOException;
import org.batfish.datamodel.BgpPeerConfig;
import org.batfish.datamodel.BgpSessionProperties;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.routing_policy.Environment.Direction;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.main.Batfish;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosEvpnRouteTargetFilterTest {

  @TempDir public File _folder;

  private Configuration parse(String hostname) throws IOException {
    Batfish batfish = getBatfish(_folder, hostname);
    return batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
  }

  private static BgpPeerConfig ibgpPeer(Configuration c) {
    return Iterables.find(
        c.getDefaultVrf().getBgpProcess().getActiveNeighbors().values(),
        p -> p.getPeerAddress().equals(Ip.parse("192.0.2.2")));
  }

  /** Whether the policy accepts a route with route target {@code 65000:rt}, unchanged. */
  private static boolean accepts(RoutingPolicy policy, int rt) {
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("10.0.0.0/24"))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.IBGP)
            .setCommunities(ImmutableSet.of(ExtendedCommunity.target(65000L, rt)))
            .build();
    BgpSessionProperties session =
        BgpSessionProperties.builder()
            .setLocalAs(65000L)
            .setRemoteAs(65000L)
            .setLocalIp(Ip.parse("192.0.2.1"))
            .setRemoteIp(Ip.parse("192.0.2.2"))
            .build();
    Bgpv4Route.Builder out = route.toBuilder();
    boolean accepted = policy.processBgpRoute(route, out, session, Direction.IN, null);
    assertThat(out.build(), equalTo(route));
    return accepted;
  }

  @Test
  void testDiscardsRoutesNoInstanceImports() throws IOException {
    Configuration c = parse("junos-evpn-rt-filter");
    RoutingPolicy policy =
        c.getRoutingPolicies().get(ibgpPeer(c).getEvpnAddressFamily().getImportPolicy());

    // vrf-target of an instance, both vrf-import policies, switch-options, and vni-options
    for (int rt : new int[] {1, 2, 3, 100, 4}) {
      assertTrue(accepts(policy, rt), "route target " + rt);
    }
    assertFalse(accepts(policy, 9));
  }

  @Test
  void testKeepsAllRoutes() throws IOException {
    for (String suffix :
        new String[] {"cluster", "keep-all", "ebgp", "auto", "mac-vrf", "accept-all"}) {
      String hostname = "junos-evpn-rt-filter-" + suffix;
      assertThat(
          hostname,
          ibgpPeer(parse(hostname)).getEvpnAddressFamily().getImportPolicy(),
          nullValue());
    }
  }
}
