package org.batfish.grammar.flatjuniper;

import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.common.matchers.WarningMatchers.hasText;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import org.batfish.common.topology.TopologyUtil;
import org.batfish.common.topology.TunnelTopology;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.InterfaceType;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.TunnelConfiguration;
import org.batfish.datamodel.collections.NodeInterfacePair;
import org.batfish.main.Batfish;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosGreTunnelTest {

  private static final String HOSTNAME = "junos-gre-tunnel";
  private static final String PEER = "junos-gre-tunnel-peer";

  @TempDir public File _folder;

  private static TunnelConfiguration tunnel(String source, String destination) {
    return TunnelConfiguration.builder()
        .setSourceAddress(Ip.parse(source))
        .setDestinationAddress(Ip.parse(destination))
        .build();
  }

  @Test
  void testConversion() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(HOSTNAME);

    assertThat(getParseWarnings(batfish, HOSTNAME), empty());
    for (int unit = 0; unit <= 4; unit++) {
      assertThat(
          c.getAllInterfaces().get("gr-0/0/10." + unit).getInterfaceType(),
          equalTo(InterfaceType.TUNNEL));
    }
    assertThat(
        c.getAllInterfaces().get("gr-0/0/10.0").getTunnelConfig(),
        equalTo(tunnel("1.1.1.1", "2.2.2.2")));
    // The destination is looked up in the master instance, but the unit is in another.
    assertThat(c.getAllInterfaces().get("gr-0/0/10.1").getTunnelConfig(), nullValue());
    assertThat(
        c.getAllInterfaces().get("gr-0/0/10.2").getTunnelConfig(),
        equalTo(tunnel("1.1.1.1", "4.4.4.4")));
    assertThat(c.getAllInterfaces().get("gr-0/0/10.3").getTunnelConfig(), nullValue());
    assertThat(c.getAllInterfaces().get("gr-0/0/10.4").getTunnelConfig(), nullValue());

    assertThat(
        batfish
            .loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot())
            .getWarnings()
            .get(HOSTNAME)
            .getRedFlagWarnings(),
        containsInAnyOrder(
            hasText(allOf(containsString("gr-0/0/10.1"), containsString("not supported"))),
            hasText(allOf(containsString("gr-0/0/10.3"), containsString("source and")))));
  }

  @Test
  void testIpv6Endpoints() throws IOException {
    String hostname = "junos-gre-tunnel-ipv6";
    Batfish batfish = getBatfish(_folder, hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    assertThat(c.getAllInterfaces().get("gr-0/0/10.0").getTunnelConfig(), nullValue());
    assertThat(
        getParseWarnings(batfish, hostname),
        containsInAnyOrder(isTodo("source 2001:db8::1"), isTodo("destination 2001:db8::2")));
  }

  @Test
  void testTunnelTopology() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME, PEER);
    Map<String, Configuration> configs = batfish.loadConfigurations(batfish.getSnapshot());
    TunnelTopology topology = TopologyUtil.computeInitialTunnelTopology(configs);

    NodeInterfacePair local = NodeInterfacePair.of(HOSTNAME, "gr-0/0/10.0");
    NodeInterfacePair peer = NodeInterfacePair.of(PEER, "gr-0/0/10.0");
    assertThat(topology.getGraph().successors(local), containsInAnyOrder(peer));
    assertThat(topology.getGraph().successors(peer), containsInAnyOrder(local));
  }
}
