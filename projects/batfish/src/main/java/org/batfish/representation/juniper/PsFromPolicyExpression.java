package org.batfish.representation.juniper;

import com.google.common.collect.ImmutableList;
import java.util.List;
import javax.annotation.Nonnull;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.BooleanExprs;
import org.batfish.datamodel.routing_policy.expr.ConjunctionChain;
import org.batfish.datamodel.routing_policy.expr.DisjunctionChain;

/**
 * A policy expression, {@code (A && B)} or {@code (A || B)}, whose operands are policy-statement
 * names. An operand may itself name the synthetic policy statement of a nested expression.
 */
public final class PsFromPolicyExpression extends PsFrom {

  public enum Operator {
    AND,
    OR
  }

  private final @Nonnull Operator _operator;
  private final @Nonnull List<String> _operands;

  public PsFromPolicyExpression(Operator operator, List<String> operands) {
    _operator = operator;
    _operands = ImmutableList.copyOf(operands);
  }

  public @Nonnull Operator getOperator() {
    return _operator;
  }

  public @Nonnull List<String> getOperands() {
    return _operands;
  }

  @Override
  public BooleanExpr toBooleanExpr(JuniperConfiguration jc, Configuration c, Warnings warnings) {
    ImmutableList.Builder<BooleanExpr> operands = ImmutableList.builder();
    for (String operand : _operands) {
      if (jc.getMasterLogicalSystem().getPolicyStatements().containsKey(operand)) {
        operands.add(jc.toPolicyCall(operand));
      } else {
        warnings.redFlag("Reference to undefined policy in policy expression: \"" + operand + "\"");
        operands.add(BooleanExprs.FALSE);
      }
    }
    return _operator == Operator.AND
        ? new ConjunctionChain(operands.build())
        : new DisjunctionChain(operands.build());
  }
}
