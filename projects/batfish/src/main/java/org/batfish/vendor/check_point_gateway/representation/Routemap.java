package org.batfish.vendor.check_point_gateway.representation;

import java.io.Serializable;
import java.util.SortedMap;
import java.util.TreeMap;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;

/** A Gaia route map. */
@ParametersAreNonnullByDefault
public final class Routemap implements Serializable {

  /** The rules of this route map, by ID. They are evaluated in increasing order of ID. */
  public @Nonnull SortedMap<Integer, RoutemapRule> getRules() {
    return _rules;
  }

  private final @Nonnull SortedMap<Integer, RoutemapRule> _rules = new TreeMap<>();
}
