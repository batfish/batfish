package org.batfish.representation.cisco;

import static com.google.common.base.Preconditions.checkArgument;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import java.util.Collection;
import java.util.Set;
import javax.annotation.Nonnull;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchExprReference;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.MatchCommunities;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.Disjunction;

/** Implementation of route-map match extcommunity. */
public final class RouteMapMatchExtcommunityLine extends RouteMapMatchLine {

  private final @Nonnull Set<String> _lists;

  public RouteMapMatchExtcommunityLine(@Nonnull Collection<String> lists) {
    checkArgument(!lists.isEmpty(), "At least one list required");
    _lists = ImmutableSet.copyOf(lists);
  }

  @Override
  public BooleanExpr toBooleanExpr(Configuration c, CiscoConfiguration cc, Warnings w) {
    // Undefined lists and expanded lists (not yet supported) never match.
    return new Disjunction(
        _lists.stream()
            .map(CiscoConfiguration::computeExtcommunityListName)
            .filter(c.getCommunitySetMatchExprs()::containsKey)
            .map(name ->
                new MatchCommunities(
                    InputCommunities.instance(), new CommunitySetMatchExprReference(name)))
            .collect(ImmutableList.toImmutableList()));
  }

  @Override
  public <T> T accept(RouteMapMatchLineVisitor<T> visitor) {
    return visitor.visitRouteMapMatchExtcommunityLine(this);
  }
}
