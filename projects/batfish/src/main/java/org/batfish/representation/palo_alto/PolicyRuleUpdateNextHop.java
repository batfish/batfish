package org.batfish.representation.palo_alto;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;

/** A {@link PolicyRuleUpdate} that sets the next hop of a route. */
public final class PolicyRuleUpdateNextHop implements PolicyRuleUpdate {
  private final @Nonnull Ip _nextHop;

  public PolicyRuleUpdateNextHop(Ip nextHop) {
    _nextHop = nextHop;
  }

  @Override
  public <T> T accept(PolicyRuleUpdateVisitior<T> visitor) {
    return visitor.visitPolicyRuleUpdateNextHop(this);
  }

  public @Nonnull Ip getNextHop() {
    return _nextHop;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof PolicyRuleUpdateNextHop)) {
      return false;
    }
    PolicyRuleUpdateNextHop that = (PolicyRuleUpdateNextHop) o;
    return _nextHop.equals(that._nextHop);
  }

  @Override
  public int hashCode() {
    return _nextHop.hashCode();
  }
}
