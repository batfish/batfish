package org.batfish.representation.cisco_xr;

import javax.annotation.Nullable;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.LongExpr;
import org.batfish.datamodel.routing_policy.statement.SetTag;
import org.batfish.datamodel.routing_policy.statement.Statement;

public class RoutePolicySetTag extends RoutePolicySetStatement {

  private LongExpr _tag;

  public RoutePolicySetTag(LongExpr longExpr) {
    _tag = longExpr;
  }

  public LongExpr getTag() {
    return _tag;
  }

  @Override
  protected @Nullable Statement toSetStatement(
      CiscoXrConfiguration cc, Configuration c, Warnings w) {
    LongExpr tag = cc.resolveLongExpr(_tag);
    return tag == null ? null : new SetTag(tag);
  }
}
