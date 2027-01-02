package org.batfish.representation.palo_alto;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.ConcreteInterfaceAddress6;

/**
 * An IPv6 address entry of an interface. It is either a literal address or the name of an address
 * object.
 */
@ParametersAreNonnullByDefault
public final class InterfaceIpv6Address implements Serializable {

  public static @Nonnull InterfaceIpv6Address literal(ConcreteInterfaceAddress6 address) {
    return new InterfaceIpv6Address(address, null);
  }

  public static @Nonnull InterfaceIpv6Address addressObject(String name) {
    return new InterfaceIpv6Address(null, name);
  }

  private InterfaceIpv6Address(
      @Nullable ConcreteInterfaceAddress6 address, @Nullable String addressObject) {
    _address = address;
    _addressObject = addressObject;
  }

  /** The literal address, or {@code null} if this entry names an address object. */
  public @Nullable ConcreteInterfaceAddress6 getAddress() {
    return _address;
  }

  /** The name of the address object, or {@code null} if this entry is a literal address. */
  public @Nullable String getAddressObject() {
    return _addressObject;
  }

  public boolean getAnycast() {
    return _anycast;
  }

  public void setAnycast(boolean anycast) {
    _anycast = anycast;
  }

  public @Nullable Boolean getEnableOnInterface() {
    return _enableOnInterface;
  }

  public void setEnableOnInterface(@Nullable Boolean enableOnInterface) {
    _enableOnInterface = enableOnInterface;
  }

  /** Whether the address is a prefix to which the interface ID is appended. */
  public boolean getPrefix() {
    return _prefix;
  }

  public void setPrefix(boolean prefix) {
    _prefix = prefix;
  }

  private final @Nullable ConcreteInterfaceAddress6 _address;
  private final @Nullable String _addressObject;
  private boolean _anycast;
  private @Nullable Boolean _enableOnInterface;
  private boolean _prefix;
}
