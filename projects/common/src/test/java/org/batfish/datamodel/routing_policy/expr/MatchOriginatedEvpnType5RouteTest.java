package org.batfish.datamodel.routing_policy.expr;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.testing.EqualsTester;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.util.BatfishObjectMapper;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.EvpnType5Route;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.NetworkFactory;
import org.batfish.datamodel.OriginMechanism;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.ReceivedFromIp;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.bgp.RouteDistinguisher;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopVtep;
import org.batfish.datamodel.routing_policy.Environment;
import org.junit.jupiter.api.Test;

/** Tests of {@link MatchOriginatedEvpnType5Route} */
class MatchOriginatedEvpnType5RouteTest {
  @Test
  void testEquals() {
    new EqualsTester()
        .addEqualityGroup(
            MatchOriginatedEvpnType5Route.instance(), MatchOriginatedEvpnType5Route.instance())
        .testEquals();
  }

  @Test
  void testSerialization() {
    MatchOriginatedEvpnType5Route expr = MatchOriginatedEvpnType5Route.instance();
    assertThat(SerializationUtils.clone(expr), equalTo(expr));
    assertThat(BatfishObjectMapper.clone(expr, BooleanExpr.class), equalTo(expr));
  }

  @Test
  void testMatches() {
    NetworkFactory nf = new NetworkFactory();
    Configuration c =
        nf.configurationBuilder()
            .setHostname("n1")
            .setConfigurationFormat(ConfigurationFormat.JUNIPER)
            .build();
    nf.vrfBuilder().setName(Configuration.DEFAULT_VRF_NAME).setOwner(c).build();
    Environment.Builder eb = Environment.builder(c);
    MatchOriginatedEvpnType5Route expr = MatchOriginatedEvpnType5Route.instance();

    EvpnType5Route originated =
        EvpnType5Route.builder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setNextHop(NextHopDiscard.instance())
            .setOriginatorIp(Ip.parse("1.1.1.1"))
            .setOriginMechanism(OriginMechanism.LEARNED)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("3.3.3.3")))
            .setRouteDistinguisher(RouteDistinguisher.from(1L, 1L))
            .setVni(100)
            .build();
    assertTrue(expr.evaluate(eb.setOriginalRoute(originated).build()).getBooleanValue());

    EvpnType5Route received =
        originated.toBuilder().setNextHop(NextHopVtep.of(100, Ip.parse("2.2.2.2"))).build();
    assertFalse(expr.evaluate(eb.setOriginalRoute(received).build()).getBooleanValue());

    Bgpv4Route bgp =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setNextHop(NextHopDiscard.instance())
            .build();
    assertFalse(expr.evaluate(eb.setOriginalRoute(bgp).build()).getBooleanValue());
  }
}
