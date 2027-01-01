package org.batfish.vendor.arista.representation;

import java.io.Serializable;
import java.util.List;
import java.util.function.UnaryOperator;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.communities.CommunitySetExpr;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.SetCommunities;
import org.batfish.datamodel.routing_policy.statement.Statement;

public abstract class RouteMapSetLine implements Serializable {

  public abstract void applyTo(
      List<Statement> statements, AristaConfiguration cc, Configuration c, Warnings w);

  /**
   * Adds a statement that sets the communities to {@code update} applied to those that the earlier
   * statements set.
   */
  static void updateCommunities(
      List<Statement> statements, UnaryOperator<CommunitySetExpr> update) {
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
    statements.add(new SetCommunities(update.apply(input)));
  }
}
