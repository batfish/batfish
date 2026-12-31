package org.batfish.representation.cisco_xr;

import static org.batfish.representation.cisco_xr.CiscoXrConversions.convertMatchesAnyToCommunitySetMatchExpr;

import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchExprReference;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.MatchCommunities;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.BooleanExprs;

/**
 * A {@link RoutePolicyBoolean} that matches a route whose standard community attribute is matched
 * by any element of a given {@link XrCommunitySetExpr}.
 */
@ParametersAreNonnullByDefault
public final class XrRoutePolicyBooleanCommunityMatchesAny extends RoutePolicyBoolean {

  public XrRoutePolicyBooleanCommunityMatchesAny(XrCommunitySetExpr expr) {
    _expr = expr;
  }

  public @Nonnull XrCommunitySetExpr getExpr() {
    return _expr;
  }

  @Override
  public @Nonnull BooleanExpr toBooleanExpr(CiscoXrConfiguration cc, Configuration c, Warnings w) {
    return cc.resolveCommunitySetExpr(
            _expr, CiscoXrStructureUsage.ROUTE_POLICY_COMMUNITY_MATCHES_ANY)
        .flatMap(expr -> expr.accept(MatchesAnyCommunitySetExprToCommunitySetMatchExpr.INSTANCE, c))
        .<BooleanExpr>map(matchExpr -> new MatchCommunities(InputCommunities.instance(), matchExpr))
        .orElse(BooleanExprs.FALSE);
  }

  private static class MatchesAnyCommunitySetExprToCommunitySetMatchExpr
      implements XrCommunitySetExprVisitor<Optional<CommunitySetMatchExpr>, Configuration> {
    private static final MatchesAnyCommunitySetExprToCommunitySetMatchExpr INSTANCE =
        new MatchesAnyCommunitySetExprToCommunitySetMatchExpr();

    @Override
    public Optional<CommunitySetMatchExpr> visitCommunitySetParameterReference(
        XrCommunitySetParameterReference xrCommunitySetParameterReference) {
      // Bound by CiscoXrConfiguration#resolveCommunitySetExpr before conversion.
      return Optional.empty();
    }

    @Override
    public Optional<CommunitySetMatchExpr> visitCommunitySetReference(
        XrCommunitySetReference communitySetReference, Configuration arg) {
      // return reference to computed match-any CommunitySetMatchExpr if it exists, else empty
      // Optional.
      return Optional.of(communitySetReference.getName())
          .map(CiscoXrConfiguration::computeCommunitySetMatchAnyName)
          .filter(arg.getCommunitySetMatchExprs()::containsKey)
          .map(CommunitySetMatchExprReference::new);
    }

    @Override
    public Optional<CommunitySetMatchExpr> visitInlineCommunitySet(
        XrInlineCommunitySet inlineCommunitySet, Configuration arg) {
      return Optional.of(
          convertMatchesAnyToCommunitySetMatchExpr(inlineCommunitySet.getCommunitySet(), arg));
    }
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof XrRoutePolicyBooleanCommunityMatchesAny that)) {
      return false;
    }
    return _expr.equals(that._expr);
  }

  @Override
  public int hashCode() {
    return _expr.hashCode();
  }

  private final @Nonnull XrCommunitySetExpr _expr;
}
