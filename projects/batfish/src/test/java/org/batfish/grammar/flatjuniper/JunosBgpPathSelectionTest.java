package org.batfish.grammar.flatjuniper;

import static org.batfish.common.matchers.ParseWarningMatchers.hasComment;
import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getDefaultRoutingInstance;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.batfish.grammar.JunosGrammarTestUtils.getVendorConfiguration;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;

import java.io.File;
import java.io.IOException;
import org.batfish.common.Warnings;
import org.batfish.datamodel.BgpTieBreaker;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.main.Batfish;
import org.batfish.representation.juniper.JuniperConfiguration;
import org.batfish.representation.juniper.RoutingInstance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosBgpPathSelectionTest {

  private static final String HOSTNAME = "bgp-path-selection";

  @TempDir public File _folder;

  @Test
  void testPathSelection() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    RoutingInstance routingInstance = getDefaultRoutingInstance(batfish, HOSTNAME);
    JuniperConfiguration juniperConfiguration = getVendorConfiguration(batfish, HOSTNAME);
    RoutingInstance knob =
        juniperConfiguration.getMasterLogicalSystem().getRoutingInstances().get("KNOB");

    assertThat(routingInstance.getBgpAlwaysCompareMed(), equalTo(true));
    assertThat(routingInstance.getBgpCompareClusterLengthBeforeOriginatorId(), equalTo(false));
    assertThat(routingInstance.getBgpExternalRouterId(), equalTo(true));
    assertThat(routingInstance.getBgpMedPlusIgp(), equalTo(true));
    assertThat(routingInstance.getBgpMedPlusIgpIgpMultiplier(), equalTo(10));
    assertThat(routingInstance.getBgpMedPlusIgpMedMultiplier(), equalTo(20));
    assertThat(knob.getBgpCompareClusterLengthBeforeOriginatorId(), equalTo(true));
    assertThat(
        getParseWarnings(batfish, HOSTNAME),
        containsInAnyOrder(
            isTodo("med-plus-igp"),
            isTodo("med-plus-igp igp-multiplier 10"),
            isTodo("med-plus-igp med-multiplier 20"),
            hasComment("Expected BGP path-selection multiplier in range 1-1000, but got '0'")));

    Configuration config = batfish.loadConfigurations(batfish.getSnapshot()).get(HOSTNAME);
    assertThat(
        config.getDefaultVrf().getBgpProcess().getTieBreaker(), equalTo(BgpTieBreaker.ROUTER_ID));
    assertThat(
        config.getVrfs().get("KNOB").getBgpProcess().getTieBreaker(),
        equalTo(BgpTieBreaker.CLUSTER_LIST_LENGTH));
    assertThat(
        config.getDefaultVrf().getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.ALWAYS));
    assertThat(
        config.getVrfs().get("KNOB").getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS_OR_CONFEDERATION));

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae.getWarnings().getOrDefault(HOSTNAME, new Warnings()).getRedFlagWarnings(), empty());
  }
}
