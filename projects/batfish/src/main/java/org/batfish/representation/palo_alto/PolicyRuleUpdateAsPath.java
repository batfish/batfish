package org.batfish.representation.palo_alto;

import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * A {@link PolicyRuleUpdate} that changes the AS path of a route: leaves it alone, removes the AS
 * numbers matched by the rule, prepends the local AS a number of times, or both.
 */
public final class PolicyRuleUpdateAsPath implements PolicyRuleUpdate {
  public enum Type {
    NONE,
    PREPEND,
    REMOVE,
    REMOVE_AND_PREPEND
  }

  public static @Nonnull PolicyRuleUpdateAsPath none() {
    return new PolicyRuleUpdateAsPath(Type.NONE, 0);
  }

  public static @Nonnull PolicyRuleUpdateAsPath prepend(int count) {
    return new PolicyRuleUpdateAsPath(Type.PREPEND, count);
  }

  public static @Nonnull PolicyRuleUpdateAsPath remove() {
    return new PolicyRuleUpdateAsPath(Type.REMOVE, 0);
  }

  public static @Nonnull PolicyRuleUpdateAsPath removeAndPrepend(int count) {
    return new PolicyRuleUpdateAsPath(Type.REMOVE_AND_PREPEND, count);
  }

  private PolicyRuleUpdateAsPath(Type type, int prependCount) {
    _type = type;
    _prependCount = prependCount;
  }

  @Override
  public <T> T accept(PolicyRuleUpdateVisitior<T> visitor) {
    return visitor.visitPolicyRuleUpdateAsPath(this);
  }

  public @Nonnull Type getType() {
    return _type;
  }

  /** Number of times the local AS is prepended; zero unless the type prepends. */
  public int getPrependCount() {
    return _prependCount;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof PolicyRuleUpdateAsPath)) {
      return false;
    }
    PolicyRuleUpdateAsPath that = (PolicyRuleUpdateAsPath) o;
    return _type == that._type && _prependCount == that._prependCount;
  }

  @Override
  public int hashCode() {
    return Objects.hash(_type.ordinal(), _prependCount);
  }

  private final @Nonnull Type _type;
  private final int _prependCount;
}
