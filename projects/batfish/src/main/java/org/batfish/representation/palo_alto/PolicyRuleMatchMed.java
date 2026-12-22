package org.batfish.representation.palo_alto;

import javax.annotation.Nullable;

/** A {@link PolicyRuleMatch} that matches routes with a given MED. */
public final class PolicyRuleMatchMed implements PolicyRuleMatch {
  private final long _med;

  public PolicyRuleMatchMed(long med) {
    _med = med;
  }

  @Override
  public <T> T accept(PolicyRuleMatchVisitor<T> visitor) {
    return visitor.visitPolicyRuleMatchMed(this);
  }

  public long getMed() {
    return _med;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof PolicyRuleMatchMed)) {
      return false;
    }
    return _med == ((PolicyRuleMatchMed) o)._med;
  }

  @Override
  public int hashCode() {
    return Long.hashCode(_med);
  }
}
