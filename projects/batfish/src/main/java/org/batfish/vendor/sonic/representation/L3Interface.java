package org.batfish.vendor.sonic.representation;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableMap;
import java.io.Serializable;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.common.util.CollectionUtil;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;

/**
 * Represents an L3 interface that appears under INTERFACE, PORT_CHANNEL, or VLAN objects in
 * configdb.
 *
 * <p>This object is created by parsing the multi-level key encoding in those objects. The IPv6
 * settings are not converted.
 */
public class L3Interface implements Serializable {
  private @Nonnull Map<ConcreteInterfaceAddress, InterfaceKeyProperties> _addresses;
  private @Nonnull Map<ConcreteInterfaceAddress6, InterfaceKeyProperties> _addresses6;
  private @Nullable Boolean _ipv6UseLinkLocalOnly;

  public L3Interface(Map<ConcreteInterfaceAddress, InterfaceKeyProperties> addresses) {
    _addresses = ImmutableMap.copyOf(addresses);
    _addresses6 = ImmutableMap.of();
  }

  public void addAddress(ConcreteInterfaceAddress address, InterfaceKeyProperties properties) {
    _addresses = CollectionUtil.copyMapAndAdd(_addresses, address, properties);
  }

  public @Nonnull Map<ConcreteInterfaceAddress, InterfaceKeyProperties> getAddresses() {
    return _addresses;
  }

  public void addAddress6(ConcreteInterfaceAddress6 address, InterfaceKeyProperties properties) {
    _addresses6 = CollectionUtil.copyMapAndAdd(_addresses6, address, properties);
  }

  public @Nonnull Map<ConcreteInterfaceAddress6, InterfaceKeyProperties> getAddresses6() {
    return _addresses6;
  }

  /** Returns null if the property was not set */
  public @Nullable Boolean getIpv6UseLinkLocalOnly() {
    return _ipv6UseLinkLocalOnly;
  }

  public void setIpv6UseLinkLocalOnly(@Nullable Boolean ipv6UseLinkLocalOnly) {
    _ipv6UseLinkLocalOnly = ipv6UseLinkLocalOnly;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof L3Interface that)) {
      return false;
    }
    return _addresses.equals(that._addresses)
        && _addresses6.equals(that._addresses6)
        && Objects.equals(_ipv6UseLinkLocalOnly, that._ipv6UseLinkLocalOnly);
  }

  @Override
  public int hashCode() {
    return Objects.hash(_addresses, _addresses6, _ipv6UseLinkLocalOnly);
  }

  @Override
  public String toString() {
    return MoreObjects.toStringHelper(this)
        .omitNullValues()
        .add("addresses", _addresses)
        .add("addresses6", _addresses6)
        .add("ipv6UseLinkLocalOnly", _ipv6UseLinkLocalOnly)
        .toString();
  }
}
