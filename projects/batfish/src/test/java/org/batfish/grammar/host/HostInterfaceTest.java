package org.batfish.grammar.host;

import static org.batfish.datamodel.matchers.InterfaceMatchers.hasEncapsulationVlan;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasInterfaceType;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isProxyArp;
import static org.batfish.datamodel.transformation.Transformation.always;
import static org.batfish.datamodel.transformation.TransformationStep.assignSourceIp;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import org.batfish.common.Warnings;
import org.batfish.common.util.BatfishObjectMapper;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.InterfaceAddress;
import org.batfish.datamodel.InterfaceType;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.NetworkFactory;
import org.batfish.representation.host.HostInterface;
import org.hamcrest.FeatureMatcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HostInterfaceTest {

  public static class IsShared extends FeatureMatcher<HostInterface, Boolean> {

    public IsShared() {
      super(equalTo(true), "shared", "shared");
    }

    @Override
    protected Boolean featureValueOf(HostInterface actual) {
      return actual.getShared();
    }
  }

  public static IsShared isShared() {
    return new IsShared();
  }

  private Configuration _c;

  private NetworkFactory _factory;

  private Warnings _w;

  @BeforeEach
  void setup() {
    _factory = new NetworkFactory();
    _c =
        _factory
            .configurationBuilder()
            .setConfigurationFormat(ConfigurationFormat.HOST)
            .setHostname("hostInterfaceTest")
            .build();
    _w = new Warnings();
  }

  @Test
  void testToInterface() {
    String name = "eth0";
    HostInterface hi = new HostInterface(name);
    hi.setCanonicalName(name);
    Interface i = hi.toInterface(_c, new Warnings());

    /* Check defaults */
    assertThat(i, allOf(hasInterfaceType(InterfaceType.PHYSICAL), isProxyArp(equalTo(false))));
  }

  @Test
  void testShared() throws IOException {
    Ip sharedIp = Ip.parse("1.0.0.1");
    InterfaceAddress sharedAddress = ConcreteInterfaceAddress.create(sharedIp, 24);
    String nonShared1Prefix = "2.0.0.2/24";
    String nonShared2Prefix = "3.0.0.2/24";
    String ifaceSharedText =
        "{\"name\":\"shared_interface\", \"prefix\":\"" + sharedAddress + "\", \"shared\":true}";
    String ifaceNonShared1Text =
        "{\"name\":\"non_shared1_interface\", \"prefix\":\""
            + nonShared1Prefix
            + "\", \"shared\":false}";
    String ifaceNonShared2Text =
        "{\"name\":\"non_shared2_interface\", \"prefix\":\"" + nonShared2Prefix + "\"}";

    HostInterface sharedHostInterface =
        BatfishObjectMapper.mapper().readValue(ifaceSharedText, HostInterface.class);
    HostInterface nonShared1HostInterface =
        BatfishObjectMapper.mapper().readValue(ifaceNonShared1Text, HostInterface.class);
    HostInterface nonShared2HostInterface =
        BatfishObjectMapper.mapper().readValue(ifaceNonShared2Text, HostInterface.class);
    Interface sharedInterface = sharedHostInterface.toInterface(_c, _w);
    Interface nonShared1Interface = nonShared1HostInterface.toInterface(_c, _w);
    Interface nonShared2Interface = nonShared2HostInterface.toInterface(_c, _w);

    /*
     * Check that shared status from text is propagated into instances with correct defaults.
     */
    assertThat(sharedHostInterface, isShared());
    assertThat(nonShared1HostInterface, not(isShared()));
    assertThat(nonShared2HostInterface, not(isShared()));

    /*
     * The shared interface should contain source NAT info as indicated, while the other interfaces
     * should not contain any source NAT information.
     */
    assertThat(
        sharedInterface.getOutgoingTransformation(),
        equalTo(always().apply(assignSourceIp(sharedIp, sharedIp)).build()));
    assertThat(nonShared1Interface.getOutgoingTransformation(), nullValue());
    assertThat(nonShared2Interface.getOutgoingTransformation(), nullValue());
  }

  @Test
  void testIpv6Addresses() throws IOException {
    String text =
        "{\"name\":\"eth0\", \"prefix\":\"1.0.0.1/24\","
            + " \"otherPrefixes\":[\"2.0.0.1/24\"], \"prefix6\":\"2001:db8::1/64\","
            + " \"otherPrefixes6\":[\"2001:db8:1::1/64\", \"fe80::1/64\"]}";

    HostInterface hi = BatfishObjectMapper.mapper().readValue(text, HostInterface.class);

    assertThat(hi.getAddress(), equalTo(ConcreteInterfaceAddress.parse("1.0.0.1/24")));
    assertThat(hi.getOtherAddresses(), contains(ConcreteInterfaceAddress.parse("2.0.0.1/24")));
    assertThat(hi.getAddress6(), equalTo(ConcreteInterfaceAddress6.parse("2001:db8::1/64")));
    assertThat(
        hi.getOtherAddresses6(),
        contains(
            ConcreteInterfaceAddress6.parse("2001:db8:1::1/64"),
            ConcreteInterfaceAddress6.parse("fe80::1/64")));

    HostInterface clone = BatfishObjectMapper.clone(hi, HostInterface.class);
    assertThat(clone.getAddress6(), equalTo(hi.getAddress6()));
    assertThat(clone.getOtherAddresses6(), equalTo(hi.getOtherAddresses6()));
  }

  @Test
  void testIpv6AddressesDefault() {
    HostInterface hi = new HostInterface("eth0");

    assertThat(hi.getAddress6(), nullValue());
    assertThat(hi.getOtherAddresses6(), empty());
  }

  @Test
  void testIpv6OnlyInterface() throws IOException {
    String text = "{\"name\":\"eth0\", \"prefix6\":\"2001:db8::1/64\", \"shared\":true}";

    HostInterface hi = BatfishObjectMapper.mapper().readValue(text, HostInterface.class);
    hi.setCanonicalName("eth0");
    Interface i = hi.toInterface(_c, _w);

    assertThat(hi.getAddress6(), equalTo(ConcreteInterfaceAddress6.parse("2001:db8::1/64")));
    assertThat(i.getAllAddresses(), empty());
    assertThat(i.getOutgoingTransformation(), nullValue());
  }

  @Test
  void testEncapsulationVlan() {
    Integer encapsulationVlan = 5;
    HostInterface hi = new HostInterface("e0");
    hi.setEncapsulationVlan(encapsulationVlan);
    HostInterface des = BatfishObjectMapper.clone(hi, HostInterface.class);

    assertEquals(des.getEncapsulationVlan(), encapsulationVlan);

    Configuration c = new Configuration("h1", ConfigurationFormat.HOST);
    Interface i = des.toInterface(c, new Warnings());

    assertThat(i, hasEncapsulationVlan(encapsulationVlan));
  }
}
