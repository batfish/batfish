package org.batfish.grammar.flatjuniper;

import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

import java.io.File;
import java.io.IOException;
import org.batfish.datamodel.Configuration;
import org.batfish.main.Batfish;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests that the input filter of a Junos loopback applies to traffic addressed to the device. */
final class JunosLoopbackInputFilterTest {

  private static final String HOSTNAME = "junos-loopback-input-filter";

  @TempDir public File _folder;

  private Configuration _c;

  @BeforeEach
  void setUp() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    _c = batfish.loadConfigurations(batfish.getSnapshot()).get(HOSTNAME);
  }

  @Test
  void testControlPlaneFilter() {
    assertThat(_c.getDefaultVrf().getControlPlaneFilter(), equalTo("LO0-IN"));
    assertThat(_c.getVrfs().get("VR1").getControlPlaneFilter(), equalTo("LO1-IN"));
    // VR2 has no loopback unit
    assertThat(_c.getVrfs().get("VR2").getControlPlaneFilter(), nullValue());
  }
}
