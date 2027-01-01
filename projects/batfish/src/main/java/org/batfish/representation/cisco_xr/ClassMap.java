package org.batfish.representation.cisco_xr;

import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.annotation.Nonnull;

/** A QoS class-map. Only {@code match dscp} criteria are modeled. */
public final class ClassMap implements Serializable {

  public ClassMap(String name) {
    _name = name;
    _dscpMatches = new ArrayList<>();
  }

  public @Nonnull String getName() {
    return _name;
  }

  /** Whether a packet need only satisfy one match line rather than all of them. */
  public boolean getMatchAny() {
    return _matchAny;
  }

  public void setMatchAny(boolean matchAny) {
    _matchAny = matchAny;
  }

  /** The DSCP values of each {@code match dscp} line. */
  public @Nonnull List<Set<Integer>> getDscpMatches() {
    return ImmutableList.copyOf(_dscpMatches);
  }

  public void addDscpMatch(Set<Integer> dscps) {
    _dscpMatches.add(dscps);
  }

  /** Whether this class-map has criteria that are not modeled, so its packets are unknown. */
  public boolean getUnmodeled() {
    return _unmodeled;
  }

  public void setUnmodeled() {
    _unmodeled = true;
  }

  private final @Nonnull String _name;
  private final @Nonnull List<Set<Integer>> _dscpMatches;
  private boolean _matchAny;
  private boolean _unmodeled;
}
