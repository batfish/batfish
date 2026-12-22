package org.batfish.representation.palo_alto;

import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** A {@link PolicyRuleMatch} that matches the AS path against a regular expression. */
public final class PolicyRuleMatchAsPathRegex implements PolicyRuleMatch {

  private final @Nonnull String _regex;

  public PolicyRuleMatchAsPathRegex(String regex) {
    _regex = regex;
  }

  @Override
  public <T> T accept(PolicyRuleMatchVisitor<T> visitor) {
    return visitor.visitPolicyRuleMatchAsPathRegex(this);
  }

  /** The regular expression as configured, in PAN-OS syntax. */
  public @Nonnull String getRegex() {
    return _regex;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof PolicyRuleMatchAsPathRegex)) {
      return false;
    }
    PolicyRuleMatchAsPathRegex that = (PolicyRuleMatchAsPathRegex) o;
    return _regex.equals(that._regex);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(_regex);
  }
}
