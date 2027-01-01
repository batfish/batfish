package org.batfish.datamodel;

import static org.batfish.datamodel.OriginMechanism.GENERATED;
import static org.batfish.datamodel.OriginMechanism.LEARNED;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.sameInstance;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.testing.EqualsTester;
import java.io.IOException;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.util.BatfishObjectMapper;
import org.batfish.datamodel.bgp.RouteDistinguisher;
import org.batfish.datamodel.bgp.TunnelEncapsulationAttribute;
import org.batfish.datamodel.bgp.community.StandardCommunity;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.junit.jupiter.api.Test;

class BgpRouteTest {
  @Test
  void testBgpRouteAttributesJavaSerialization() {
    BgpRoute.BgpRouteAttributes attributes =
        BgpRoute.BgpRouteAttributes.create(
            AsPath.ofSingletonAsSets(1L, 1L),
            ImmutableSet.of(1L),
            CommunitySet.of(StandardCommunity.of(1L)),
            10,
            11,
            Ip.parse("1.1.1.1"),
            LEARNED,
            OriginType.IGP,
            RoutingProtocol.BGP,
            true,
            RoutingProtocol.STATIC,
            1);
    assertThat(SerializationUtils.clone(attributes), equalTo(attributes));
  }

  @Test
  void testBgpRouteAttributesJsonSerialization() {
    // Test using a Bgpv4Route since BgpRouteAttributes does not have JSON tags
    Bgpv4Route br =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setAsPath(AsPath.ofSingletonAsSets(1L, 1L))
            .setClusterList(ImmutableSet.of(1L))
            .setCommunities(ImmutableSet.of(StandardCommunity.of(1L)))
            .setLocalPreference(10)
            .setMetric(11)
            .setOriginatorIp(Ip.parse("1.1.1.1"))
            .setOriginMechanism(LEARNED)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .setReceivedFromRouteReflectorClient(true)
            .setSrcProtocol(RoutingProtocol.STATIC)
            .setTunnelEncapsulationAttribute(new TunnelEncapsulationAttribute(Ip.parse("1.1.1.1")))
            .setWeight(1)
            .build();
    assertThat(BatfishObjectMapper.clone(br, Bgpv4Route.class), equalTo(br));
  }

  @Test
  void testBgpRouteAttributesEquals() {
    // Test using a Bgpv4Route since BgpRouteAttributes does not have a builder
    Bgpv4Route.Builder brb =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setAsPath(AsPath.ofSingletonAsSets(1L, 1L))
            .setClusterList(ImmutableSet.of(1L))
            .setCommunities(ImmutableSet.of(StandardCommunity.of(1L)))
            .setLocalPreference(10)
            .setMetric(11)
            .setOriginatorIp(Ip.parse("1.1.1.1"))
            .setOriginMechanism(LEARNED)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .setReceivedFromRouteReflectorClient(true)
            .setSrcProtocol(RoutingProtocol.STATIC)
            .setTunnelEncapsulationAttribute(new TunnelEncapsulationAttribute(Ip.parse("1.1.1.1")))
            .setWeight(1);
    new EqualsTester()
        .addEqualityGroup(brb.build(), brb.build())
        .addEqualityGroup(brb.setAsPath(AsPath.ofSingletonAsSets(2L, 2L)).build())
        .addEqualityGroup(brb.setClusterList(ImmutableSet.of(2L)).build())
        .addEqualityGroup(brb.setCommunities(ImmutableSet.of(StandardCommunity.of(2L))).build())
        .addEqualityGroup(brb.setLocalPreference(12).build())
        .addEqualityGroup(brb.setMetric(13).build())
        .addEqualityGroup(brb.setOriginatorIp(Ip.parse("2.2.2.2")).build())
        .addEqualityGroup(brb.setOriginMechanism(GENERATED).build())
        .addEqualityGroup(brb.setOriginType(OriginType.INCOMPLETE).build())
        .addEqualityGroup(brb.setProtocol(RoutingProtocol.IBGP).build())
        .addEqualityGroup(brb.setReceivedFromRouteReflectorClient(false).build())
        .addEqualityGroup(brb.setSrcProtocol(RoutingProtocol.CONNECTED).build())
        .addEqualityGroup(
            brb.setTunnelEncapsulationAttribute(
                    new TunnelEncapsulationAttribute(Ip.parse("2.2.2.2")))
                .build())
        .addEqualityGroup(brb.setWeight(2).build())
        .testEquals();
  }

