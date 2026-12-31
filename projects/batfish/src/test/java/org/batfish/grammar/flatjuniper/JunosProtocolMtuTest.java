package org.batfish.grammar.flatjuniper;

import static org.batfish.datamodel.matchers.InterfaceMatchers.hasMtu;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;

import java.io.File;
import java.io.IOException;
import org.batfish.datamodel.Configuration;
import org.batfish.main.Batfish;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A unit without its own MTU gets the port's MTU less the Ethernet header. */
final class JunosProtocolMtuTest {

  private static final String HOSTNAME = "junos-protocol-mtu";

  @TempDir public File _folder;

  @Test
  void testProtocolMtu() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    assertThat(getParseWarnings(batfish, HOSTNAME), empty());
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(HOSTNAME);

    // The port's MTU counts the Ethernet header, the unit's protocol MTU does not.
    assertThat(c.getAllInterfaces().get("ge-0/0/0"), hasMtu(9192));
    assertThat(c.getAllInterfaces().get("ge-0/0/0.0"), hasMtu(9178));
    assertThat(c.getAllInterfaces().get("ae0.0"), hasMtu(9178));
    // family inet mtu wins
    assertThat(c.getAllInterfaces().get("ge-0/0/1.0"), hasMtu(9000));
    // default
    assertThat(c.getAllInterfaces().get("ge-0/0/2.0"), hasMtu(1500));
    // one and two VLAN tags
    assertThat(c.getAllInterfaces().get("ge-0/0/3.100"), hasMtu(9174));
    assertThat(c.getAllInterfaces().get("ge-0/0/4.100"), hasMtu(9170));
    // layer-2 units keep the port's MTU
    assertThat(c.getAllInterfaces().get("ge-0/0/5.0"), hasMtu(9192));
    assertThat(c.getAllInterfaces().get("ge-0/0/6.0"), hasMtu(9192));
    // not Ethernet ports
    assertThat(c.getAllInterfaces().get("irb.100"), hasMtu(9000));
    assertThat(c.getAllInterfaces().get("lo0.0"), hasMtu(1500));
  }

  /** An irb unit without its own MTU gets the smallest protocol MTU of its VLAN's ports. */
  @Test
  void testIrbMtu() throws IOException {
    String hostname = "junos-irb-mtu";
    Batfish batfish = getBatfish(_folder, hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    assertThat(c.getAllInterfaces().get("irb.100"), hasMtu(1500));
    assertThat(c.getAllInterfaces().get("irb.200"), hasMtu(9178));
    assertThat(c.getAllInterfaces().get("irb.300"), hasMtu(3986));
    // no port, or no VLAN
    assertThat(c.getAllInterfaces().get("irb.400"), hasMtu(1514));
    assertThat(c.getAllInterfaces().get("irb.500"), hasMtu(1514));
    // family inet mtu wins
    assertThat(c.getAllInterfaces().get("irb.600"), hasMtu(1400));
    assertThat(c.getAllInterfaces().get("irb.700"), hasMtu(9178));
    assertThat(c.getAllInterfaces().get("irb.800"), hasMtu(9178));
    assertThat(c.getAllInterfaces().get("irb.900"), hasMtu(9178));
    // these ports are not modeled, so the default stays
    assertThat(c.getAllInterfaces().get("irb.1000"), hasMtu(1500));
    assertThat(c.getAllInterfaces().get("irb.1100"), hasMtu(1500));
  }
}
