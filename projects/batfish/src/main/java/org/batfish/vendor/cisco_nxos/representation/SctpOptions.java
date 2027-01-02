package org.batfish.vendor.cisco_nxos.representation;

import javax.annotation.Nullable;

/** SCTP options for an {@link ActionIpv6AccessListLine}. */
public final class SctpOptions implements Layer4Options {

  public SctpOptions(@Nullable PortSpec srcPortSpec, @Nullable PortSpec dstPortSpec) {
    _srcPortSpec = srcPortSpec;
    _dstPortSpec = dstPortSpec;
  }

  @Override
  public <T> T accept(Layer4OptionsVisitor<T> visitor) {
    return visitor.visitSctpOptions(this);
  }

  public @Nullable PortSpec getDstPortSpec() {
    return _dstPortSpec;
  }

  public @Nullable PortSpec getSrcPortSpec() {
    return _srcPortSpec;
  }

  private final @Nullable PortSpec _dstPortSpec;
  private final @Nullable PortSpec _srcPortSpec;
}
