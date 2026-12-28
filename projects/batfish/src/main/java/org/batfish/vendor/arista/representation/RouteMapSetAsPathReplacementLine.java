package org.batfish.vendor.arista.representation;

import static org.batfish.datamodel.routing_policy.statement.ReplaceAsesInAsSequence.anyAs;
import static org.batfish.datamodel.routing_policy.statement.ReplaceAsesInAsSequence.localAsOrConfedIfNeighborNotInConfed;

import com.google.common.collect.ImmutableList;
import java.util.List;
import javax.annotation.Nonnull;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.AsExpr;
import org.batfish.datamodel.routing_policy.expr.AutoAs;
import org.batfish.datamodel.routing_policy.expr.LiteralAsList;
import org.batfish.datamodel.routing_policy.expr.LocalAs;
import org.batfish.datamodel.routing_policy.expr.MatchBgpSessionType;
import org.batfish.datamodel.routing_policy.expr.MatchBgpSessionType.Type;
import org.batfish.datamodel.routing_policy.statement.ExcludeAsPath;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.PrependAsPath;
import org.batfish.datamodel.routing_policy.statement.ReplaceAsesInAsSequence;
import org.batfish.datamodel.routing_policy.statement.Statement;

/**
 * {@code set as-path match all replacement}: replaces the whole AS path with the given list, which
 * is empty for {@code none}. {@code auto} is the neighbor's AS inbound and the session's local AS
 * outbound.
 */
public final class RouteMapSetAsPathReplacementLine extends RouteMapSetLine {

  public RouteMapSetAsPathReplacementLine(List<AsExpr> asList) {
    _asList = ImmutableList.copyOf(asList);
  }

  @Override
  public void applyTo(
      List<Statement> statements, AristaConfiguration cc, Configuration c, Warnings w) {
    // Empty the AS path by making every AS the local AS and then removing the local AS. This needs
    // a BGP session. Without one (e.g., redistribution), the AS path is already empty.
    ImmutableList.Builder<Statement> inSession =
        ImmutableList.<Statement>builder()
            .add(new ReplaceAsesInAsSequence(anyAs(), localAsOrConfedIfNeighborNotInConfed()))
            .add(new ExcludeAsPath(new LiteralAsList(ImmutableList.of(LocalAs.instance()))));
    PrependAsPath prepend = new PrependAsPath(new LiteralAsList(_asList));
    // auto can only be evaluated in a BGP session.
    boolean needsSession = _asList.contains(AutoAs.instance());
    if (needsSession) {
      inSession.add(prepend);
    }
    statements.add(new If(new MatchBgpSessionType(Type.EBGP, Type.IBGP), inSession.build()));
    if (!needsSession && !_asList.isEmpty()) {
      statements.add(prepend);
    }
  }

  public @Nonnull List<AsExpr> getAsList() {
    return _asList;
  }

  private final @Nonnull List<AsExpr> _asList;
}
