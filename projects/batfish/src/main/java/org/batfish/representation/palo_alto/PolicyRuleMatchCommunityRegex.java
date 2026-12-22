package org.batfish.representation.palo_alto;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * A {@link PolicyRuleMatch} that matches routes with a community that matches a regular expression.
 */
public final class PolicyRuleMatchCommunityRegex implements PolicyRuleMatch {
  private final @Nonnull String _regex;

  public PolicyRuleMatchCommunityRegex(String regex) {
    _regex = regex;
  }

  @Override
  public <T> T accept(PolicyRuleMatchVisitor<T> visitor) {
    return visitor.visitPolicyRuleMatchCommunityRegex(this);
  }

  /** The PAN-OS regular expression, as configured. */
  public @Nonnull String getRegex() {
    return _regex;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof PolicyRuleMatchCommunityRegex)) {
      return false;
    }
    return _regex.equals(((PolicyRuleMatchCommunityRegex) o)._regex);
  }

  @Override
  public int hashCode() {
    return _regex.hashCode();
  }
}
