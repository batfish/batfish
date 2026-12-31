package org.batfish.vendor.check_point_gateway.representation;

import java.io.Serializable;
import java.util.EnumSet;
import java.util.Set;
import java.util.TreeSet;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;

/** The rule with one ID in a {@link Routemap}. */
@ParametersAreNonnullByDefault
public final class RoutemapRule implements Serializable {

  public enum Action {
    ALLOW,
    INACTIVE,
    RESTRICT,
  }

  /** A value of {@code match protocol}. */
  public enum Protocol {
    AGGREGATE,
    BGP,
    DIRECT,
    OSPF2,
    OSPF2ASE,
    RIP,
    STATIC,
  }

  public @Nullable Action getAction() {
    return _action;
  }

  public void setAction(Action action) {
    _action = action;
  }

  /** Interfaces, any of which a route must use. Empty if the interface is not matched. */
  public @Nonnull Set<String> getMatchInterfaces() {
    return _matchInterfaces;
  }

  /** Protocols, any of which a route must have. Empty if the protocol is not matched. */
  public @Nonnull Set<Protocol> getMatchProtocols() {
    return _matchProtocols;
  }

  /** Whether this rule has a match condition that Batfish does not model. */
  public boolean getHasUnsupportedMatch() {
    return _hasUnsupportedMatch;
  }

  public void setHasUnsupportedMatch() {
    _hasUnsupportedMatch = true;
  }

  private @Nullable Action _action;
  private final @Nonnull Set<String> _matchInterfaces = new TreeSet<>();
  private final @Nonnull Set<Protocol> _matchProtocols = EnumSet.noneOf(Protocol.class);
  private boolean _hasUnsupportedMatch;
}
