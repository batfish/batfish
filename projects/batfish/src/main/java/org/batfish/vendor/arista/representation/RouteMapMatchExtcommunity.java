package org.batfish.vendor.arista.representation;

import static org.batfish.vendor.arista.representation.AristaConversions.toCommunitySetMatchExpr;

import com.google.common.collect.ImmutableList;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.MatchCommunities;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.Disjunction;

/**
 * A route-map {@code match extcommunity} line, which matches when at least one of the named lists
 * permits the route's communities.
 */
@ParametersAreNonnullByDefault
public final class RouteMapMatchExtcommunity extends RouteMapMatchLine {

  public RouteMapMatchExtcommunity(Set<String> listNames) {
    _listNames = listNames;
  }

  public @Nonnull Set<String> getListNames() {
    return _listNames;
  }

  @Override
  public BooleanExpr toBooleanExpr(Configuration c, AristaConfiguration cc, Warnings w) {
    // The lists are inlined because their names are distinct from those of community-lists.
    return new Disjunction(
        _listNames.stream()
            .map(cc.getExtcommunityLists()::get)
            .filter(list -> list != null)
            .map(list ->
                new MatchCommunities(InputCommunities.instance(), toCommunitySetMatchExpr(list)))
            .collect(ImmutableList.toImmutableList()));
  }

  private final @Nonnull Set<String> _listNames;
}
