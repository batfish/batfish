package org.batfish.vendor.sonic.representation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.google.common.testing.EqualsTester;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.util.BatfishObjectMapper;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.Prefix6;
import org.batfish.vendor.sonic.representation.AclRule.PacketAction;
import org.junit.jupiter.api.Test;

class AclRuleTest {

  @Test
  void testJacksonDeserialization() throws JsonProcessingException {
    String input =
        " {\n"
            + "      \"ETHER_TYPE\": \"2048\",\n"
            + "      \"PACKET_ACTION\": \"DROP\",\n"
            + "      \"PRIORITY\": \"1\"\n"
            + "    }";
    assertEquals(
        AclRule.builder()
            .setPacketAction(PacketAction.DROP)
            .setPriority(1)
            .setEtherType(2048)
            .build(),
        BatfishObjectMapper.mapper().readValue(input, AclRule.class));
  }

  /** The IPv6 matches, with an address given as a prefix or without a length. */
  @Test
  void testJacksonDeserializationIpv6() throws JsonProcessingException {
    String input =
        "{\"SRC_IPV6\": \"2001:db8::/32\", \"DST_IPV6\": \"2001:db8::1\", \"NEXT_HEADER\": \"58\"}";
    assertEquals(
        AclRule.builder()
            .setSrcIpv6(Prefix6.parse("2001:db8::/32"))
            .setDstIpv6(Prefix6.parse("2001:db8::1/128"))
            .setNextHeader(58)
            .build(),
        BatfishObjectMapper.mapper().readValue(input, AclRule.class));
  }

  @Test
  void testHasIpv6Match() {
    assertFalse(AclRule.builder().setIpProtocol(17).build().hasIpv6Match());
    assertTrue(AclRule.builder().setSrcIpv6(Prefix6.ZERO).build().hasIpv6Match());
    assertTrue(AclRule.builder().setDstIpv6(Prefix6.ZERO).build().hasIpv6Match());
    assertTrue(AclRule.builder().setNextHeader(6).build().hasIpv6Match());
  }

  @Test
  void testJavaSerialization() {
    AclRule obj = AclRule.builder().build();
    assertEquals(obj, SerializationUtils.clone(obj));
  }

  @SuppressWarnings("UnstableApiUsage")
  @Test
  void testEquals() {
    AclRule.Builder builder = AclRule.builder();
    new EqualsTester()
        .addEqualityGroup(builder.build(), builder.build())
        .addEqualityGroup(builder.setIpProtocol(17).build())
        .addEqualityGroup(builder.setDstIp(Prefix.parse("1.1.1.1/24")).build())
        .addEqualityGroup(builder.setSrcIp(Prefix.parse("1.1.1.1/24")).build())
        .addEqualityGroup(builder.setL4DstPort(17).build())
        .addEqualityGroup(builder.setL4SrcPort(17).build())
        .addEqualityGroup(builder.setPriority(17).build())
        .addEqualityGroup(builder.setPacketAction(PacketAction.ACCEPT).build())
        .addEqualityGroup(builder.setEtherType(2048).build())
        .addEqualityGroup(builder.setSrcIpv6(Prefix6.parse("2001:db8::/32")).build())
        .addEqualityGroup(builder.setDstIpv6(Prefix6.parse("2001:db8::/32")).build())
        .addEqualityGroup(builder.setNextHeader(17).build())
        .testEquals();
  }
}
