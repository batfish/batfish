package org.batfish.representation.juniper;

import javax.annotation.Nonnull;
import org.batfish.datamodel.Prefix6;

/** {@code then next-ip6}. */
public record FwThenNextIp6(@Nonnull Prefix6 nextPrefix) implements FwThen {

  @Override
  public <T> T accept(FwThenVisitor<T> visitor) {
    return visitor.visitFwThenNextIp6(this);
  }
}
