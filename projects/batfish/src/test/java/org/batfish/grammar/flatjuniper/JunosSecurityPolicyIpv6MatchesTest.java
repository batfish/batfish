package org.batfish.grammar.flatjuniper;

import static org.batfish.common.matchers.WarningMatchers.hasText;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.batfish.grammar.JunosGrammarTestUtils.getVendorConfiguration;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.common.collect.ImmutableSet;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import org.batfish.common.Warning;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Ip6Wildcard;
import org.batfish.datamodel.IpProtocol;
import org.batfish.main.Batfish;
import org.batfish.representation.juniper.ApplicationSet;
import org.batfish.representation.juniper.BaseApplication;
import org.batfish.representation.juniper.Fw6FromDestinationAddress;
import org.batfish.representation.juniper.Fw6FromJunosApplication;
import org.batfish.representation.juniper.Fw6FromSourceAddress;
import org.batfish.representation.juniper.FwTerm;
import org.batfish.representation.juniper.JuniperConfiguration;
import org.batfish.representation.juniper.JunosApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosSecurityPolicyIpv6MatchesTest {

  private static final String HOSTNAME = "security-policy-ipv6-matches";

  @TempDir public File _folder;

  private static void assertTerm(
      BaseApplication.Term term, @Nullable Integer type, @Nullable Integer code) {
    assertEquals(
        ImmutableSet.of(IpProtocol.IPV6_ICMP),
        ImmutableSet.copyOf(term.getHeaderSpace().getIpProtocols()));
    assertEquals(type, term.getIcmp6Type());
    assertEquals(code, term.getIcmp6Code());
  }

  private static void assertPredefined(
      JunosApplication application, @Nullable Integer type, @Nullable Integer code) {
    assertTerm(application.getBaseApplication().getTerms().get("t1"), type, code);
  }

  /** Values of {@code groups junos-defaults applications} on a device. */
  @Test
  void testPredefinedApplications() {
    assertPredefined(JunosApplication.JUNOS_ICMP6_ALL, null, null);
    assertPredefined(JunosApplication.JUNOS_ICMP6_DST_UNREACH_ADDR, 1, 3);
    assertPredefined(JunosApplication.JUNOS_ICMP6_DST_UNREACH_ADMIN, 1, 1);
    assertPredefined(JunosApplication.JUNOS_ICMP6_DST_UNREACH_BEYOND, 1, 2);
    assertPredefined(JunosApplication.JUNOS_ICMP6_DST_UNREACH_PORT, 1, 4);
    assertPredefined(JunosApplication.JUNOS_ICMP6_DST_UNREACH_ROUTE, 1, 0);
    assertPredefined(JunosApplication.JUNOS_ICMP6_ECHO_REPLY, 129, null);
    assertPredefined(JunosApplication.JUNOS_ICMP6_ECHO_REQUEST, 128, null);
    assertPredefined(JunosApplication.JUNOS_ICMP6_PACKET_TOO_BIG, 2, 0);
    assertPredefined(JunosApplication.JUNOS_ICMP6_PARAM_PROB_HEADER, 4, 0);
    assertPredefined(JunosApplication.JUNOS_ICMP6_PARAM_PROB_NEXTHDR, 4, 1);
    assertPredefined(JunosApplication.JUNOS_ICMP6_PARAM_PROB_OPTION, 4, 2);
    assertPredefined(JunosApplication.JUNOS_ICMP6_TIME_EXCEED_REASSEMBLY, 3, 1);
    assertPredefined(JunosApplication.JUNOS_ICMP6_TIME_EXCEED_TRANSIT, 3, 0);
  }

  @Test
  void testApplicationExtraction() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    JuniperConfiguration vc = getVendorConfiguration(batfish, HOSTNAME);
    Map<String, BaseApplication> applications = vc.getMasterLogicalSystem().getApplications();

    assertTerm(applications.get("INLINE").getMainTerm(), 1, 4);
    assertTerm(applications.get("TERMS").getTerms().get("REQUEST"), 128, null);
    assertTerm(applications.get("TERMS").getTerms().get("ZERO"), 3, 0);

    ApplicationSet set = vc.getMasterLogicalSystem().getApplicationSets().get("SET");
    assertThat(set.getMembers(), hasSize(1));
    assertThat(
        set.getUnconvertedMembers(),
        contains(
            JunosApplication.JUNOS_ICMP6_ECHO_REQUEST, JunosApplication.JUNOS_ICMP6_ECHO_REPLY));
  }

  @Test
  void testPolicyExtraction() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    JuniperConfiguration vc = getVendorConfiguration(batfish, HOSTNAME);
    Map<String, FwTerm> terms =
        vc.getMasterLogicalSystem().getSecurityPolicies().values().iterator().next().getTerms();

    FwTerm any6 = terms.get("ANY6");
    assertThat(
        any6.getFrom6s(),
        contains(
            new Fw6FromSourceAddress(Ip6Wildcard.ANY, false),
            new Fw6FromDestinationAddress(Ip6Wildcard.ANY, false)));
    assertThat(any6.getFroms(), empty());

    assertThat(
        terms.get("ALL").getFrom6s(),
        contains(new Fw6FromJunosApplication(JunosApplication.JUNOS_ICMP6_ALL)));
    FwTerm packetTooBig = terms.get("PTB");
    assertThat(
        packetTooBig.getFrom6s(),
        contains(new Fw6FromJunosApplication(JunosApplication.JUNOS_ICMP6_PACKET_TOO_BIG)));
    assertThat(packetTooBig.getFromApplicationSetMembers(), empty());
  }

  /** The predefined applications that are not converted still say so. */
  @Test
  void testWarnings() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    assertThat(getParseWarnings(batfish, HOSTNAME), empty());
    List<Warning> redFlags =
        List.copyOf(
            batfish
                .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
                .getWarnings()
                .getOrDefault("configs/" + HOSTNAME, new Warnings())
                .getRedFlagWarnings());
    assertThat(
        redFlags,
        containsInAnyOrder(
            hasText("unimplemented pre-defined junos application: 'junos-icmp6-echo-request'"),
            hasText("unimplemented pre-defined junos application: 'junos-icmp6-echo-reply'"),
            hasText("unimplemented pre-defined junos application: 'junos-icmp6-packet-too-big'")));
  }
}
