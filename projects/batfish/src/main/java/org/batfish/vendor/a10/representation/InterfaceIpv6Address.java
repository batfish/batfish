package org.batfish.vendor.a10.representation;

import java.io.Serializable;
import javax.annotation.Nonnull;
import org.batfish.datamodel.ConcreteInterfaceAddress6;

/** An IPv6 address configured on an A10 interface with {@code ipv6 address}. */
public final class InterfaceIpv6Address implements Serializable {

  public InterfaceIpv6Address(ConcreteInterfaceAddress6 address, boolean anycast) {
    _address = address;
    _anycast = anycast;
  }

  public @Nonnull ConcreteInterfaceAddress6 getAddress() {
    return _address;
  }

  /** Whether the address is configured with {@code anycast}. */
  public boolean getAnycast() {
    return _anycast;
  }

  private final @Nonnull ConcreteInterfaceAddress6 _address;
  private final boolean _anycast;
}
