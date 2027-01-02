package org.batfish.grammar.flatjuniper;

import static org.batfish.common.matchers.ParseWarningMatchers.hasComment;
import static org.batfish.common.matchers.ParseWarningMatchers.hasText;
import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasNumReferrers;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasUndefinedReference;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.batfish.grammar.JunosGrammarTestUtils.getVendorConfiguration;
import static org.batfish.representation.juniper.JuniperStructureType.CLASS_OF_SERVICE_DSCP_IPV6_CODE_POINT_ALIAS;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasKey;

import com.google.common.collect.ImmutableMap;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.batfish.common.Warnings.ParseWarning;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.Ip6Wildcard;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.Prefix6;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.main.Batfish;
import org.batfish.representation.juniper.ConcreteFirewallFilter;
import org.batfish.representation.juniper.Fw6From;
import org.batfish.representation.juniper.Fw6FromAddress;
import org.batfish.representation.juniper.Fw6FromDestinationAddress;
import org.batfish.representation.juniper.Fw6FromIcmpCode;
import org.batfish.representation.juniper.Fw6FromIcmpType;
import org.batfish.representation.juniper.Fw6FromNextHeader;
import org.batfish.representation.juniper.Fw6FromPayloadProtocol;
import org.batfish.representation.juniper.Fw6FromSourceAddress;
import org.batfish.representation.juniper.Fw6FromTrafficClass;
import org.batfish.representation.juniper.FwTerm;
import org.batfish.representation.juniper.FwThenAccept;
import org.batfish.representation.juniper.FwThenNextIp6;
import org.batfish.representation.juniper.FwThenNop;
import org.batfish.representation.juniper.JuniperConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosFirewallInet6Test {

  private static final String HOSTNAME = "firewall-inet6-matches";

  @TempDir public File _folder;

  private static Ip6Wildcard prefix(String prefix) {
    return new Ip6Wildcard(Prefix6.parse(prefix));
  }

  private static Ip6Wildcard address(String address) {
    return new Ip6Wildcard(Ip6.parse(address));
  }

  private static SubRange number(int number) {
    return SubRange.singleton(number);
  }

  private static Fw6From icmpType(SubRange types) {
    return new Fw6FromIcmpType(types, false);
  }

  @Test
  void testFamiliesAreKeptApart() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    JuniperConfiguration vc = getVendorConfiguration(batfish, HOSTNAME);
    ConcreteFirewallFilter same =
        (ConcreteFirewallFilter) vc.getMasterLogicalSystem().getFirewallFilters().get("SAME");
    assertThat(same.getTerms().keySet(), contains("V4"));
    assertThat(
        vc.getMasterLogicalSystem().getFirewallFilters6().get("SAME").getTerms().keySet(),
        contains("V6"));
    assertThat(
        vc.getMasterLogicalSystem().getFirewallFilters6().get("V6-FIRST").getTerms().keySet(),
        contains("V6"));
    assertThat(vc.getLogicalSystems().get("LS").getFirewallFilters6(), hasKey("LS-FILTER"));

    // The IPv4 filters are converted, whichever family is configured first.
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(HOSTNAME);
    assertThat(c.getIpAccessLists().keySet(), containsInAnyOrder("SAME", "V6-FIRST"));
    assertThat(c.getIpAccessLists().get("SAME").getLines().size(), equalTo(1));
    assertThat(c.getIpAccessLists().get("V6-FIRST").getLines().size(), equalTo(1));
  }

  @Test
  void testExtraction() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    JuniperConfiguration vc = getVendorConfiguration(batfish, HOSTNAME);
    Map<String, FwTerm> terms =
        vc.getMasterLogicalSystem().getFirewallFilters6().get("MATCH").getTerms();
    terms.values().forEach(term -> assertThat(term.getFroms(), empty()));

    assertThat(
        terms.get("ADDRESS").getFrom6s(),
        contains(
            new Fw6FromAddress(prefix("2001:db8:1::/48"), false),
            new Fw6FromAddress(address("2001:db8:2::1"), false),
            new Fw6FromAddress(prefix("2001:db8:3::/64"), true)));
    assertThat(
        terms.get("SOURCE").getFrom6s(),
        contains(
            new Fw6FromSourceAddress(prefix("2001:db8:4::/64"), false),
            new Fw6FromSourceAddress(address("2001:db8:4::1"), true)));
    assertThat(
        terms.get("DESTINATION").getFrom6s(),
        contains(
            new Fw6FromDestinationAddress(prefix("2001:db8::/32"), false),
            new Fw6FromDestinationAddress(address("2001:db8:5::1"), true)));
    assertThat(
        terms.get("NEXT-HEADER").getFrom6s(),
        contains(
            new Fw6FromNextHeader(IpProtocol.TCP, false),
            new Fw6FromNextHeader(IpProtocol.UDP, false),
            new Fw6FromNextHeader(IpProtocol.IPV6_ICMP, true)));
    assertThat(
        terms.get("PAYLOAD").getFrom6s(),
        contains(
            new Fw6FromPayloadProtocol(IpProtocol.UDP, false),
            new Fw6FromPayloadProtocol(IpProtocol.ESP, false),
            new Fw6FromPayloadProtocol(IpProtocol.AHP, false),
            new Fw6FromPayloadProtocol(IpProtocol.TCP, true)));
    assertThat(
        terms.get("TRAFFIC-CLASS").getFrom6s(),
        contains(
            new Fw6FromTrafficClass("af11", false),
            new Fw6FromTrafficClass("MY-ALIAS", false),
            new Fw6FromTrafficClass("0x2e", false),
            new Fw6FromTrafficClass("b101110", true),
            new Fw6FromTrafficClass("UNDEFINED-ALIAS", true)));
    assertThat(
        terms.get("ICMP").getFrom6s(),
        contains(
            icmpType(number(128)),
            icmpType(new SubRange(1, 2)),
            new Fw6FromIcmpType(number(135), true),
            new Fw6FromIcmpType(number(138), true),
            new Fw6FromIcmpCode(number(5), false),
            new Fw6FromIcmpCode(new SubRange(0, 1), false),
            new Fw6FromIcmpCode(number(4), true),
            new Fw6FromIcmpCode(number(2), true)));
    assertThat(
        terms.get("NEXT-IP6-PREFIX").getThens(),
        contains(new FwThenNextIp6(Prefix6.parse("2001:db8::/32")), FwThenAccept.INSTANCE));
    assertThat(
        terms.get("NEXT-IP6-ADDRESS").getThens(),
        contains(new FwThenNextIp6(Prefix6.parse("2001:db8::2/128")), FwThenAccept.INSTANCE));
  }

  @Test
  void testNamedValues() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    JuniperConfiguration vc = getVendorConfiguration(batfish, HOSTNAME);
    Map<String, ConcreteFirewallFilter> filters = vc.getMasterLogicalSystem().getFirewallFilters6();

    Map<String, Integer> types =
        ImmutableMap.<String, Integer>builder()
            .put("certificate-path-advertisement", 149)
            .put("certificate-path-solicitation", 148)
            .put("destination-unreachable", 1)
            .put("echo-reply", 129)
            .put("echo-request", 128)
            .put("home-agent-address-discovery-reply", 145)
            .put("home-agent-address-discovery-request", 144)
            .put("inverse-neighbor-discovery-advertisement", 142)
            .put("inverse-neighbor-discovery-solicitation", 141)
            .put("membership-query", 130)
            .put("membership-report", 131)
            .put("membership-termination", 132)
            .put("mobile-prefix-advertisement-reply", 147)
            .put("mobile-prefix-solicitation", 146)
            .put("neighbor-advertisement", 136)
            .put("neighbor-solicit", 135)
            .put("node-information-reply", 140)
            .put("node-information-request", 139)
            .put("packet-too-big", 2)
            .put("parameter-problem", 4)
            .put("private-experimentation-100", 100)
            .put("private-experimentation-101", 101)
            .put("private-experimentation-200", 200)
            .put("private-experimentation-201", 201)
            .put("redirect", 137)
            .put("router-advertisement", 134)
            .put("router-renumbering", 138)
            .put("router-solicit", 133)
            .put("time-exceeded", 3)
            .build();
    types.forEach((name, type) ->
        assertThat(
            name,
            filters.get("TYPES").getTerms().get(name).getFrom6s(),
            contains(icmpType(number(type)))));

    Map<String, Integer> codes =
        ImmutableMap.<String, Integer>builder()
            .put("ip6-header-bad", 0)
            .put("unrecognized-next-header", 1)
            .put("unrecognized-option", 2)
            .put("ttl-eq-zero-during-reassembly", 1)
            .put("ttl-eq-zero-during-transit", 0)
            .put("administratively-prohibited", 1)
            .put("address-unreachable", 3)
            .put("no-route-to-destination", 0)
            .put("port-unreachable", 4)
            .build();
    codes.forEach((name, code) ->
        assertThat(
            name,
            filters.get("CODES").getTerms().get(name).getFrom6s(),
            contains(new Fw6FromIcmpCode(number(code), false))));

    Map<String, Integer> protocols =
        ImmutableMap.<String, Integer>builder()
            .put("ah", 51)
            .put("dstopts", 60)
            .put("egp", 8)
            .put("esp", 50)
            .put("fragment", 44)
            .put("gre", 47)
            .put("hop-by-hop", 0)
            .put("icmp", 1)
            .put("icmp6", 58)
            .put("icmpv6", 58)
            .put("igmp", 2)
            .put("ipip", 4)
            .put("ipv6", 41)
            .put("mobility", 135)
            .put("no-next-header", 59)
            .put("ospf", 89)
            .put("pim", 103)
            .put("routing", 43)
            .put("rsvp", 46)
            .put("sctp", 132)
            .put("tcp", 6)
            .put("udp", 17)
            .put("vrrp", 112)
            .build();
    protocols.forEach((name, protocol) -> {
      assertThat(
          name,
          filters.get("NEXT-HEADERS").getTerms().get(name).getFrom6s(),
          contains(new Fw6FromNextHeader(IpProtocol.fromNumber(protocol), false)));
      assertThat(
          name,
          filters.get("PAYLOADS").getTerms().get(name).getFrom6s(),
          contains(new Fw6FromPayloadProtocol(IpProtocol.fromNumber(protocol), false)));
    });
  }

  @Test
  void testWarningsAndReferences() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    List<ParseWarning> warnings = getParseWarnings(batfish, HOSTNAME);
    assertThat(warnings, everyItem(isTodo()));
    // Only lines that were not recognized before warn.
    assertThat(
        warnings.stream().map(ParseWarning::getText).collect(Collectors.toList()),
        containsInAnyOrder(
            "address 2001:db8:3::/64 except",
            "next-header-except icmp6",
            "payload-protocol-except tcp",
            "traffic-class af11",
            "traffic-class MY-ALIAS",
            "traffic-class 0x2e",
            "traffic-class-except b101110",
            "traffic-class-except UNDEFINED-ALIAS",
            "icmp-type-except router-renumbering",
            "icmp-code-except unrecognized-option",
            "icmp-type certificate-path-advertisement",
            "icmp-type certificate-path-solicitation",
            "icmp-type home-agent-address-discovery-reply",
            "icmp-type home-agent-address-discovery-request",
            "icmp-type inverse-neighbor-discovery-advertisement",
            "icmp-type inverse-neighbor-discovery-solicitation",
            "icmp-type membership-termination",
            "icmp-type mobile-prefix-advertisement-reply",
            "icmp-type mobile-prefix-solicitation",
            "icmp-type node-information-reply",
            "icmp-type node-information-request",
            "icmp-type private-experimentation-100",
            "icmp-type private-experimentation-101",
            "icmp-type private-experimentation-200",
            "icmp-type private-experimentation-201",
            "icmp-type router-renumbering",
            "icmp-code ip6-header-bad",
            "icmp-code unrecognized-next-header",
            "icmp-code unrecognized-option",
            "icmp-code administratively-prohibited",
            "icmp-code address-unreachable",
            "icmp-code no-route-to-destination",
            "next-header mobility",
            "next-header no-next-header"));

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + HOSTNAME;
    assertThat(
        ccae,
        hasNumReferrers(filename, CLASS_OF_SERVICE_DSCP_IPV6_CODE_POINT_ALIAS, "MY-ALIAS", 1));
    assertThat(
        ccae,
        hasUndefinedReference(
            filename, CLASS_OF_SERVICE_DSCP_IPV6_CODE_POINT_ALIAS, "UNDEFINED-ALIAS"));
  }

  @Test
  void testNothingStored() throws IOException {
    String hostname = "firewall-inet6-nothing-stored";
    Batfish batfish = getBatfish(_folder, hostname);
    JuniperConfiguration vc = getVendorConfiguration(batfish, hostname);

    Map<String, FwTerm> inet6 =
        vc.getMasterLogicalSystem().getFirewallFilters6().get("F").getTerms();
    inet6.values().forEach(term -> assertThat(term.getFrom6s(), empty()));
    assertThat(inet6.get("NEXT-IP6").getThens(), contains(FwThenNop.INSTANCE));
    FwTerm inet =
        ((ConcreteFirewallFilter) vc.getMasterLogicalSystem().getFirewallFilters().get("G"))
            .getTerms()
            .get("T");
    assertThat(inet.getFroms(), empty());
    assertThat(inet.getFrom6s(), empty());
    assertThat(inet.getThens(), contains(FwThenNop.INSTANCE));

    assertThat(
        getParseWarnings(batfish, hostname),
        containsInAnyOrder(
            hasComment("Protocol number must be between 0 and 255"),
            hasText("traffic-class af11"),
            hasText("icmp-type router-renumbering"),
            hasText("icmp-code address-unreachable")));
  }
}
