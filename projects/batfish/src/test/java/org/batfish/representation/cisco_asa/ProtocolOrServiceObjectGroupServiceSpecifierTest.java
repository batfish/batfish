package org.batfish.representation.cisco_asa;

import static org.batfish.datamodel.acl.AclLineMatchExprs.and;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchDstPort;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchIpProtocols;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchSrcPort;
import static org.batfish.representation.cisco_asa.AsaConfiguration.computeProtocolObjectGroupAclName;
import static org.batfish.representation.cisco_asa.AsaConfiguration.computeServiceObjectGroupAclName;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.Map;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.FalseExpr;
import org.batfish.datamodel.acl.PermittedByAcl;
import org.junit.jupiter.api.Test;

class ProtocolOrServiceObjectGroupServiceSpecifierTest {
  private static final Map<String, ObjectGroup> GROUPS =
      ImmutableMap.of("p", new ProtocolObjectGroup("p"), "s", new ServiceObjectGroup("s", null));
  private static final AclLineMatchExpr PROTOCOL_GROUP =
      new PermittedByAcl(computeProtocolObjectGroupAclName("p"), "Match object-group: 'p'");

  private static AclLineMatchExpr convert(String name, SubRange src, SubRange dst) {
    return new ProtocolOrServiceObjectGroupServiceSpecifier(name, toList(src), toList(dst))
        .toAclLineMatchExpr(GROUPS, ImmutableMap.of());
  }

  private static ImmutableList<SubRange> toList(SubRange range) {
    return range == null ? ImmutableList.of() : ImmutableList.of(range);
  }

  @Test
  void testNoPorts() {
    assertThat(convert("p", null, null), equalTo(PROTOCOL_GROUP));
    assertThat(
        convert("s", null, null),
        equalTo(
            new PermittedByAcl(computeServiceObjectGroupAclName("s"), "Match object-group: 's'")));
  }

  @Test
  void testPortsOnlyMatchProtocolsWithPorts() {
    AclLineMatchExpr hasPorts = matchIpProtocols(IpProtocol.TCP, IpProtocol.UDP, IpProtocol.SCTP);
    assertThat(
        convert("p", null, new SubRange(53)),
        equalTo(and(PROTOCOL_GROUP, hasPorts, matchDstPort(53))));
    assertThat(
        convert("p", new SubRange(1, 2), null),
        equalTo(and(PROTOCOL_GROUP, hasPorts, matchSrcPort(IntegerSpace.of(new SubRange(1, 2))))));
  }

  @Test
  void testUndefined() {
    assertThat(convert("undefined", null, new SubRange(53)), equalTo(FalseExpr.INSTANCE));
  }
}
