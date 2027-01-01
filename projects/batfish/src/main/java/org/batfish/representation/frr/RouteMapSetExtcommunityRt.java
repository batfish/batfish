package org.batfish.representation.frr;

import com.google.common.collect.ImmutableList;
import java.util.List;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetUnion;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.LiteralCommunitySet;
import org.batfish.datamodel.routing_policy.communities.SetCommunities;
import org.batfish.datamodel.routing_policy.statement.Statement;

/** A route-map {@code set extcommunity rt} line, which adds route targets to the route. */
public class RouteMapSetExtcommunityRt implements RouteMapSet {

  private final @Nonnull List<ExtendedCommunity> _communities;

  public RouteMapSetExtcommunityRt(Iterable<ExtendedCommunity> communities) {
    _communities = ImmutableList.copyOf(communities);
  }

  @Override
  public @Nonnull Stream<Statement> toStatements(Configuration c, FrrConfiguration vc, Warnings w) {
    // FRR keeps the extended communities the route already has, including its route targets.
    return Stream.of(
        new SetCommunities(
            CommunitySetUnion.of(
                InputCommunities.instance(),
                new LiteralCommunitySet(CommunitySet.of(_communities)))));
  }

  public @Nonnull List<ExtendedCommunity> getCommunities() {
    return _communities;
  }
}
