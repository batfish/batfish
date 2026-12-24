package org.batfish.grammar.cisco_asa;

import static org.batfish.datamodel.ConfigurationFormat.CISCO_ASA;
import static org.batfish.datamodel.matchers.AclLineMatchers.isExprAclLineThat;
import static org.batfish.datamodel.matchers.ExprAclLineMatchers.hasAction;
import static org.batfish.datamodel.matchers.ExprAclLineMatchers.hasMatchCondition;
import static org.batfish.datamodel.matchers.HeaderSpaceMatchers.hasDstIps;
import static org.batfish.datamodel.matchers.HeaderSpaceMatchers.hasSrcIps;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.rejects;
import static org.batfish.datamodel.matchers.IpSpaceMatchers.containsIp;
import static org.batfish.datamodel.matchers.MatchHeaderSpaceMatchers.hasHeaderSpace;
import static org.batfish.datamodel.matchers.MatchHeaderSpaceMatchers.isMatchHeaderSpaceThat;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.Iterables;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.batfish.common.Warnings;
import org.batfish.common.Warnings.ParseWarning;
import org.batfish.datamodel.AclLine;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Flow;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.LineAction;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CiscoAsaAclTest {
  private static final String TESTCONFIGS_PREFIX = "org/batfish/grammar/cisco_asa/testconfigs/";

  @TempDir public File _folder;

  private Batfish getBatfish(String hostname) throws IOException {
    return BatfishTestUtils.getBatfishForTextConfigs(_folder, TESTCONFIGS_PREFIX + hostname);
  }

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
  void testAclLogOptions() throws IOException {
    String hostname = "asa-acl-log";
    Batfish batfish = getBatfish(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertThat(c.getConfigurationFormat(), equalTo(CISCO_ASA));
    Warnings warnings =
        batfish
            .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
            .getWarnings()
            .get("configs/" + hostname);
    List<ParseWarning> parseWarnings =
        warnings == null ? ImmutableList.of() : warnings.getParseWarnings();
    assertThat(parseWarnings, empty());

    Flow sshToDeniedHost =
        Flow.builder()
            .setIngressNode(hostname)
            .setSrcIp(Ip.parse("198.51.100.7"))
            .setDstIp(Ip.parse("10.0.1.50"))
            .setIpProtocol(IpProtocol.TCP)
            .setSrcPort(12345)
            .setDstPort(22)
            .build();

    ImmutableList.of(
            "ACL_BARE",
            "ACL_LEVEL_NUM",
            "ACL_LEVEL_INTERVAL",
            "ACL_DEFAULT",
            "ACL_DISABLE",
            "ACL_EMERGENCIES",
            "ACL_ALERTS",
            "ACL_CRITICAL",
            "ACL_ERRORS",
            "ACL_WARNINGS",
            "ACL_NOTIFICATIONS",
            "ACL_INFORMATIONAL",
            "ACL_DEBUGGING",
            "ACL_WARNINGS_INTERVAL",
            "ACL_INFORMATIONAL_INTERVAL",
            "ACL_INTERVAL_ONLY")
        .forEach(aclName -> {
          IpAccessList acl = c.getIpAccessLists().get(aclName);
          assertThat(acl.getLines(), hasSize(2));
          assertThat(acl.getLines().get(0), isExprAclLineThat(hasAction(equalTo(LineAction.DENY))));
          assertThat(
              acl.getLines().get(1), isExprAclLineThat(hasAction(equalTo(LineAction.PERMIT))));
          assertThat(acl, rejects(sshToDeniedHost, null, c));
        });

    IpAccessList outsideIn = c.getIpAccessLists().get("OUTSIDE-IN");
    assertThat(outsideIn.getLines(), hasSize(2));
    assertThat(outsideIn.getLines().get(0), isExprAclLineThat(hasAction(equalTo(LineAction.DENY))));
    assertThat(outsideIn, rejects(sshToDeniedHost, null, c));
  }
}
