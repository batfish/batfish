package org.batfish.representation.juniper;

import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.routing_policy.statement.Statement;

/** {@code then next-hop <address>} with an IPv6 address. Not converted. */
public final class PsThenNextHopIp6 extends PsThen {

  public PsThenNextHopIp6(Ip6 nextHopIp) {
    _nextHopIp = nextHopIp;
  }

  @Override
  public void applyTo(
      List<Statement> statements,
      JuniperConfiguration juniperVendorConfiguration,
      Configuration c,
      Warnings warnings) {}

  public @Nonnull Ip6 getNextHopIp() {
    return _nextHopIp;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    } else if (!(o instanceof PsThenNextHopIp6)) {
      return false;
    }
    PsThenNextHopIp6 that = (PsThenNextHopIp6) o;
    return _nextHopIp.equals(that._nextHopIp);
  }

  @Override
  public int hashCode() {
    return _nextHopIp.hashCode();
  }

  private final @Nonnull Ip6 _nextHopIp;
}
