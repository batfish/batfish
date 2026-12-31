package org.batfish.vendor.arista.representation;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.Range;
import javax.annotation.Nonnull;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.routing_policy.Environment.Direction;
import org.batfish.datamodel.routing_policy.as_path.AsSetsMatchingRanges;
import org.batfish.datamodel.routing_policy.as_path.InputAsPath;
import org.batfish.datamodel.routing_policy.as_path.MatchAsPath;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.BooleanExprs;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.Disjunction;
import org.batfish.datamodel.routing_policy.expr.MatchSourceProtocol;
import org.batfish.datamodel.routing_policy.expr.Not;

/**
 * A route-map {@code match as <asn>} line.
 *
 * <p>On import, it matches the remote AS of the session. On export, it matches the AS of the
 * neighbor an eBGP route was learned from, the {@code router bgp} AS for an iBGP-learned route, and
 * the local AS of the session for a locally-originated route, which is the confederation identifier
 * toward a neighbor outside the confederation. It never matches in {@code network} or {@code
 * redistribute} route-maps.
 */
public class RouteMapMatchAsLine extends RouteMapMatchLine {

  private final long _asn;

  public RouteMapMatchAsLine(long asn) {
    _asn = asn;
  }

  public long getAsn() {
    return _asn;
  }

  /** The match outside of a BGP neighbor's route-map, where {@code match as} never matches. */
  @Override
  public BooleanExpr toBooleanExpr(Configuration c, AristaConfiguration cc, Warnings w) {
    return BooleanExprs.FALSE;
  }

  /** The match in the route-map of a BGP neighbor. */
  @Nonnull
  BooleanExpr toBooleanExpr(MatchAsSession session) {
    if (session.direction() == Direction.IN) {
      if (!session.remoteAsns().contains(_asn)) {
        return BooleanExprs.FALSE;
      }
      // A dynamic neighbor accepts many remote ASes, so use the AS path to tell them apart.
      return session.remoteAsns().isSingleton() ? BooleanExprs.TRUE : pathStartsWithAsn();
    }
    MatchSourceProtocol ebgpLearned = new MatchSourceProtocol(RoutingProtocol.BGP);
    MatchSourceProtocol ibgpLearned = new MatchSourceProtocol(RoutingProtocol.IBGP);
    MatchSourceProtocol learned =
        new MatchSourceProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP);
    return new Disjunction(
        // BGP routes do not record the AS of the neighbor they were learned from.
        // https://github.com/batfish/batfish/issues/10640
        new Conjunction(ImmutableList.of(ebgpLearned, pathStartsWithAsn())),
        new Conjunction(ImmutableList.of(ibgpLearned, constant(_asn == session.routerAs()))),
        new Conjunction(ImmutableList.of(new Not(learned), constant(_asn == session.localAs()))));
  }

  private static @Nonnull BooleanExpr constant(boolean value) {
    return value ? BooleanExprs.TRUE : BooleanExprs.FALSE;
  }

  private @Nonnull BooleanExpr pathStartsWithAsn() {
    return MatchAsPath.of(
        InputAsPath.instance(),
        AsSetsMatchingRanges.of(false, true, ImmutableList.of(Range.singleton(_asn))));
  }
}
