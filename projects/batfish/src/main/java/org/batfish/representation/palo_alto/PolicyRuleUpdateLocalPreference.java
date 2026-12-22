package org.batfish.representation.palo_alto;

import javax.annotation.Nullable;

/** A {@link PolicyRuleUpdate} that sets the local preference of a route. */
public final class PolicyRuleUpdateLocalPreference implements PolicyRuleUpdate {
  private final long _localPreference;

  public PolicyRuleUpdateLocalPreference(long localPreference) {
    _localPreference = localPreference;
  }

  @Override
  public <T> T accept(PolicyRuleUpdateVisitior<T> visitor) {
    return visitor.visitPolicyRuleUpdateLocalPreference(this);
  }

  public long getLocalPreference() {
    return _localPreference;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof PolicyRuleUpdateLocalPreference)) {
      return false;
    }
    PolicyRuleUpdateLocalPreference that = (PolicyRuleUpdateLocalPreference) o;
    return _localPreference == that._localPreference;
  }

  @Override
  public int hashCode() {
    return Long.hashCode(_localPreference);
  }
}
