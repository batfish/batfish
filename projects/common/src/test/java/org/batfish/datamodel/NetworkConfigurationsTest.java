package org.batfish.datamodel;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.sameInstance;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableMap;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Tests of {@link NetworkConfigurations} */
class NetworkConfigurationsTest {

  @Test
  void testWrapConfigs() {
    NetworkConfigurations nc = NetworkConfigurations.of(ImmutableMap.of());
    assertThat(nc.getMap(), anEmptyMap());
    assertThat(nc.get("foo"), equalTo(Optional.empty()));
  }

  @Test
  void testGetVrf() {
    Configuration c = new Configuration("foo", ConfigurationFormat.CISCO_IOS);
    c.getVrfs().put("fooVRF", new Vrf("fooVRF"));
    NetworkConfigurations nc = NetworkConfigurations.of(ImmutableMap.of("foo", c));

    // Missing values are null
    assertThat(nc.getVrf("missingHostname", "missingVRF"), equalTo(Optional.empty()));
    assertThat(nc.getVrf("missingHostname", "fooVRF"), equalTo(Optional.empty()));
    assertThat(nc.getVrf("foo", "missingVRF"), equalTo(Optional.empty()));

    // Actual get succeeds
    assertTrue(nc.getVrf("foo", "fooVRF").isPresent(), "VRF is present");
  }

  @Test
  void testGetBgpPeerConfig() {
    Ip peerIp = Ip.parse("1.1.1.1");
    Prefix peerPrefix = Prefix.create(peerIp, Prefix.MAX_PREFIX_LENGTH);
    Prefix passivePrefix = Prefix.parse("2.2.2.0/24");
    BgpActivePeerConfig active = BgpActivePeerConfig.builder().setPeerAddress(peerIp).build();
    BgpPassivePeerConfig passive =
        BgpPassivePeerConfig.builder().setPeerPrefix(passivePrefix).build();
    BgpUnnumberedPeerConfig unnumbered =
        BgpUnnumberedPeerConfig.builder()
            .setLocalIp(Ip.parse("169.254.0.1"))
            .setPeerInterface("eth0")
            .build();
    BgpProcess proc = BgpProcess.testBgpProcess(Ip.parse("0.0.0.1"));
    proc.setNeighbors(ImmutableMap.of(peerIp, active));
    proc.setPassiveNeighbors(ImmutableMap.of(passivePrefix, passive));
    proc.setInterfaceNeighbors(ImmutableMap.of("eth0", unnumbered));

    Configuration c = new Configuration("foo", ConfigurationFormat.CISCO_IOS);
    Vrf bgpVrf = new Vrf("bgpVrf");
    bgpVrf.setBgpProcess(proc);
    c.getVrfs().put("bgpVrf", bgpVrf);
    c.getVrfs().put("noBgpVrf", new Vrf("noBgpVrf"));
    NetworkConfigurations nc = NetworkConfigurations.of(ImmutableMap.of("foo", c));

    BgpPeerConfigId activeId = new BgpPeerConfigId("foo", "bgpVrf", peerPrefix, false);
    BgpPeerConfigId passiveId = new BgpPeerConfigId("foo", "bgpVrf", passivePrefix, true);
    BgpPeerConfigId unnumberedId = new BgpPeerConfigId("foo", "bgpVrf", "eth0");
    assertThat(nc.getBgpPeerConfig(activeId), sameInstance(active));
    assertThat(nc.getBgpPeerConfig(passiveId), sameInstance(passive));
    assertThat(nc.getBgpPeerConfig(unnumberedId), sameInstance(unnumbered));

    // Missing hostname, VRF, BGP process, or peer
    for (String[] hostAndVrf :
        new String[][] {{"missing", "bgpVrf"}, {"foo", "missing"}, {"foo", "noBgpVrf"}}) {
      String host = hostAndVrf[0];
      String vrf = hostAndVrf[1];
      assertThat(
          nc.getBgpPeerConfig(new BgpPeerConfigId(host, vrf, peerPrefix, false)), nullValue());
      assertThat(
          nc.getBgpPeerConfig(new BgpPeerConfigId(host, vrf, passivePrefix, true)), nullValue());
      assertThat(nc.getBgpPeerConfig(new BgpPeerConfigId(host, vrf, "eth0")), nullValue());
    }
    assertThat(
        nc.getBgpPeerConfig(
            new BgpPeerConfigId("foo", "bgpVrf", Prefix.parse("3.3.3.3/32"), false)),
        nullValue());
    assertThat(
        nc.getBgpPeerConfig(new BgpPeerConfigId("foo", "bgpVrf", Prefix.parse("3.3.3.0/24"), true)),
        nullValue());
    assertThat(nc.getBgpPeerConfig(new BgpPeerConfigId("foo", "bgpVrf", "eth1")), nullValue());
  }

  @Test
  void testGetInterface() {
    Configuration c = new Configuration("foo", ConfigurationFormat.CISCO_IOS);
    Interface i = TestInterface.builder().setBandwidth(1e9).setName("eth0").build();
    c.getAllInterfaces().put(i.getName(), i);

    NetworkConfigurations nc = NetworkConfigurations.of(ImmutableMap.of("foo", c));

    assertThat(nc.getInterface("bar", "missingIface"), equalTo(Optional.empty()));
    assertThat(nc.getInterface("foo", "missingIface"), equalTo(Optional.empty()));
    assertThat(nc.getInterface("foo", "eth0").orElse(null), equalTo(i));
  }
}
