package org.batfish.representation.palo_alto;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** A {@link PolicyRuleUpdate} that removes ASNs from the AS path ({@code as-path remove}). */
public final class PolicyRuleUpdateAsPathRemove implements PolicyRuleUpdate {

  public static @Nonnull PolicyRuleUpdateAsPathRemove instance() {
    return INSTANCE;
  }

  @Override
  public <T> T accept(PolicyRuleUpdateVisitior<T> visitor) {
    return visitor.visitPolicyRuleUpdateAsPathRemove(this);
  }

  @Override
  public boolean equals(@Nullable Object o) {
    return o instanceof PolicyRuleUpdateAsPathRemove;
  }

  @Override
  public int hashCode() {
    return PolicyRuleUpdateAsPathRemove.class.hashCode();
  }

  private static final PolicyRuleUpdateAsPathRemove INSTANCE = new PolicyRuleUpdateAsPathRemove();

  private PolicyRuleUpdateAsPathRemove() {}
}
