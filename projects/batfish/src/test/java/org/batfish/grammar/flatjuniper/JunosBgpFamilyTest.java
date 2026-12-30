package org.batfish.grammar.flatjuniper;

import static org.batfish.grammar.JunosGrammarTestUtils.parseConfig;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;

import java.io.File;
import java.io.IOException;
import java.util.List;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.bgp.AddressFamily;
import org.batfish.datamodel.bgp.AddressFamily.Type;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosBgpFamilyTest {

  @TempDir public File _folder;

  private Configuration _c;

  @BeforeEach
  void setUp() throws IOException {
    _c = parseConfig(_folder, "bgp-family");
  }

  private List<Type> families(String neighbor) {
    BgpActivePeerConfig peer =
        _c.getDefaultVrf().getBgpProcess().getActiveNeighbors().get(Ip.parse(neighbor));
    return peer.getAllAddressFamilies().stream().map(AddressFamily::getType).toList();
  }

  @Test
  void testNoFamilyIsIpv4Unicast() {
    assertThat(families("10.0.0.1"), containsInAnyOrder(Type.IPV4_UNICAST));
  }

  @Test
  void testNeighborFamilyReplacesDefault() {
    assertThat(families("10.0.0.2"), containsInAnyOrder(Type.EVPN));
  }

  @Test
  void testGroupFamilyEvpnOnly() {
    assertThat(families("10.0.1.1"), containsInAnyOrder(Type.EVPN));
  }

  @Test
  void testNeighborFamilyReplacesGroupFamily() {
    assertThat(families("10.0.1.2"), containsInAnyOrder(Type.IPV4_UNICAST));
    assertThat(families("10.0.1.3"), containsInAnyOrder(Type.IPV4_UNICAST));
    assertThat(families("10.0.1.4"), containsInAnyOrder(Type.IPV4_UNICAST));
  }

  @Test
  void testInetUnicastAndEvpn() {
    assertThat(families("10.0.2.1"), containsInAnyOrder(Type.IPV4_UNICAST, Type.EVPN));
  }

  @Test
  void testUnmodeledFamilyOnly() {
    assertThat(families("10.0.2.2"), empty());
  }
}
