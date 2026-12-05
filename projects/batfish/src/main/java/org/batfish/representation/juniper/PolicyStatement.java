package org.batfish.representation.juniper;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;

public final class PolicyStatement implements Serializable {

  private final PsTerm _defaultTerm;

  private final String _name;

  private final Map<String, PsTerm> _terms;

  private @Nullable PsFromPolicyExpression _expression;

  public PolicyStatement(String name) {
    _name = name;
    String defaultTermName = "__" + _name + "__DEFAULT_TERM__";
    _defaultTerm = new PsTerm(defaultTermName);
    _terms = new LinkedHashMap<>();
  }

  public PsTerm getDefaultTerm() {
    return _defaultTerm;
  }

  public String getName() {
    return _name;
  }

  public Map<String, PsTerm> getTerms() {
    return _terms;
  }

  /**
   * The policy expression this synthetic policy statement represents, or {@code null} for a
   * configured policy statement.
   */
  public @Nullable PsFromPolicyExpression getExpression() {
    return _expression;
  }

  public void setExpression(@Nullable PsFromPolicyExpression expression) {
    _expression = expression;
  }
}
