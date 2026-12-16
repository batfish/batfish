package org.batfish.representation.palo_alto;

import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.bgp.community.Community;

/**
 * The {@code community} or {@code extended-community} update of a {@link PolicyRule}.
 *
 * <p>This is not a {@link PolicyRuleUpdate}: a rule's community and extended-community updates are
 * converted together, into a single statement that sets the route's communities.
 */
public final class PolicyRuleCommunityUpdate implements Serializable {
  public enum Type {
    APPEND,
    NONE,
    OVERWRITE,
    REMOVE_ALL,
    REMOVE_REGEX
  }

  public static @Nonnull PolicyRuleCommunityUpdate append(List<? extends Community> communities) {
    return new PolicyRuleCommunityUpdate(Type.APPEND, communities, null);
  }

  public static @Nonnull PolicyRuleCommunityUpdate none() {
    return new PolicyRuleCommunityUpdate(Type.NONE, ImmutableList.of(), null);
  }

  public static @Nonnull PolicyRuleCommunityUpdate overwrite(
      List<? extends Community> communities) {
    return new PolicyRuleCommunityUpdate(Type.OVERWRITE, communities, null);
  }

  public static @Nonnull PolicyRuleCommunityUpdate removeAll() {
    return new PolicyRuleCommunityUpdate(Type.REMOVE_ALL, ImmutableList.of(), null);
  }

  public static @Nonnull PolicyRuleCommunityUpdate removeRegex(String regex) {
    return new PolicyRuleCommunityUpdate(Type.REMOVE_REGEX, ImmutableList.of(), regex);
  }

  private PolicyRuleCommunityUpdate(
      Type type, List<? extends Community> communities, @Nullable String regex) {
    _type = type;
    _communities = ImmutableList.copyOf(communities);
    _regex = regex;
  }

  public @Nonnull Type getType() {
    return _type;
  }

  /** The communities appended or written; empty unless the type is APPEND or OVERWRITE. */
  public @Nonnull List<Community> getCommunities() {
    return _communities;
  }

  /**
   * The PAN-OS regex of the communities to remove; {@code null} unless the type is REMOVE_REGEX.
   */
  public @Nullable String getRegex() {
    return _regex;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof PolicyRuleCommunityUpdate)) {
      return false;
    }
    PolicyRuleCommunityUpdate that = (PolicyRuleCommunityUpdate) o;
    return _type == that._type
        && _communities.equals(that._communities)
        && Objects.equals(_regex, that._regex);
  }

  @Override
  public int hashCode() {
    return Objects.hash(_type.ordinal(), _communities, _regex);
  }

  private final @Nonnull Type _type;
  private final @Nonnull List<Community> _communities;
  private final @Nullable String _regex;
}
