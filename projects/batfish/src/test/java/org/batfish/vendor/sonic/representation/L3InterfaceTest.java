package org.batfish.vendor.sonic.representation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.common.collect.ImmutableMap;
import com.google.common.testing.EqualsTester;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;
import org.junit.jupiter.api.Test;

class L3InterfaceTest {

  @Test
  void testJavaSerialization() {
    L3Interface obj =
        new L3Interface(
            ImmutableMap.of(
                ConcreteInterfaceAddress.parse("172.19.93.0/31"),
                InterfaceKeyProperties.builder().setSecondary(true).build()));
    obj.addAddress6(
        ConcreteInterfaceAddress6.parse("2001:db8::1/64"),
        InterfaceKeyProperties.builder().build());
    obj.setIpv6UseLinkLocalOnly(true);
    assertEquals(obj, SerializationUtils.clone(obj));
  }

  @SuppressWarnings("UnstableApiUsage")
  @Test
  void testEquals() {
    L3Interface v6 = new L3Interface(ImmutableMap.of());
    v6.addAddress6(
        ConcreteInterfaceAddress6.parse("2001:db8::1/64"),
        InterfaceKeyProperties.builder().build());
    L3Interface linkLocalOnly = new L3Interface(ImmutableMap.of());
    linkLocalOnly.setIpv6UseLinkLocalOnly(true);
    new EqualsTester()
        .addEqualityGroup(new L3Interface(ImmutableMap.of()), new L3Interface(ImmutableMap.of()))
        .addEqualityGroup(
            new L3Interface(
                ImmutableMap.of(
                    ConcreteInterfaceAddress.parse("172.19.93.0/31"),
                    InterfaceKeyProperties.builder().build())))
        .addEqualityGroup(v6)
        .addEqualityGroup(linkLocalOnly)
        .testEquals();
  }
}
