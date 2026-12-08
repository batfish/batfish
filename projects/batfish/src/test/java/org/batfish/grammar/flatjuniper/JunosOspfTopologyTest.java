package org.batfish.grammar.flatjuniper;

import static org.batfish.common.matchers.ParseWarningMatchers.hasComment;
import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.datamodel.Configuration.DEFAULT_VRF_NAME;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.batfish.grammar.JunosGrammarTestUtils.getVendorConfiguration;
import static org.batfish.grammar.JunosGrammarTestUtils.parseJuniperConfig;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import javax.annotation.Nullable;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.main.Batfish;
import org.batfish.representation.juniper.JuniperConfiguration;
import org.batfish.representation.juniper.OspfInterfaceSettings;
import org.batfish.representation.juniper.RoutingInstance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosOspfTopologyTest {

  private static final String HOSTNAME = "junos-ospf-topology";
  private static final String INVALID_HOSTNAME = "junos-ospf-invalid-topology";
  private static final String OVERLOAD_HOSTNAME = "junos-ospf-overload";

  @TempDir public File _folder;

  @Test
  void testTopology() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    JuniperConfiguration jc = getVendorConfiguration(batfish, HOSTNAME);
    RoutingInstance ri = jc.getMasterLogicalSystem().getDefaultRoutingInstance();
    assertThat(ri.getOspfOverloadedTopologies(), contains("default", "voice"));
    assertThat(
        jc.getMasterLogicalSystem().getRoutingInstances().get("VR").getOspfOverloadedTopologies(),
        empty());
    OspfInterfaceSettings settings =
        jc.getMasterLogicalSystem()
            .getInterfaces()
            .get("ge-0/0/0")
            .getUnits()
            .get("ge-0/0/0.0")
            .getOspfSettings();
    assertThat(settings.getOspfTopologyCosts().get("default"), equalTo(100));
    assertThat(settings.getOspfTopologyCosts().get("voice"), equalTo(200));
    assertThat(settings.getOspfTopologyCosts().get("video"), nullValue());
    assertThat(
        getParseWarnings(batfish, HOSTNAME),
        contains(
            isTodo("topology voice overload"),
            isTodo("topology voice metric 200"),
            hasComment("Expected OSPF topology metric in range 1-65535, but got '0'")));

    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(HOSTNAME);
    assertThat(
        c.getDefaultVrf().getOspfProcesses().get("default").getMaxMetricTransitLinks(),
        equalTo(0xFFFFL));
    assertThat(c.getAllInterfaces().get("ge-0/0/0.0").getOspfCost(), equalTo(100));
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae.getWarnings().getOrDefault(HOSTNAME, new Warnings()).getRedFlagWarnings(), empty());
  }

  /** Process-level {@code overload} maxes transit links, unless it has a timeout. */
  @Test
  void testOverload() throws IOException {
    Batfish batfish = getBatfish(_folder, OVERLOAD_HOSTNAME);
    JuniperConfiguration jc = getVendorConfiguration(batfish, OVERLOAD_HOSTNAME);
    RoutingInstance master = jc.getMasterLogicalSystem().getDefaultRoutingInstance();
    Map<String, RoutingInstance> instances = jc.getMasterLogicalSystem().getRoutingInstances();
    assertTrue(master.getOspfOverload());
    assertThat(master.getOspfOverloadTimeout(), nullValue());
    assertTrue(instances.get("TIMEOUT").getOspfOverload());
    assertThat(instances.get("TIMEOUT").getOspfOverloadTimeout(), equalTo(60));
    assertFalse(instances.get("BAD_TIMEOUT").getOspfOverload());
    // The timeout comes only from group G, applied at the overload statement.
    assertTrue(instances.get("APPLY").getOspfOverload());
    assertThat(instances.get("APPLY").getOspfOverloadTimeout(), equalTo(60));
    assertFalse(instances.get("NONE").getOspfOverload());
    assertThat(
        getParseWarnings(batfish, OVERLOAD_HOSTNAME),
        containsInAnyOrder(
            hasComment("Expected OSPF overload timeout in range 60-1800, but got '10'"),
            isTodo("overload")));

    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(OVERLOAD_HOSTNAME);
    assertThat(maxMetricTransitLinks(c, DEFAULT_VRF_NAME, "default"), equalTo(0xFFFFL));
    assertThat(maxMetricTransitLinks(c, "TIMEOUT", "TIMEOUT"), nullValue());
    assertThat(maxMetricTransitLinks(c, "BAD_TIMEOUT", "BAD_TIMEOUT"), nullValue());
    assertThat(
        maxMetricTransitLinks(c, "TOPOLOGY_AND_TIMEOUT", "TOPOLOGY_AND_TIMEOUT"), equalTo(0xFFFFL));
    assertThat(maxMetricTransitLinks(c, "APPLY", "APPLY"), nullValue());
    assertThat(maxMetricTransitLinks(c, "NONE", "NONE"), nullValue());
  }

  private static @Nullable Long maxMetricTransitLinks(Configuration c, String vrf, String process) {
    return c.getVrfs().get(vrf).getOspfProcesses().get(process).getMaxMetricTransitLinks();
  }

  @Test
  void testProcessTopologyMetricIsUnrecognized() {
    JuniperConfiguration jc = parseJuniperConfig(_folder, INVALID_HOSTNAME, true);
    assertThat(jc.getWarnings().getParseWarnings(), hasSize(1));
  }
}
