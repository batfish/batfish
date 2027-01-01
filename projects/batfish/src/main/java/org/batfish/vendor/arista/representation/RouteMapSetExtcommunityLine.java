package org.batfish.vendor.arista.representation;

import com.google.common.collect.ImmutableList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.routing_policy.communities.CommunityIn;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetDifference;
import org.batfish.datamodel.routing_policy.communities.CommunitySetExpr;
import org.batfish.datamodel.routing_policy.communities.CommunitySetUnion;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.LiteralCommunitySet;
import org.batfish.datamodel.routing_policy.communities.RouteTargetExtendedCommunities;
import org.batfish.datamodel.routing_policy.communities.SetCommunities;
import org.batfish.datamodel.routing_policy.communities.SiteOfOriginExtendedCommunities;
import org.batfish.datamodel.routing_policy.statement.Statement;

/** A {@code set extcommunity} line of a route-map that sets route targets or sites of origin. */
@ParametersAreNonnullByDefault
public final class RouteMapSetExtcommunityLine extends RouteMapSetLine {

  public enum Mode {
    /** Replace all route targets and sites of origin. */
    REPLACE,
    ADDITIVE,
    DELETE
  }

  public RouteMapSetExtcommunityLine(Iterable<ExtendedCommunity> communities, Mode mode) {
    _communities = ImmutableList.copyOf(communities);
    _mode = mode;
  }

  @Override
  public void applyTo(
      List<Statement> statements, AristaConfiguration cc, Configuration c, Warnings w) {
    // SetCommunities reads the communities of the original route, so a second one would undo an
    // earlier one. Replace the earlier statement with one built on its expression.
    CommunitySetExpr input = InputCommunities.instance();
    for (int i = statements.size() - 1; i >= 0; i--) {
      if (statements.get(i) instanceof SetCommunities previous) {
        input = previous.getCommunitySetExpr();
        statements.remove(i);
        break;
      }
    }
    statements.add(new SetCommunities(apply(input)));
  }

  private @Nonnull CommunitySetExpr apply(CommunitySetExpr input) {
    CommunitySet communities = CommunitySet.of(_communities);
    return switch (_mode) {
      case ADDITIVE -> CommunitySetUnion.of(input, new LiteralCommunitySet(communities));
      case DELETE ->
          new CommunitySetDifference(input, new CommunityIn(new LiteralCommunitySet(communities)));
      case REPLACE ->
          CommunitySetUnion.of(
              new CommunitySetDifference(
                  new CommunitySetDifference(input, RouteTargetExtendedCommunities.instance()),
                  SiteOfOriginExtendedCommunities.instance()),
              new LiteralCommunitySet(communities));
    };
  }

  public @Nonnull Mode getMode() {
    return _mode;
  }

  public @Nonnull List<ExtendedCommunity> getCommunities() {
    return _communities;
  }

  private final @Nonnull Mode _mode;
  private final @Nonnull List<ExtendedCommunity> _communities;
}
