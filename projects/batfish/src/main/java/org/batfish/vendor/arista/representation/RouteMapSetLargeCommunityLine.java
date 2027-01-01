package org.batfish.vendor.arista.representation;

import com.google.common.collect.ImmutableList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.bgp.community.LargeCommunity;
import org.batfish.datamodel.routing_policy.communities.AllLargeCommunities;
import org.batfish.datamodel.routing_policy.communities.CommunityIn;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetDifference;
import org.batfish.datamodel.routing_policy.communities.CommunitySetExpr;
import org.batfish.datamodel.routing_policy.communities.CommunitySetUnion;
import org.batfish.datamodel.routing_policy.communities.LiteralCommunitySet;
import org.batfish.datamodel.routing_policy.statement.Statement;

/** A {@code set large-community} line of a route-map. */
@ParametersAreNonnullByDefault
public final class RouteMapSetLargeCommunityLine extends RouteMapSetLine {

  public enum Mode {
    /** Replace all large communities. */
    REPLACE,
    ADDITIVE,
    DELETE
  }

  public RouteMapSetLargeCommunityLine(Iterable<LargeCommunity> communities, Mode mode) {
    _communities = ImmutableList.copyOf(communities);
    _mode = mode;
  }

  @Override
  public void applyTo(
      List<Statement> statements, AristaConfiguration cc, Configuration c, Warnings w) {
    updateCommunities(statements, this::apply);
  }

  private @Nonnull CommunitySetExpr apply(CommunitySetExpr input) {
    CommunitySet communities = CommunitySet.of(_communities);
    return switch (_mode) {
      case ADDITIVE -> CommunitySetUnion.of(input, new LiteralCommunitySet(communities));
      case DELETE ->
          new CommunitySetDifference(input, new CommunityIn(new LiteralCommunitySet(communities)));
      case REPLACE ->
          CommunitySetUnion.of(
              new CommunitySetDifference(input, AllLargeCommunities.instance()),
              new LiteralCommunitySet(communities));
    };
  }

  public @Nonnull Mode getMode() {
    return _mode;
  }

  public @Nonnull List<LargeCommunity> getCommunities() {
    return _communities;
  }

  private final @Nonnull Mode _mode;
  private final @Nonnull List<LargeCommunity> _communities;
}
