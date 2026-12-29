package org.batfish.grammar.flatjuniper;

import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

import java.io.File;
import java.io.IOException;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.SwitchportMode;
import org.batfish.main.Batfish;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosInterfaceRangeUnitTest {

  private static final String HOSTNAME = "junos-interface-range-unit";

  @TempDir public File _folder;

  @Test
  void testInterfaceRangeUnit() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    Configuration config = batfish.loadConfigurations(batfish.getSnapshot()).get(HOSTNAME);

    assertThat(getParseWarnings(batfish, HOSTNAME), empty());

    assertThat(config.getAllInterfaces(), hasKey("ge-0/0/0.0"));
    Interface inherited = config.getAllInterfaces().get("ge-0/0/0.0");
    assertThat(inherited.getDescription(), equalTo("RANGE_UNIT"));
    assertThat(inherited.getSwitchportMode(), equalTo(SwitchportMode.ACCESS));
    assertThat(inherited.getAccessVlan(), equalTo(100));

    assertThat(config.getAllInterfaces(), hasKey("ge-0/0/1.0"));
    Interface overridden = config.getAllInterfaces().get("ge-0/0/1.0");
    assertThat(overridden.getDescription(), equalTo("EXPLICIT"));
    assertThat(overridden.getSwitchportMode(), equalTo(SwitchportMode.ACCESS));
    assertThat(overridden.getAccessVlan(), equalTo(100));

    assertThat(config.getAllInterfaces(), hasKey("ge-0/0/2.0"));
    assertThat(config.getAllInterfaces().get("ge-0/0/2.0").getDescription(), equalTo("RESERVED"));
  }

  @Test
  void testBridge() throws IOException {
    Configuration config = load("junos-interface-range-bridge");

    Interface inherited = config.getAllInterfaces().get("ge-0/0/0.0");
    assertThat(inherited.getSwitchportMode(), equalTo(SwitchportMode.ACCESS));
    assertThat(inherited.getAccessVlan(), equalTo(10));

    Interface overridden = config.getAllInterfaces().get("ge-0/0/1.0");
    assertThat(overridden.getSwitchportMode(), equalTo(SwitchportMode.ACCESS));
    assertThat(overridden.getAccessVlan(), equalTo(20));
  }

  @Test
  void testApplyGroups() throws IOException {
    Configuration config = load("junos-interface-range-apply-groups");

    Interface bridge = config.getAllInterfaces().get("ge-0/0/1.0");
    assertThat(bridge.getSwitchportMode(), equalTo(SwitchportMode.ACCESS));
    assertThat(bridge.getAccessVlan(), equalTo(20));
    assertThat(config.getAllInterfaces().get("ge-0/0/1").getDescription(), nullValue());

    Interface trunk = config.getAllInterfaces().get("ge-0/0/2.0");
    assertThat(trunk.getSwitchportMode(), equalTo(SwitchportMode.TRUNK));
    assertThat(trunk.getAllowedVlans(), equalTo(IntegerSpace.of(100)));
    assertThat(config.getAllInterfaces().get("ge-0/0/2").getNativeVlan(), equalTo(5));

    assertThat(config.getAllInterfaces(), not(hasKey("ge-0/0/3.0")));
  }

  @Test
  void testPhysicalSettings() throws IOException {
    Configuration config = load("junos-interface-range-physical");

    assertThat(config.getAllInterfaces().get("ge-0/0/0").getNativeVlan(), equalTo(5));
    assertThat(config.getAllInterfaces().get("ge-0/0/1").getNativeVlan(), equalTo(6));
    assertThat(config.getAllInterfaces().get("ge-0/0/0").getAdminUp(), equalTo(true));
    assertThat(config.getAllInterfaces().get("ge-0/0/2").getAdminUp(), equalTo(false));
  }

  private Configuration load(String hostname) throws IOException {
    Batfish batfish = getBatfish(_folder, hostname);
    Configuration config = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertThat(getParseWarnings(batfish, hostname), empty());
    return config;
  }
}
