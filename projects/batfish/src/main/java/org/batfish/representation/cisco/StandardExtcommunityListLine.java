package org.batfish.representation.cisco;

import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.List;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;

/**
 * A line of a standard {@code ip extcommunity-list}. The line matches a route that has all of the
 * line's communities.
 */
public final class StandardExtcommunityListLine implements Serializable {

  private final LineAction _action;
  private final List<ExtendedCommunity> _communities;

  public StandardExtcommunityListLine(LineAction action, List<ExtendedCommunity> communities) {
    _action = action;
    _communities = ImmutableList.copyOf(communities);
  }

  public LineAction getAction() {
    return _action;
  }

  public List<ExtendedCommunity> getCommunities() {
    return _communities;
  }
}
