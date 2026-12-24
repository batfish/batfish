package org.batfish.representation.cisco;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;

/** A standard {@code ip extcommunity-list}. */
public final class StandardExtcommunityList implements Serializable {

  private final List<StandardExtcommunityListLine> _lines;

  private final String _name;

  public StandardExtcommunityList(@Nonnull String name) {
    _name = name;
    _lines = new ArrayList<>();
  }

  public List<StandardExtcommunityListLine> getLines() {
    return _lines;
  }

  public String getName() {
    return _name;
  }
}
