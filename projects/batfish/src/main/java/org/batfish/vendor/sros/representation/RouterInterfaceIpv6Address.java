package org.batfish.vendor.sros.representation;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip6;

/** An {@code ipv6 address} of a {@link RouterInterface}. */
public final class RouterInterfaceIpv6Address implements Serializable {

  public RouterInterfaceIpv6Address(Ip6 address) {
    _address = address;
  }

  /**
   * The configured address. If {@link #getEui64} is true, the device forms the interface identifier
   * and only the prefix of this address applies.
   */
  public @Nonnull Ip6 getAddress() {
    return _address;
  }

  /** The {@code prefix-length}, or {@code null} if unset. */
  public @Nullable Integer getPrefixLength() {
    return _prefixLength;
  }

  public void setPrefixLength(@Nullable Integer prefixLength) {
    _prefixLength = prefixLength;
  }

  /** Whether {@code eui-64 true} is set. */
  public boolean getEui64() {
    return _eui64;
  }

  public void setEui64(boolean eui64) {
    _eui64 = eui64;
  }

  private final @Nonnull Ip6 _address;
  private @Nullable Integer _prefixLength;
  private boolean _eui64;
}
