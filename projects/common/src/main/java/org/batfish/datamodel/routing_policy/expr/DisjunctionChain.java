package org.batfish.datamodel.routing_policy.expr;

import static com.google.common.base.MoreObjects.firstNonNull;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.datamodel.routing_policy.Environment;
import org.batfish.datamodel.routing_policy.Result;
import org.batfish.datamodel.routing_policy.RoutingPolicy;

/**
 * Juniper policy-expression disjunction, {@code (A || B)}. Evaluates subroutines in order and stops
 * at the first one that exits, returns true, or falls through, returning its result. Otherwise
 * returns the last subroutine's result.
 *
 * @see ConjunctionChain
 */
@ParametersAreNonnullByDefault
public final class DisjunctionChain extends BooleanExpr {

  private static final String PROP_SUBROUTINES = "subroutines";

  private final @Nonnull List<BooleanExpr> _subroutines;

  @JsonCreator
  private static DisjunctionChain create(
      @JsonProperty(PROP_SUBROUTINES) @Nullable List<BooleanExpr> subroutines) {
    return new DisjunctionChain(firstNonNull(subroutines, ImmutableList.of()));
  }

  public DisjunctionChain(List<BooleanExpr> subroutines) {
    _subroutines = ImmutableList.copyOf(subroutines);
  }

  @Override
  public <T, U> T accept(BooleanExprVisitor<T, U> visitor, U arg) {
    return visitor.visitDisjunctionChain(this, arg);
  }

  @Override
  public Set<String> collectSources(
      Set<String> parentSources, Map<String, RoutingPolicy> routingPolicies, Warnings w) {
    ImmutableSet.Builder<String> childSources = ImmutableSet.builder();
    for (BooleanExpr conjunct : _subroutines) {
      childSources.addAll(conjunct.collectSources(parentSources, routingPolicies, w));
    }
    return childSources.build();
  }

  @Override
  public Result evaluate(Environment environment) {
    Result result = new Result(false);
    for (BooleanExpr subroutine : _subroutines) {
      result = subroutine.evaluate(environment);
      if (result.getExit()) {
        // Reached an exit/terminal action. Return regardless of boolean value
        return result;
      } else if (result.getFallThrough() || result.getBooleanValue()) {
        // The subroutine accepted the route or fell through, short-circuit here
        return result.toBuilder().setReturn(false).build();
      }
    }
    return result.toBuilder().setReturn(false).build();
  }

  @JsonProperty(PROP_SUBROUTINES)
  public @Nonnull List<BooleanExpr> getSubroutines() {
    return _subroutines;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof DisjunctionChain)) {
      return false;
    }
    DisjunctionChain that = (DisjunctionChain) o;
    return Objects.equals(_subroutines, that._subroutines);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(_subroutines);
  }

  @Override
  public String toString() {
    return MoreObjects.toStringHelper(this).add("subroutines", _subroutines).toString();
  }
}
