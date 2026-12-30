package org.batfish.representation.cisco_xr;

import com.google.common.collect.ImmutableList;
import java.util.List;
import javax.annotation.Nullable;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.BooleanExprs;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.batfish.datamodel.routing_policy.statement.Statements;

public abstract class RoutePolicySetStatement extends RoutePolicyStatement {

  @Override
  public final void applyTo(
      List<Statement> statements, CiscoXrConfiguration cc, Configuration c, Warnings w) {
    Statement setStatement = toSetStatement(cc, c, w);
    if (setStatement != null) {
      statements.add(setStatement);
    }
    If ifStatement =
        new If(
            BooleanExprs.CALL_EXPR_CONTEXT,
            ImmutableList.of(Statements.SetLocalDefaultActionAccept.toStaticStatement()),
            ImmutableList.of(Statements.SetDefaultActionAccept.toStaticStatement()));
    statements.add(ifStatement);
  }

  /**
   * Returns the statement that sets the attribute, or {@code null} if the value is a route-policy
   * parameter with nothing bound to it.
   */
  protected abstract @Nullable Statement toSetStatement(
      CiscoXrConfiguration cc, Configuration c, Warnings w);
}
