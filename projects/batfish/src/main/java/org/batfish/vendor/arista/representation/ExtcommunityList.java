package org.batfish.vendor.arista.representation;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;

/** An {@code ip extcommunity-list} of route targets and sites of origin. */
@ParametersAreNonnullByDefault
public final class ExtcommunityList implements Serializable {

  public ExtcommunityList(String name) {
    _name = name;
    _lines = new ArrayList<>();
  }

  public void addLine(ExtcommunityListLine line) {
    _lines.add(line);
  }

  public @Nonnull List<ExtcommunityListLine> getLines() {
    return _lines;
  }

  public @Nonnull String getName() {
    return _name;
  }

  private final @Nonnull String _name;
  private final @Nonnull List<ExtcommunityListLine> _lines;
}
