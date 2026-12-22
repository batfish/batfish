package org.batfish.vendor.arista.representation;

import static org.batfish.datamodel.routing_policy.expr.IntComparator.GE;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.Range;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.routing_policy.as_path.AsSetsMatchingRanges;
import org.batfish.datamodel.routing_policy.as_path.HasAsPathLength;
import org.batfish.datamodel.routing_policy.as_path.InputAsPath;
import org.batfish.datamodel.routing_policy.as_path.MatchAsPath;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.IntComparison;
import org.batfish.datamodel.routing_policy.expr.LiteralInt;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.expr.Not;
import org.batfish.vendor.arista.representation.eos.AristaBgpProcess;

/**
 * EOS {@code match as <number>}: matches when the BGP peer the route was learned from is in that
 * AS, i.e. the remote AS of the session the route arrived on (the local AS for iBGP). Locally
 * originated routes match the local AS of the session being evaluated. EOS does not read the AS
 * path, and the AS of the peer the route is sent to does not matter (verified on cEOS 4.37.1F).
 *
 * <p>This conversion approximates the learned-from peer's AS with the first AS of the path, and the
 * local AS with the {@code router bgp} ASN. See the shortcuts below for where that differs.
 */
public class RouteMapMatchAsLine extends RouteMapMatchLine {

  private final long _asn;

  public RouteMapMatchAsLine(long asn) {
    _asn = asn;
  }

  public long getAsn() {
    return _asn;
  }

  @Override
  public BooleanExpr toBooleanExpr(Configuration c, AristaConfiguration cc, Warnings w) {
    // An eBGP-learned route has protocol BGP and a path starting with the sending peer's AS, both
    // as received (import) and in the BGP RIB (export). Local BGP routes have an empty path.
    // shortcut: uses the first AS of the path as the learned-from peer's AS. Wrong after an inbound
    // `set as-path`, or for a peer that does not prepend its AS with `no enforce-first-as`; fix by
    // matching the session's remote AS (needs a new BooleanExpr).
    MatchProtocol ebgp = new MatchProtocol(RoutingProtocol.BGP);
    AristaBgpProcess bgp = cc.getAristaBgp();
    // shortcut: uses the `router bgp` ASN as the local AS. On EOS, local routes match the session's
    // local AS (neighbor/VRF `local-as`, confederation ID toward external peers), and `match as`
    // never matches in `redistribute`/`network` route-maps, where this matches non-BGP routes.
    if (bgp == null || bgp.getAsn() != _asn) {
      return new Conjunction(
          ImmutableList.of(
              ebgp,
              MatchAsPath.of(
                  InputAsPath.instance(),
                  AsSetsMatchingRanges.of(false, true, ImmutableList.of(Range.singleton(_asn))))));
    }
    // The local AS: any route not learned over eBGP (iBGP-learned or locally originated).
    return new Not(
        new Conjunction(
            ImmutableList.of(
                ebgp,
                MatchAsPath.of(
                    InputAsPath.instance(),
                    HasAsPathLength.of(new IntComparison(GE, new LiteralInt(1)))))));
  }
}
