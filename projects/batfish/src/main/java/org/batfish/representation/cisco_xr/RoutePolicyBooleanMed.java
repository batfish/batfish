package org.batfish.representation.cisco_xr;

import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.BooleanExprs;
import org.batfish.datamodel.routing_policy.expr.IntComparator;
import org.batfish.datamodel.routing_policy.expr.LongExpr;
import org.batfish.datamodel.routing_policy.expr.MatchMetric;

public class RoutePolicyBooleanMed extends RoutePolicyBoolean {

  private IntComparator _cmp;

  private final LongExpr _expr;

  public RoutePolicyBooleanMed(IntComparator cmp, LongExpr expr) {
    _cmp = cmp;
    _expr = expr;
  }

  public LongExpr getValue() {
    return _expr;
  }

  @Override
  public BooleanExpr toBooleanExpr(CiscoXrConfiguration cc, Configuration c, Warnings w) {
    LongExpr expr = cc.resolveLongExpr(_expr);
    return expr == null ? BooleanExprs.FALSE : new MatchMetric(_cmp, expr);
  }
}
