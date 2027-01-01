package org.batfish.grammar.flatjuniper;

import static org.batfish.datamodel.Configuration.DEFAULT_VRF_NAME;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ospf.OspfInterfaceSettings;
import org.batfish.datamodel.ospf.OspfNetworkType;
import org.batfish.main.Batfish;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosOspf3RealmTest {

  private static final String HOSTNAME = "ospf3-realm-ipv4-unicast";

  @TempDir public File _folder;

  @Test
  void testRealmIpv4Unicast() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(HOSTNAME);

    assertThat(getParseWarnings(batfish, HOSTNAME), empty());

    assertThat(c.getDefaultVrf().getOspfProcesses(), hasKey(DEFAULT_VRF_NAME));
    OspfInterfaceSettings p2p = c.getAllInterfaces().get("ge-0/0/0.0").getOspfSettings();
    assertThat(p2p.getAreaName(), equalTo(0L));
    assertThat(p2p.getNetworkType(), equalTo(OspfNetworkType.POINT_TO_POINT));
    assertFalse(p2p.getPassive());
    assertTrue(c.getAllInterfaces().get("lo0.0").getOspfSettings().getPassive());

    assertThat(c.getVrfs().get("VRF").getOspfProcesses(), hasKey("VRF"));
    OspfInterfaceSettings vrf = c.getAllInterfaces().get("ge-0/0/1.0").getOspfSettings();
    assertThat(vrf.getAreaName(), equalTo(1L));
    assertThat(vrf.getCost(), equalTo(7));
  }
}
