package org.batfish.grammar.flatjuniper;

import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.batfish.grammar.JunosGrammarTestUtils.getVendorConfiguration;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import org.batfish.main.Batfish;
import org.batfish.representation.juniper.IsisInterfaceSettings;
import org.batfish.representation.juniper.JuniperConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosIsisBfdTest {

  private static final String HOSTNAME = "junos-isis-bfd";

  @TempDir public File _folder;

  @Test
  void testIsisBfd() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    batfish.loadConfigurations(batfish.getSnapshot());

    JuniperConfiguration jc = getVendorConfiguration(batfish, HOSTNAME);
    Map<String, org.batfish.representation.juniper.Interface> interfaces =
        jc.getMasterLogicalSystem().getInterfaces();

    IsisInterfaceSettings minimumInterval =
        interfaces.get("ge-0/0/0").getUnits().get("ge-0/0/0.0").getIsisSettings();
    assertThat(minimumInterval.getBfdLivenessDetectionMinimumInterval(), equalTo(300));
    assertThat(minimumInterval.getBfdLivenessDetectionMinimumReceiveInterval(), nullValue());
    assertThat(
        minimumInterval.getBfdLivenessDetectionTransmitIntervalMinimumInterval(), nullValue());

    IsisInterfaceSettings separateIntervals =
        interfaces.get("ge-0/0/1").getUnits().get("ge-0/0/1.0").getIsisSettings();
    assertThat(separateIntervals.getBfdLivenessDetectionMinimumInterval(), nullValue());
    assertThat(separateIntervals.getBfdLivenessDetectionMinimumReceiveInterval(), equalTo(500));
    assertThat(
        separateIntervals.getBfdLivenessDetectionTransmitIntervalMinimumInterval(), equalTo(400));
    assertThat(separateIntervals.getBfdLivenessDetectionMultiplier(), equalTo(4));

    assertThat(getParseWarnings(batfish, HOSTNAME), empty());
  }
}
