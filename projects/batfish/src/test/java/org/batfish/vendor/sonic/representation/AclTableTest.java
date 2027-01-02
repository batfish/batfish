package org.batfish.vendor.sonic.representation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.google.common.collect.ImmutableList;
import com.google.common.testing.EqualsTester;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.util.BatfishObjectMapper;
import org.batfish.vendor.sonic.representation.AclTable.Stage;
import org.batfish.vendor.sonic.representation.AclTable.Type;
import org.junit.jupiter.api.Test;

class AclTableTest {

  @Test
  void testJacksonDeserialization() throws JsonProcessingException {
    String input =
        " {"
            + "    \"services\": ["
            + "        \"SSH\""
            + "    ],"
            + "    \"type\": \"CTRLPLANE\","
            + "    \"policy_desc\": \"ACLSSH\","
            + "    \"stage\": \"ingress\","
            + "    \"ports\": ["
            + "        \"Ethernet0\""
            + "    ]"
            + "}";
    assertEquals(
        AclTable.builder()
            .setPorts(ImmutableList.of("Ethernet0"))
            .setServices(ImmutableList.of("SSH"))
            .setStage(Stage.INGRESS)
            .setType(Type.CTRLPLANE)
            .build(),
        BatfishObjectMapper.mapper().readValue(input, AclTable.class));
  }

  @Test
  void testJacksonDeserializationIpv6() throws JsonProcessingException {
    assertEquals(
        AclTable.builder().setType(Type.L3V6).build(),
        BatfishObjectMapper.mapper().readValue("{\"type\": \"L3V6\"}", AclTable.class));
  }

  @Test
  void testJavaSerialization() {
    AclTable obj =
        AclTable.builder()
            .setPorts(ImmutableList.of())
            .setStage(Stage.EGRESS)
            .setType(Type.L3)
            .build();
    assertEquals(obj, SerializationUtils.clone(obj));
  }

  @SuppressWarnings("UnstableApiUsage")
  @Test
  void testEquals() {
    AclTable.Builder builder = AclTable.builder();
    new EqualsTester()
        .addEqualityGroup(
            builder.build(), builder.build(), builder.setPorts(ImmutableList.of()).build())
        .addEqualityGroup(builder.setPorts(ImmutableList.of("a")).build())
        .addEqualityGroup(builder.setServices(ImmutableList.of("SNMP")).build())
        .addEqualityGroup(builder.setStage(Stage.INGRESS).build())
        .addEqualityGroup(builder.setType(Type.L3).build())
        .testEquals();
  }
}
