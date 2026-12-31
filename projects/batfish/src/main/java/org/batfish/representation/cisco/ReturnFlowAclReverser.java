package org.batfish.representation.cisco;

import static org.batfish.datamodel.acl.AclLineMatchExprs.matchDst;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchDstPort;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchSrc;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchSrcPort;
import static org.batfish.datamodel.acl.AclLineMatchExprs.not;

import com.google.common.collect.ImmutableList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.AclLine;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ExprAclLine;
import org.batfish.datamodel.HeaderSpace;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.AclLineMatchExprs;
import org.batfish.datamodel.acl.AndMatchExpr;
import org.batfish.datamodel.acl.DeniedByAcl;
import org.batfish.datamodel.acl.FalseExpr;
import org.batfish.datamodel.acl.GenericAclLineMatchExprVisitor;
import org.batfish.datamodel.acl.MatchDestinationIp;
import org.batfish.datamodel.acl.MatchDestinationPort;
import org.batfish.datamodel.acl.MatchHeaderSpace;
import org.batfish.datamodel.acl.MatchIpProtocol;
import org.batfish.datamodel.acl.MatchSourceIp;
import org.batfish.datamodel.acl.MatchSourcePort;
import org.batfish.datamodel.acl.MatchSrcInterface;
import org.batfish.datamodel.acl.NotMatchExpr;
import org.batfish.datamodel.acl.OrMatchExpr;
import org.batfish.datamodel.acl.OriginatingFromDevice;
import org.batfish.datamodel.acl.PermittedByAcl;
import org.batfish.datamodel.acl.TrueExpr;

/**
 * Converts a match on a flow into the match on the replies to that flow, by swapping sources and
 * destinations. Returns {@code null} for conditions that say nothing about the replies, such as TCP
 * flags or ICMP types.
 */
@ParametersAreNonnullByDefault
final class ReturnFlowAclReverser implements GenericAclLineMatchExprVisitor<AclLineMatchExpr> {

  ReturnFlowAclReverser(Configuration c) {
    _c = c;
    _reversedAcls = new HashMap<>();
  }

  static String computeReversedAclName(String aclName) {
    return String.format("~REVERSED~%s~", aclName);
  }

  @Override
  public @Nullable AclLineMatchExpr visitAndMatchExpr(AndMatchExpr andMatchExpr) {
    return reverseAll(andMatchExpr.getConjuncts()).map(AclLineMatchExprs::and).orElse(null);
  }

  @Override
  public @Nullable AclLineMatchExpr visitDeniedByAcl(DeniedByAcl deniedByAcl) {
    String reversed = reverseAcl(deniedByAcl.getAclName());
    return reversed == null ? null : new DeniedByAcl(reversed);
  }

  @Override
  public AclLineMatchExpr visitFalseExpr(FalseExpr falseExpr) {
    return falseExpr;
  }

  @Override
  public AclLineMatchExpr visitMatchDestinationIp(MatchDestinationIp matchDestinationIp) {
    return matchSrc(matchDestinationIp.getIps());
  }

  @Override
  public AclLineMatchExpr visitMatchDestinationPort(MatchDestinationPort matchDestinationPort) {
    return matchSrcPort(matchDestinationPort.getPorts());
  }

  @Override
  public @Nullable AclLineMatchExpr visitMatchHeaderSpace(MatchHeaderSpace matchHeaderSpace) {
    HeaderSpace hs = matchHeaderSpace.getHeaderspace();
    HeaderSpace reversible =
        HeaderSpace.builder()
            .setSrcIps(hs.getSrcIps())
            .setDstIps(hs.getDstIps())
            .setSrcPorts(hs.getSrcPorts())
            .setDstPorts(hs.getDstPorts())
            .setIpProtocols(hs.getIpProtocols())
            .build();
    if (!hs.equals(reversible)) {
      return null;
    }
    return new MatchHeaderSpace(
        reversible.toBuilder()
            .setSrcIps(hs.getDstIps())
            .setDstIps(hs.getSrcIps())
            .setSrcPorts(hs.getDstPorts())
            .setDstPorts(hs.getSrcPorts())
            .build());
  }

  @Override
  public AclLineMatchExpr visitMatchIpProtocol(MatchIpProtocol matchIpProtocol) {
    return matchIpProtocol;
  }

  @Override
  public AclLineMatchExpr visitMatchSourceIp(MatchSourceIp matchSourceIp) {
    return matchDst(matchSourceIp.getIps());
  }

  @Override
  public AclLineMatchExpr visitMatchSourcePort(MatchSourcePort matchSourcePort) {
    return matchDstPort(matchSourcePort.getPorts());
  }

  @Override
  public @Nullable AclLineMatchExpr visitMatchSrcInterface(MatchSrcInterface matchSrcInterface) {
    return null;
  }

  @Override
  public @Nullable AclLineMatchExpr visitNotMatchExpr(NotMatchExpr notMatchExpr) {
    AclLineMatchExpr operand = visit(notMatchExpr.getOperand());
    return operand == null ? null : not(operand);
  }

  @Override
  public @Nullable AclLineMatchExpr visitOriginatingFromDevice(
      OriginatingFromDevice originatingFromDevice) {
    return null;
  }

  @Override
  public @Nullable AclLineMatchExpr visitOrMatchExpr(OrMatchExpr orMatchExpr) {
    return reverseAll(orMatchExpr.getDisjuncts()).map(AclLineMatchExprs::or).orElse(null);
  }

  @Override
  public @Nullable AclLineMatchExpr visitPermittedByAcl(PermittedByAcl permittedByAcl) {
    String reversed = reverseAcl(permittedByAcl.getAclName());
    return reversed == null ? null : new PermittedByAcl(reversed);
  }

  @Override
  public AclLineMatchExpr visitTrueExpr(TrueExpr trueExpr) {
    return trueExpr;
  }

  private Optional<List<AclLineMatchExpr>> reverseAll(List<AclLineMatchExpr> exprs) {
    List<AclLineMatchExpr> reversed =
        exprs.stream()
            .map(this::visit)
            .filter(Objects::nonNull)
            .collect(ImmutableList.toImmutableList());
    return reversed.size() == exprs.size() ? Optional.of(reversed) : Optional.empty();
  }

  /** Adds the reversed version of the named ACL to the configuration and returns its name. */
  private @Nullable String reverseAcl(String aclName) {
    Optional<String> known = _reversedAcls.get(aclName);
    if (known != null) {
      return known.orElse(null);
    }
    IpAccessList acl = _c.getIpAccessLists().get(aclName);
    List<AclLine> lines =
        acl.getLines().stream()
            .map(this::reverseLine)
            .filter(Objects::nonNull)
            .collect(ImmutableList.toImmutableList());
    String reversedName = null;
    if (lines.size() == acl.getLines().size()) {
      reversedName = computeReversedAclName(aclName);
      IpAccessList.builder().setOwner(_c).setName(reversedName).setLines(lines).build();
    }
    _reversedAcls.put(aclName, Optional.ofNullable(reversedName));
    return reversedName;
  }

  private @Nullable AclLine reverseLine(AclLine line) {
    if (!(line instanceof ExprAclLine exprAclLine)) {
      return null;
    }
    AclLineMatchExpr match = visit(exprAclLine.getMatchCondition());
    return match == null
        ? null
        : ExprAclLine.builder()
            .setAction(exprAclLine.getAction())
            .setMatchCondition(match)
            .setName(exprAclLine.getName())
            .build();
  }

  private final Configuration _c;
  private final Map<String, Optional<String>> _reversedAcls;
}
