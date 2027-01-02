package org.batfish.representation.cisco;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.testing.EqualsTester;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.Prefix6;
import org.junit.jupiter.api.Test;

class Ipv6StaticRouteTest {

  private static final Prefix6 PREFIX = Prefix6.parse("2001:db8::/64");
  private static final Ip6 NEXT_HOP = Ip6.parse("fe80::1");

  @Test
  void testGettersAndSerialization() {
    Ipv6StaticRoute route = new Ipv6StaticRoute(PREFIX, NEXT_HOP, "Ethernet0", 5, 100L, "NAME");
    Ipv6StaticRoute clone = SerializationUtils.clone(route);

    assertThat(clone, equalTo(route));
    assertThat(clone.getPrefix(), equalTo(PREFIX));
    assertThat(clone.getNextHopIp(), equalTo(NEXT_HOP));
    assertThat(clone.getNextHopInterface(), equalTo("Ethernet0"));
    assertThat(clone.getDistance(), equalTo(5));
    assertThat(clone.getTag(), equalTo(100L));
    assertThat(clone.getName(), equalTo("NAME"));
  }

  @Test
  void testEquals() {
    new EqualsTester()
        .addEqualityGroup(
            new Ipv6StaticRoute(PREFIX, null, null, 1, null, null),
            new Ipv6StaticRoute(PREFIX, null, null, 1, null, null))
        .addEqualityGroup(new Ipv6StaticRoute(Prefix6.parse("::/0"), null, null, 1, null, null))
        .addEqualityGroup(new Ipv6StaticRoute(PREFIX, NEXT_HOP, null, 1, null, null))
        .addEqualityGroup(new Ipv6StaticRoute(PREFIX, null, "Ethernet0", 1, null, null))
        .addEqualityGroup(new Ipv6StaticRoute(PREFIX, null, null, 2, null, null))
        .addEqualityGroup(new Ipv6StaticRoute(PREFIX, null, null, 1, 100L, null))
        .addEqualityGroup(new Ipv6StaticRoute(PREFIX, null, null, 1, null, "NAME"))
        .testEquals();
  }
}
