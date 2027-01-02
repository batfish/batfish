package org.batfish.grammar.flatjuniper;

import static org.batfish.common.matchers.ParseWarningMatchers.hasText;
import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasDefinedStructureWithDefinitionLines;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.batfish.grammar.JunosGrammarTestUtils.getVendorConfiguration;
import static org.batfish.representation.juniper.JuniperStructureType.ADDRESS_BOOK;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.hasKey;

import java.io.File;
import java.io.IOException;
import java.util.List;
import org.batfish.common.Warnings.ParseWarning;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.Ip6Wildcard;
import org.batfish.datamodel.Prefix6;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.main.Batfish;
import org.batfish.representation.juniper.AddressBook;
import org.batfish.representation.juniper.JuniperConfiguration;
import org.batfish.representation.juniper.LogicalSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosAddressBookIpv6Test {

  private static final String HOSTNAME = "address-book-ipv6";

  @TempDir public File _folder;

  private static Ip6Wildcard prefix(String prefix) {
    return new Ip6Wildcard(Prefix6.parse(prefix));
  }

  private static Ip6Wildcard address(String address) {
    return new Ip6Wildcard(Ip6.parse(address));
  }

  @Test
  void testExtraction() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    JuniperConfiguration vc = getVendorConfiguration(batfish, HOSTNAME);
    LogicalSystem ls = vc.getMasterLogicalSystem();

    AddressBook global = ls.getGlobalAddressBook();
    assertThat(global.getIp6Addresses(), hasEntry("V6-PREFIX", prefix("2001:db8:1::/64")));
    assertThat(global.getIp6Addresses(), hasEntry("V6-HOST-BITS", prefix("2001:db8:2::/64")));
    assertThat(global.getIp6Addresses(), hasEntry("V6-ADDRESS", address("2001:db8:3::1")));
    assertThat(global.getEntries().get("MIXED").getEntries(), hasKey("V6-PREFIX"));
    assertThat(
        ls.getAddressBooks().get("BOOK").getIp6Addresses(),
        hasEntry("V6-ATTACHED", prefix("2001:db8:4::/64")));

    AddressBook inline = ls.getZones().get("INLINE").getAddressBook();
    assertThat(inline.getIp6Addresses(), hasEntry("V6-ZONE", prefix("2001:db8:5::/64")));
    assertThat(inline.getIp6Addresses(), hasEntry("V6-ZONE-ADDRESS", address("2001:db8:6::1")));
    assertThat(inline.getEntries().get("ZONE-SET").getEntries(), hasKey("V6-ZONE"));
  }

  /** IPv6 addresses are stored, but not converted, and say so. */
  @Test
  void testWarningsAndStructures() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    List<ParseWarning> warnings = getParseWarnings(batfish, HOSTNAME);
    assertThat(warnings, everyItem(isTodo()));
    assertThat(
        warnings,
        contains(
            hasText("address V6-PREFIX 2001:db8:1::/64"),
            hasText("address V6-HOST-BITS 2001:db8:2::1/64"),
            hasText("address V6-ADDRESS 2001:db8:3::1"),
            hasText("address V6-ATTACHED 2001:db8:4::/64"),
            hasText("address V6-ZONE 2001:db8:5::/64"),
            hasText("address V6-ZONE-ADDRESS 2001:db8:6::1")));

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae,
        hasDefinedStructureWithDefinitionLines(
            "configs/" + HOSTNAME, ADDRESS_BOOK, "BOOK", contains(11, 12)));
  }
}
