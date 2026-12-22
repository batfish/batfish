package org.batfish.representation.palo_alto;

import com.google.common.collect.ImmutableSet;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Prefix;

/** A {@link PolicyRuleMatch} that matches routes whose next hop is in one of a set of prefixes. */
public final class PolicyRuleMatchNextHop implements PolicyRuleMatch {
  private final @Nonnull Set<Prefix> _nextHops;

  public PolicyRuleMatchNextHop(Set<Prefix> nextHops) {
    _nextHops = ImmutableSet.copyOf(nextHops);
  }

  @Override
  public <T> T accept(PolicyRuleMatchVisitor<T> visitor) {
    return visitor.visitPolicyRuleMatchNextHop(this);
  }

  public @Nonnull Set<Prefix> getNextHops() {
    return _nextHops;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof PolicyRuleMatchNextHop)) {
      return false;
    }
    return _nextHops.equals(((PolicyRuleMatchNextHop) o)._nextHops);
  }

  @Override
  public int hashCode() {
    return _nextHops.hashCode();
  }
}
