package org.batfish.representation.palo_alto;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.Ip6;

/** PAN datamodel component containing interface configuration */
@ParametersAreNonnullByDefault
public final class Interface implements Serializable {
  public enum Type {
    AGGREGATED_ETHERNET,
    LAYER2,
    LAYER3,
    LOOPBACK,
    PHYSICAL,
    TUNNEL,
    TUNNEL_UNIT,
    VLAN,
    VLAN_UNIT,
  }

  public static final int DEFAULT_INTERFACE_MTU = 1500;

  private boolean _active;
  private @Nullable InterfaceAddress _address;
  private @Nullable String _aggregateGroup;
  private final @Nonnull Set<InterfaceAddress> _allAddresses;
  private @Nullable String _comment;
  private @Nullable Boolean _ha;
  private final @Nonnull Map<String, InterfaceIpv6Address> _ipv6Addresses;
  private @Nullable Boolean _ipv6Enabled;
  private @Nullable Ip6 _ipv6InterfaceId;
  private @Nullable Integer _mtu;
  private final @Nonnull String _name;
  private @Nullable Interface _parent;
  private @Nullable Integer _tag;
  private final @Nonnull Type _type;
  private final @Nonnull SortedMap<String, Interface> _units;
  private @Nullable Zone _zone;

  public Interface(String name, Type type) {
    _active = true;
    _allAddresses = new LinkedHashSet<>();
    _ipv6Addresses = new LinkedHashMap<>();
    _mtu = DEFAULT_INTERFACE_MTU;
    _name = name;
    _type = type;
    _units = new TreeMap<>();
  }

  public boolean getActive() {
    return _active;
  }

  public void addAddress(InterfaceAddress address) {
    if (_address == null) {
      _address = address;
    }
    _allAddresses.add(address);
  }

  public @Nullable InterfaceAddress getAddress() {
    return _address;
  }

  public @Nullable String getAggregateGroup() {
    return _aggregateGroup;
  }

  public void setAggregateGroup(@Nullable String aggregateGroup) {
    _aggregateGroup = aggregateGroup;
  }

  public @Nonnull Set<InterfaceAddress> getAllAddresses() {
    return Collections.unmodifiableSet(_allAddresses);
  }

  public @Nullable String getComment() {
    return _comment;
  }

  public @Nullable Boolean getHa() {
    return _ha;
  }

  public void setHa(@Nullable Boolean ha) {
    _ha = ha;
  }

  /** IPv6 address entries, keyed by the address or address object name as configured. */
  public @Nonnull Map<String, InterfaceIpv6Address> getIpv6Addresses() {
    return Collections.unmodifiableMap(_ipv6Addresses);
  }

  /** Returns the IPv6 address entry with the given key, adding it if absent. */
  public @Nonnull InterfaceIpv6Address getOrAddIpv6Address(
      String key, InterfaceIpv6Address address) {
    return _ipv6Addresses.computeIfAbsent(key, k -> address);
  }

  public @Nullable Boolean getIpv6Enabled() {
    return _ipv6Enabled;
  }

  public void setIpv6Enabled(@Nullable Boolean ipv6Enabled) {
    _ipv6Enabled = ipv6Enabled;
  }

  /**
   * The configured 64-bit interface ID, in the low bits of the address. {@code null} means the
   * default, the EUI-64 derived from the MAC address.
   */
  public @Nullable Ip6 getIpv6InterfaceId() {
    return _ipv6InterfaceId;
  }

  public void setIpv6InterfaceId(@Nullable Ip6 ipv6InterfaceId) {
    _ipv6InterfaceId = ipv6InterfaceId;
  }

  public @Nullable Integer getMtu() {
    return _mtu;
  }

  public @Nonnull String getName() {
    return _name;
  }

  public @Nullable Interface getParent() {
    return _parent;
  }

  public @Nullable Integer getTag() {
    return _tag;
  }

  public @Nonnull Type getType() {
    return _type;
  }

  public @Nonnull SortedMap<String, Interface> getUnits() {
    return _units;
  }

  public @Nullable Zone getZone() {
    return _zone;
  }

  public void setActive(boolean active) {
    _active = active;
  }

  public void setComment(@Nullable String comment) {
    _comment = comment;
  }

  public void setMtu(@Nullable Integer mtu) {
    _mtu = mtu;
  }

  public void setParent(@Nullable Interface parent) {
    _parent = parent;
  }

  public void setTag(@Nullable Integer tag) {
    _tag = tag;
  }

  public void setZone(@Nullable Zone zone) {
    _zone = zone;
  }
}
