package org.batfish.representation.cisco;

import com.google.common.collect.ImmutableList;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.IntComparator;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.MatchMetric;

/** {@code match metric <metric> [+- <deviation>]} */
public final class RouteMapMatchMetricLine extends RouteMapMatchLine {

  private final long _metric;
  private final long _deviation;

  public RouteMapMatchMetricLine(long metric, long deviation) {
    _metric = metric;
    _deviation = deviation;
  }

  @Override
  public BooleanExpr toBooleanExpr(Configuration c, CiscoConfiguration cc, Warnings w) {
    if (_deviation == 0) {
      return new MatchMetric(IntComparator.EQ, new LiteralLong(_metric));
    }
    return new Conjunction(
        ImmutableList.of(
            new MatchMetric(IntComparator.GE, new LiteralLong(Math.max(0, _metric - _deviation))),
            new MatchMetric(IntComparator.LE, new LiteralLong(_metric + _deviation))));
  }

  @Override
  public <T> T accept(RouteMapMatchLineVisitor<T> visitor) {
    return visitor.visitRouteMapMatchMetricLine(this);
  }
}
