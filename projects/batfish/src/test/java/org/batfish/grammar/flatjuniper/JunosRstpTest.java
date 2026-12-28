package org.batfish.grammar.flatjuniper;

import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasReferencedStructure;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.batfish.grammar.JunosGrammarTestUtils.getVendorConfiguration;
import static org.batfish.representation.juniper.JuniperStructureType.INTERFACE;
import static org.batfish.representation.juniper.JuniperStructureUsage.RSTP_INTERFACE;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.main.Batfish;
import org.batfish.representation.juniper.JuniperConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosRstpTest {

  private static final String HOSTNAME = "junos-rstp";

  @TempDir public File _folder;

  @Test
  void testRstp() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    JuniperConfiguration jc = getVendorConfiguration(batfish, HOSTNAME);

    assertThat(jc.getMasterLogicalSystem().getRstpBridgePriority(), equalTo(61440));
    assertThat(jc.getMasterLogicalSystem().getXstpInterfaceNames(), contains("ge-0/0/0.0"));
    assertThat(
        getParseWarnings(batfish, HOSTNAME),
        contains(
            isTodo("rstp"),
            isTodo("bridge-priority 60k"),
            isTodo("interface all"),
            isTodo("interface ge-0/0/0")));
    batfish.loadConfigurations(batfish.getSnapshot());
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae,
        hasReferencedStructure("configs/" + HOSTNAME, INTERFACE, "ge-0/0/0.0", RSTP_INTERFACE));
    assertThat(
        ccae.getWarnings().getOrDefault(HOSTNAME, new Warnings()).getRedFlagWarnings(), empty());
  }

  @Test
  void testXstpEdge() throws IOException {
    String hostname = "junos-xstp-edge";
    Batfish batfish = getBatfish(_folder, hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    Map<String, Interface> interfaces = c.getAllInterfaces();

    // edge under rstp, stp, and vstp marks the port and its units
    for (String port : new String[] {"ge-0/0/0", "ge-0/0/1", "ge-0/0/2", "ge-0/0/3"}) {
      assertTrue(interfaces.get(port).getSpanningTreePortfast(), port);
      assertTrue(interfaces.get(port + ".0").getSpanningTreePortfast(), port + ".0");
    }
    // no edge
    assertFalse(interfaces.get("ge-0/0/4").getSpanningTreePortfast());
    assertFalse(interfaces.get("ge-0/0/4.0").getSpanningTreePortfast());

    assertThat(
        getParseWarnings(batfish, hostname),
        contains(isTodo("bridge-domains BD10 vlan-id 10"), isTodo("interface ge-0/0/4")));
  }
}
