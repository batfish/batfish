package org.batfish.grammar.cisco_asa;

import static org.batfish.datamodel.ConfigurationFormat.CISCO_ASA;
import static org.batfish.datamodel.matchers.AclLineMatchers.isExprAclLineThat;
import static org.batfish.datamodel.matchers.ExprAclLineMatchers.hasMatchCondition;
import static org.batfish.datamodel.matchers.HeaderSpaceMatchers.hasDstIps;
import static org.batfish.datamodel.matchers.HeaderSpaceMatchers.hasSrcIps;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.accepts;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.rejects;
import static org.batfish.datamodel.matchers.IpSpaceMatchers.containsIp;
import static org.batfish.datamodel.matchers.MatchHeaderSpaceMatchers.hasHeaderSpace;
import static org.batfish.datamodel.matchers.MatchHeaderSpaceMatchers.isMatchHeaderSpaceThat;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.Iterables;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import org.batfish.datamodel.AclLine;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Flow;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.IpProtocol;
import org.batfish.main.BatfishTestUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CiscoAsaAclTest {
  private static final String TESTCONFIGS_PREFIX = "org/batfish/grammar/cisco_asa/testconfigs/";

  @TempDir public File _folder;

  private Configuration parseConfig(String hostname) throws IOException {
    String[] names = new String[] {TESTCONFIGS_PREFIX + hostname};
    Map<String, Configuration> configs = BatfishTestUtils.parseTextConfigs(_folder, names);
    assertThat(configs, hasKey(hostname.toLowerCase()));
    Configuration c = configs.get(hostname.toLowerCase());
    assertThat(c.getConfigurationFormat(), equalTo(CISCO_ASA));
    return c;
  }

  @Test
  void testAclMasks() throws IOException {
    Configuration c = parseConfig("aclAsa");
    IpAccessList acl = c.getIpAccessLists().get("acl");
    AclLine line = Iterables.getOnlyElement(acl.getLines());

    ImmutableList.of("1.2.3.0", "1.2.3.255").stream()
        .map(Ip::parse)
        .forEach(ip ->
            assertThat(
                line,
                isExprAclLineThat(
                    hasMatchCondition(
                        isMatchHeaderSpaceThat(hasHeaderSpace(hasSrcIps(containsIp(ip))))))));
    ImmutableList.of("4.3.0.0", "4.3.255.255").stream()
        .map(Ip::parse)
        .forEach(ip ->
            assertThat(
                line,
                isExprAclLineThat(
                    hasMatchCondition(
                        isMatchHeaderSpaceThat(hasHeaderSpace(hasDstIps(containsIp(ip))))))));
  }

  @Test
  void testAclLogOption() throws IOException {
    Configuration c = parseConfig("asaAclLogOption");
    IpAccessList acl = c.getIpAccessLists().get("acl");
    // 11 deny lines, one per form of the log option, and the final permit
    assertThat(acl.getLines(), hasSize(12));
    for (int i = 1; i <= 11; i++) {
      Flow flow =
          Flow.builder()
              .setIngressNode(c.getHostname())
              .setSrcIp(Ip.parse("192.0.2.1"))
              .setDstIp(Ip.parse("10.0.0." + i))
              .setIpProtocol(IpProtocol.TCP)
              .setSrcPort(49152)
              .setDstPort(22)
              .build();
      assertThat(acl, rejects(flow, null, c));
    }
  }

  @Test
  void testProtocolObjectGroupWithPort() throws IOException {
    Configuration c = parseConfig("asa-acl-protocol-group-port");
    Ip host = Ip.parse("10.0.0.1");
    Ip other = Ip.parse("10.0.0.2");
    Flow.Builder flow = Flow.builder().setIngressNode(c.getHostname());

    IpAccessList dst = c.getIpAccessLists().get("DST");
    flow.setSrcIp(other).setDstIp(host).setSrcPort(1234);
    assertThat(dst, accepts(flow.setIpProtocol(IpProtocol.TCP).setDstPort(53).build(), null, c));
    assertThat(dst, accepts(flow.setIpProtocol(IpProtocol.UDP).setDstPort(53).build(), null, c));
    assertThat(dst, rejects(flow.setIpProtocol(IpProtocol.TCP).setDstPort(179).build(), null, c));
    assertThat(dst, rejects(flow.setIpProtocol(IpProtocol.UDP).setDstPort(54).build(), null, c));

    IpAccessList src = c.getIpAccessLists().get("SRC");
    flow.setSrcIp(other).setDstIp(host).setDstPort(1234);
    assertThat(src, accepts(flow.setIpProtocol(IpProtocol.TCP).setSrcPort(53).build(), null, c));
    assertThat(src, accepts(flow.setIpProtocol(IpProtocol.UDP).setSrcPort(53).build(), null, c));
    assertThat(src, rejects(flow.setIpProtocol(IpProtocol.TCP).setSrcPort(54).build(), null, c));
  }
}