  private static final TunnelEncapsulationAttribute TUNNEL =
      new TunnelEncapsulationAttribute(Ip.parse("1.1.1.1"));

  @Test
  void testUncommonAttributesNullWhenUnset() {
    assertThat(BgpRoute.UncommonAttributes.create(null, 0, 0, 0, null), nullValue());
    // Path ID 0 means no path ID.
    assertThat(BgpRoute.UncommonAttributes.create(0, 0, 0, 0, null), nullValue());
  }

  @Test
  void testUncommonAttributesGetters() {
    BgpRoute.UncommonAttributes a = BgpRoute.UncommonAttributes.create(5, 0, 0, 0, TUNNEL);
    assertThat(a.getPathId(), equalTo(5));
    assertThat(a.getTunnelEncapsulationAttribute(), equalTo(TUNNEL));
    assertThat(BgpRoute.UncommonAttributes.create(null, 0, 0, 0, TUNNEL).getPathId(), nullValue());
    assertThat(
        BgpRoute.UncommonAttributes.create(5, 0, 0, 0, null).getTunnelEncapsulationAttribute(),
        nullValue());
  }

  @Test
  void testUncommonAttributesInterned() {
    assertThat(
        BgpRoute.UncommonAttributes.create(5, 0, 0, 0, TUNNEL),
        sameInstance(BgpRoute.UncommonAttributes.create(5, 0, 0, 0, TUNNEL)));
  }

  @Test
  void testUncommonAttributesJavaSerialization() {
    BgpRoute.UncommonAttributes a = BgpRoute.UncommonAttributes.create(5, 0, 0, 0, TUNNEL);
    assertThat(SerializationUtils.clone(a), sameInstance(a));
  }

  @Test
  void testUncommonAttributesHashCode() {
    assertThat(
        BgpRoute.UncommonAttributes.create(5, 7, 0, 0, TUNNEL).hashCode(),
        equalTo(ImmutableMap.of(0, 5, 1, 7L, 2, TUNNEL).hashCode()));
    assertThat(
        BgpRoute.UncommonAttributes.create(null, 0, 9, 10, null).hashCode(),
        equalTo(ImmutableMap.of(3, 9L, 4, 10L).hashCode()));
  }

  @Test
  void testUncommonAttributesEquals() {
    new EqualsTester()
        .addEqualityGroup(
            BgpRoute.UncommonAttributes.create(5, 0, 0, 0, TUNNEL),
            BgpRoute.UncommonAttributes.create(5, 0, 0, 0, TUNNEL))
        .addEqualityGroup(BgpRoute.UncommonAttributes.create(6, 0, 0, 0, TUNNEL))
        .addEqualityGroup(BgpRoute.UncommonAttributes.create(5, 0, 0, 0, null))
        .addEqualityGroup(
            BgpRoute.UncommonAttributes.create(
                5, 0, 0, 0, new TunnelEncapsulationAttribute(Ip.parse("2.2.2.2"))))
        .testEquals();
  }

  @Test
  void testRoutesWithoutUncommonAttributesHaveNoHolder() {
    Bgpv4Route route = Bgpv4Route.testBuilder().setNetwork(Prefix.parse("1.1.1.0/24")).build();
    assertThat(route._uncommonAttributes, nullValue());
  }

