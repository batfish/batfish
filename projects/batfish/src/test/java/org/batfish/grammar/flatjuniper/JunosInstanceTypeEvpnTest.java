package org.batfish.grammar.flatjuniper;

import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.batfish.grammar.JunosGrammarTestUtils.getVendorConfiguration;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

import java.io.File;
import java.io.IOException;
import org.batfish.main.Batfish;
import org.batfish.representation.juniper.JuniperConfiguration;
import org.batfish.representation.juniper.RoutingInstance;
import org.batfish.representation.juniper.RoutingInstanceType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosInstanceTypeEvpnTest {

  private static final String HOSTNAME = "junos-instance-type-evpn";

  @TempDir public File _folder;

  @Test
  void testInstanceTypeEvpn() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    JuniperConfiguration configuration = getVendorConfiguration(batfish, HOSTNAME);
    RoutingInstance ri =
        configuration.getMasterLogicalSystem().getRoutingInstances().get("EVPN100");

    assertThat(ri.getInstanceType(), equalTo(RoutingInstanceType.EVPN));
    assertThat(
        getParseWarnings(batfish, HOSTNAME),
        containsInAnyOrder(
            isTodo("instance-type evpn"),
            isTodo("vlan-id 100"),
            isTodo("instance-type evpn"),
            isTodo("vlan-id all"),
            isTodo("instance-type evpn"),
            isTodo("vlan-id none")));
    assertThat(
        batfish.loadConfigurations(batfish.getSnapshot()).get(HOSTNAME).getVrfs(),
        hasKey("EVPN100"));
  }
}
