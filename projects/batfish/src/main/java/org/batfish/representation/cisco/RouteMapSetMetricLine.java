package org.batfish.representation.cisco;

import java.util.List;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.DecrementMetric;
import org.batfish.datamodel.routing_policy.expr.IncrementMetric;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.LongExpr;
import org.batfish.datamodel.routing_policy.statement.SetMetric;
import org.batfish.datamodel.routing_policy.statement.Statement;

public class RouteMapSetMetricLine extends RouteMapSetLine {

  private LongExpr _metric;

  public RouteMapSetMetricLine(LongExpr metric) {
    _metric = metric;
  }

  @Override
  public void applyTo(
      List<Statement> statements, CiscoConfiguration cc, Configuration c, Warnings w) {
    statements.add(new SetMetric(_metric));
  }

  /**
   * Returns the line that applies when the route-map is used to redistribute into BGP: IOS ignores
   * the sign of {@code set metric +N} and {@code set metric -N} there, and sets the metric to N.
   */
  RouteMapSetMetricLine toBgpRedistributionLine() {
    if (_metric instanceof IncrementMetric) {
      return new RouteMapSetMetricLine(new LiteralLong(((IncrementMetric) _metric).getAddend()));
    } else if (_metric instanceof DecrementMetric) {
      return new RouteMapSetMetricLine(
          new LiteralLong(((DecrementMetric) _metric).getSubtrahend()));
    }
    return this;
  }

  public LongExpr getMetric() {
    return _metric;
  }
}
