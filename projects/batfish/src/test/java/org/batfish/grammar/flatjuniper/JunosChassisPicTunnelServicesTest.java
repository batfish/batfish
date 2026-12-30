package org.batfish.grammar.flatjuniper;

import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasBandwidth;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.batfish.grammar.JunosGrammarTestUtils.getVendorConfiguration;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasEntry;

import java.io.File;
import java.io.IOException;
import org.batfish.datamodel.Configuration;
import org.batfish.main.Batfish;
import org.batfish.representation.juniper.JuniperConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosChassisPicTunnelServicesTest {

  private static final String HOSTNAME = "chassis-pic-tunnel-services";

  @TempDir public File _folder;

  @Test
  void testExtractionAndWarning() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    JuniperConfiguration jc = getVendorConfiguration(batfish, HOSTNAME);

    assertThat(
        jc.getMasterLogicalSystem().getChassisPicTunnelServiceBandwidths(), hasEntry("0/1", 10E9));
    assertThat(getParseWarnings(batfish, HOSTNAME), contains(isTodo("tunnel-services")));
  }

  @Test
  void testTunnelInterfaceBandwidth() throws IOException {
    String hostname = "chassis-pic-tunnel-services-lt";
    Batfish batfish = getBatfish(_folder, hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    // FPC 0 PIC 0 has tunnel-services bandwidth 1g.
    assertThat(c.getAllInterfaces().get("lt-0/0/10"), hasBandwidth(1E9));
    assertThat(c.getAllInterfaces().get("lt-0/0/10.0"), hasBandwidth(1E9));
    // A bandwidth configured on the unit wins.
    assertThat(c.getAllInterfaces().get("lt-0/0/10.1"), hasBandwidth(5E8));
    // FPC 0 PIC 1 has none.
    assertThat(c.getAllInterfaces().get("lt-0/1/10.0"), hasBandwidth(1E12));
    // GRE tunnel interfaces follow their PIC too.
    assertThat(c.getAllInterfaces().get("gr-0/0/10"), hasBandwidth(1E9));
    assertThat(c.getAllInterfaces().get("gr-0/0/10.0"), hasBandwidth(1E9));
    assertThat(c.getAllInterfaces().get("gr-0/1/10.0"), hasBandwidth(1E12));
  }
}
