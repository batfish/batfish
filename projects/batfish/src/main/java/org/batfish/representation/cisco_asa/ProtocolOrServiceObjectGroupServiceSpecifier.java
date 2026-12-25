package org.batfish.representation.cisco_asa;

import static org.batfish.datamodel.acl.AclLineMatchExprs.and;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchDstPort;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchIpProtocols;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchSrcPort;

import com.google.common.collect.ImmutableList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nonnull;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.FalseExpr;
import org.batfish.datamodel.acl.PermittedByAcl;

/**
 * A reference to a protocol or service object-group, with the source and destination ports of the
 * ACL line. ASA allows ports on a line that references a protocol object-group.
 */
public class ProtocolOrServiceObjectGroupServiceSpecifier implements AccessListServiceSpecifier {

  private static final AclLineMatchExpr PROTOCOLS_WITH_PORTS =
      matchIpProtocols(IpProtocol.TCP, IpProtocol.UDP, IpProtocol.SCTP);

  private final String _name;
  private final List<SubRange> _srcPortRanges;
  private final List<SubRange> _dstPortRanges;

  public ProtocolOrServiceObjectGroupServiceSpecifier(
      String name, Iterable<SubRange> srcPortRanges, Iterable<SubRange> dstPortRanges) {
    _name = name;
    _srcPortRanges = ImmutableList.copyOf(srcPortRanges);
    _dstPortRanges = ImmutableList.copyOf(dstPortRanges);
  }

  @Override
  public @Nonnull AclLineMatchExpr toAclLineMatchExpr(
      Map<String, ObjectGroup> objectGroups, Map<String, ServiceObject> serviceObjects) {
    ObjectGroup objectGroup = objectGroups.get(_name);
    String aclName;
    if (objectGroup instanceof ProtocolObjectGroup) {
      aclName = AsaConfiguration.computeProtocolObjectGroupAclName(_name);
    } else if (objectGroup instanceof ServiceObjectGroup) {
      aclName = AsaConfiguration.computeServiceObjectGroupAclName(_name);
    } else {
      return FalseExpr.INSTANCE;
    }
    AclLineMatchExpr matchGroup =
        new PermittedByAcl(aclName, String.format("Match object-group: '%s'", _name));
    if (_srcPortRanges.isEmpty() && _dstPortRanges.isEmpty()) {
      return matchGroup;
    }
    ImmutableList.Builder<AclLineMatchExpr> conjuncts = ImmutableList.builder();
    conjuncts.add(matchGroup, PROTOCOLS_WITH_PORTS);
    if (!_srcPortRanges.isEmpty()) {
      conjuncts.add(matchSrcPort(IntegerSpace.unionOfSubRanges(_srcPortRanges)));
    }
    if (!_dstPortRanges.isEmpty()) {
      conjuncts.add(matchDstPort(IntegerSpace.unionOfSubRanges(_dstPortRanges)));
    }
    return and(conjuncts.build());
  }
}
