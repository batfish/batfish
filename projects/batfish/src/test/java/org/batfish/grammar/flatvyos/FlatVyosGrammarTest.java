package org.batfish.grammar.flatvyos;

import static com.google.common.collect.Iterables.getOnlyElement;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.batfish.common.NetworkSnapshot;
import org.batfish.common.Warnings;
import org.batfish.common.Warnings.ParseWarning;
import org.batfish.config.Settings;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.Prefix6;
import org.batfish.grammar.silent_syntax.SilentSyntaxCollection;
import org.batfish.identifiers.NetworkId;
import org.batfish.identifiers.SnapshotId;
import org.batfish.representation.vyos.Interface;
import org.batfish.representation.vyos.InterfaceType;
import org.batfish.representation.vyos.VyosConfiguration;
import org.junit.jupiter.api.Test;

class FlatVyosGrammarTest {

  private final Warnings _warnings = new Warnings(true, true, true);

  private VyosConfiguration parseLines(String... lines) {
    String text = String.join("\n", lines) + "\n";
    FlatVyosCombinedParser parser = new FlatVyosCombinedParser(text, new Settings());
    FlatVyosControlPlaneExtractor extractor =
        new FlatVyosControlPlaneExtractor(text, parser, _warnings, new SilentSyntaxCollection());
    extractor.processParseTree(
        new NetworkSnapshot(new NetworkId("network"), new SnapshotId("snapshot")), parser.parse());
    return (VyosConfiguration) extractor.getVendorConfiguration();
  }

  @Test
  void testInterfaceIpv6Address() {
    VyosConfiguration c =
        parseLines(
            "set interfaces ethernet eth0 address 192.0.2.1/24",
            "set interfaces ethernet eth0 address 2001:db8::1/64",
            "set interfaces ethernet eth0 address 2001:DB8:1::/127",
            "set interfaces ethernet eth0 address fe80::1/64",
            "set interfaces loopback lo address 2001:db8::2/128");

    Interface eth0 = c.getInterfaces().get("eth0");
    assertThat(
        eth0.getIpv6Addresses(),
        contains(
            ConcreteInterfaceAddress6.parse("2001:db8::1/64"),
            ConcreteInterfaceAddress6.parse("2001:db8:1::/127"),
            ConcreteInterfaceAddress6.parse("fe80::1/64")));
    assertThat(eth0.getAllAddresses(), contains(ConcreteInterfaceAddress.parse("192.0.2.1/24")));
    assertThat(eth0.getAddress(), equalTo(ConcreteInterfaceAddress.parse("192.0.2.1/24")));

    Interface lo = c.getInterfaces().get("lo");
    assertThat(lo.getIpv6Addresses(), contains(ConcreteInterfaceAddress6.parse("2001:db8::2/128")));
    assertThat(lo.getAllAddresses(), empty());
    assertNull(lo.getAddress());
    assertThat(_warnings.getParseWarnings(), empty());
  }

  @Test
  void testInterfaceIpv6AddressEui64() {
    VyosConfiguration c =
        parseLines(
            "set interfaces ethernet eth0 ipv6 address eui64 2001:db8:beef::/64",
            "set interfaces ethernet eth0 ipv6 address eui64 fe80::/64");

    Interface eth0 = c.getInterfaces().get("eth0");
    assertThat(
        eth0.getIpv6Eui64Prefixes(),
        contains(Prefix6.parse("2001:db8:beef::/64"), Prefix6.parse("fe80::/64")));
    assertThat(eth0.getIpv6Addresses(), empty());
    assertThat(_warnings.getParseWarnings(), empty());
  }

  /** Types that Batfish has no bandwidth for do not fail on their IPv6 statements. */
  @Test
  void testInterfaceIpv6OnlyUnsupportedType() {
    VyosConfiguration c =
        parseLines(
            "set interfaces dummy dum0 address 2001:db8::1/64",
            "set interfaces tunnel tun0 ipv6 address eui64 2001:db8::/64");

    assertThat(c.getInterfaces().get("dum0").getType(), equalTo(InterfaceType.DUMMY));
    assertThat(c.getInterfaces().get("dum0").getIpv6Addresses(), hasSize(1));
    assertThat(c.getInterfaces().get("tun0").getIpv6Eui64Prefixes(), hasSize(1));
    assertThat(_warnings.getParseWarnings(), empty());
  }

  @Test
  void testInterfaceIpv6AddressInvalid() {
    VyosConfiguration c = parseLines("set interfaces ethernet eth0 address ::/0");

    assertThat(c.getInterfaces().get("eth0").getIpv6Addresses(), empty());
    ParseWarning warning = getOnlyElement(_warnings.getParseWarnings());
    assertThat(warning.getComment(), equalTo("Invalid IPv6 interface address: ::/0"));
  }

  /** An interface with only IPv6 statements is not converted. */
  @Test
  void testInterfaceIpv6Conversion() {
    VyosConfiguration vc =
        parseLines(
            "set system host-name router",
            "set interfaces ethernet eth0 address 2001:db8::1/64",
            "set interfaces loopback lo ipv6 address eui64 2001:db8:1::/64",
            "set interfaces dummy dum0 address 2001:db8:2::1/64");
    vc.setVendor(ConfigurationFormat.VYOS);
    vc.setWarnings(_warnings);
    Configuration c = getOnlyElement(vc.toVendorIndependentConfigurations());

    assertThat(c.getAllInterfaces(), anEmptyMap());
  }

  /** A statement that is not an IPv6 one makes the interface converted, in either order. */
  @Test
  void testInterfaceHasNonIpv6Statement() {
    VyosConfiguration c =
        parseLines(
            "set interfaces ethernet eth0 address 2001:db8::1/64",
            "set interfaces ethernet eth0 address 192.0.2.1/24",
            "set interfaces ethernet eth1 description to-core",
            "set interfaces ethernet eth1 address 2001:db8:1::1/64",
            "set interfaces ethernet eth2 address 2001:db8:2::1/64");

    assertTrue(c.getInterfaces().get("eth0").getHasNonIpv6Statement());
    assertThat(c.getInterfaces().get("eth0").getBandwidth(), equalTo(1E12d));
    assertTrue(c.getInterfaces().get("eth1").getHasNonIpv6Statement());
    assertFalse(c.getInterfaces().get("eth2").getHasNonIpv6Statement());
  }
}