  @Test
  void testRoutesShareUncommonAttributes() {
    Bgpv4Route.Builder b =
        Bgpv4Route.testBuilder().setPathId(5).setTunnelEncapsulationAttribute(TUNNEL);
    Bgpv4Route r1 = b.setNetwork(Prefix.parse("1.1.1.0/24")).build();
    Bgpv4Route r2 = b.setNetwork(Prefix.parse("2.2.2.0/24")).build();
    assertThat(r1._uncommonAttributes, sameInstance(r2._uncommonAttributes));
    assertThat(r1.getPathId(), equalTo(5));
    assertThat(r1.getTunnelEncapsulationAttribute(), equalTo(TUNNEL));
  }

  @Test
  void testUncommonAttributesTag2() {
    BgpRoute.UncommonAttributes a = BgpRoute.UncommonAttributes.create(null, 7, 0, 0, null);
    assertThat(a, notNullValue());
    assertThat(a.getTag2(), equalTo(7L));
    assertThat(a.getPathId(), nullValue());
    // The largest 32-bit unsigned tag2.
    assertThat(
        BgpRoute.UncommonAttributes.create(null, 4294967295L, 0, 0, null).getTag2(),
        equalTo(4294967295L));
    new EqualsTester()
        .addEqualityGroup(a, BgpRoute.UncommonAttributes.create(null, 7, 0, 0, null))
        .addEqualityGroup(BgpRoute.UncommonAttributes.create(null, 8, 0, 0, null))
        .testEquals();
  }

  @Test
  void testTag2Json() throws IOException {
    Bgpv4Route.Builder b = Bgpv4Route.testBuilder().setNetwork(Prefix.parse("1.1.1.0/24"));
    Bgpv4Route withTag2 = b.setTag2(7).build();
    assertThat(BatfishObjectMapper.clone(withTag2, Bgpv4Route.class), equalTo(withTag2));
    Bgpv4Route withoutTag2 = b.setTag2(0).build();
    assertThat(BatfishObjectMapper.writeString(withoutTag2), not(containsString("tag2")));
  }

  @Test
  void testSourceRouteDistinguisher() throws IOException {
    Bgpv4Route.Builder b = Bgpv4Route.testBuilder().setNetwork(Prefix.parse("1.1.1.0/24"));
    Bgpv4Route without = b.build();
    Bgpv4Route with = b.setSourceRouteDistinguisher(RouteDistinguisher.parse("1.1.1.1:1")).build();
    assertThat(with, not(equalTo(without)));
    assertThat(with.toBuilder().build(), equalTo(with));
    assertThat(BatfishObjectMapper.clone(with, Bgpv4Route.class), equalTo(with));
  }

  @Test
  void testUncommonAttributesColors() {
    BgpRoute.UncommonAttributes a = BgpRoute.UncommonAttributes.create(null, 0, 7, 8, null);
    assertThat(a.getColor(), equalTo(7L));
    assertThat(a.getColor2(), equalTo(8L));
    assertThat(BgpRoute.UncommonAttributes.create(null, 0, 0, 0, null), nullValue());
    new EqualsTester()
        .addEqualityGroup(a, BgpRoute.UncommonAttributes.create(null, 0, 7, 8, null))
        .addEqualityGroup(BgpRoute.UncommonAttributes.create(null, 0, 7, 0, null))
        .addEqualityGroup(BgpRoute.UncommonAttributes.create(null, 0, 0, 8, null))
        .testEquals();
  }

  @Test
  void testRouteColors() throws IOException {
    Bgpv4Route.Builder b = Bgpv4Route.testBuilder().setNetwork(Prefix.parse("1.1.1.0/24"));
    Bgpv4Route colored = b.setColor(7).setColor2(8).build();
    assertThat(colored.getColor(), equalTo(7L));
    assertThat(colored.getColor2(), equalTo(8L));
    assertThat(colored.toBuilder().build(), equalTo(colored));
    assertThat(BatfishObjectMapper.clone(colored, Bgpv4Route.class), equalTo(colored));
    Bgpv4Route uncolored = b.setColor(0).setColor2(0).build();
    assertThat(BatfishObjectMapper.writeString(uncolored), not(containsString("color")));
  }
}
