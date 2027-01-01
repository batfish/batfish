package org.batfish.vendor.arista.representation;

import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;

/** A line of an {@link ExtcommunityList}, which matches a route that has all of its communities. */
@ParametersAreNonnullByDefault
public final class ExtcommunityListLine implements Serializable {

  public ExtcommunityListLine(LineAction action, Iterable<ExtendedCommunity> communities) {
    _action = action;
    _communities = ImmutableList.copyOf(communities);
  }

  public @Nonnull LineAction getAction() {
    return _action;
  }

  public @Nonnull List<ExtendedCommunity> getCommunities() {
    return _communities;
  }

  private final @Nonnull LineAction _action;
  private final @Nonnull List<ExtendedCommunity> _communities;
}
