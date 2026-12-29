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
import org.batfish.datamodel.routing_policy.expr.FirstMatchChain;
import org.batfish.datamodel.routing_policy.expr.Not;

/**
 * A policy expression, {@code (A && B)}, {@code (A || B)}, or {@code ! A}, whose operands are
 * policy-statement names. An operand may itself name the synthetic policy statement of a nested
 * expression.
 */
public final class PsFromPolicyExpression extends PsFrom {

  public enum Operator {
    AND,
    NOT,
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
      // An undefined operand is already reported as an undefined reference; it evaluates to false.
      operands.add(
          jc.getMasterLogicalSystem().getPolicyStatements().containsKey(operand)
              ? jc.toPolicyCall(operand)
              : BooleanExprs.FALSE);
    }
    return switch (_operator) {
      case AND -> new ConjunctionChain(operands.build());
      // NOT has one operand. An operand that falls through takes the default policy's result,
      // which FirstMatchChain supplies, before it is negated.
      case NOT -> new Not(new FirstMatchChain(operands.build()));
      case OR -> new DisjunctionChain(operands.build());
    };
  }
}
