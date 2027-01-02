package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import com.google.common.annotations.VisibleForTesting;
import java.io.Serializable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;

/** FortiOS datamodel component containing interface configuration */
public final class Interface implements InterfaceOrZone, Serializable {
  public enum Type {
    AGGREGATE,
    EMAC_VLAN,
    LOOPBACK,
    PHYSICAL,
    REDUNDANT,
    TUNNEL,
    VLAN,
    WL_MESH;
  }

  public enum Speed {
    AUTO,
    TEN_FULL,
    TEN_HALF,
    HUNDRED_FULL,
    HUNDRED_HALF,
    THOUSAND_FULL,
    THOUSAND_HALF,
    TEN_THOUSAND_FULL,
    TEN_THOUSAND_HALF,
    HUNDRED_GFULL,
    HUNDRED_GHALF,
  }

  public enum Status {
    UP,
    DOWN,
    UNKNOWN,
  }

  public static final int DEFAULT_INTERFACE_MTU = 1500;
  public static final boolean DEFAULT_SECONDARY_IP_ENABLED = false;
  public static final Speed DEFAULT_SPEED = Speed.AUTO;
  public static final int DEFAULT_VRF = 0;
  public static final Type DEFAULT_TYPE = Type.VLAN;
  public static final boolean DEFAULT_STATUS = true;

  @Override
  public <T> T accept(InterfaceOrZoneVisitor<T> visitor) {
    return visitor.visitInterface(this);
  }

  @Override
  public @Nonnull String getName() {
    return _name;
  }

  public @Nullable String getAlias() {
    return _alias;
  }

  public @Nullable String getVdom() {
    return _vdom;
  }

  public @Nullable ConcreteInterfaceAddress getIp() {
    return _ip;
  }

  /** The primary IPv6 address, {@code set ip6-address} in {@code config ipv6}. */
  public @Nullable ConcreteInterfaceAddress6 getIp6Address() {
    return _ip6Address;
  }

  /** The addresses of {@code config ip6-extra-addr}. */
  public @Nonnull SortedSet<ConcreteInterfaceAddress6> getIp6ExtraAddresses() {
    return _ip6ExtraAddresses;
  }

  /** The configured IPv6 link-local address, {@code set ip6-link-local}. */
  public @Nullable ConcreteInterfaceAddress6 getIp6LinkLocal() {
    return _ip6LinkLocal;
  }

  public @Nullable Type getType() {
    return _type;
  }

  public @Nonnull Type getTypeEffective() {
    return firstNonNull(_type, DEFAULT_TYPE);
  }

  @VisibleForTesting
  public Status getStatus() {
    return _status;
  }

  /**
   * Get the effective status of the interface, inferring the value even if not explicitly
   * configured. If {@code true}, that interface is up, if {@code false} the interface is down.
   */
  public boolean getStatusEffective() {
    return _status == Status.UNKNOWN ? DEFAULT_STATUS : _status == Status.UP;
  }

  @VisibleForTesting
  public @Nullable Integer getMtu() {
    return _mtu;
  }

  /**
   * Get the effective mtu of the interface, inferring the value even if not explicitly configured.
   */
  public int getMtuEffective() {
    return _mtu == null || _mtuOverride == null || !_mtuOverride ? DEFAULT_INTERFACE_MTU : _mtu;
  }

  @VisibleForTesting
  public @Nullable Boolean getMtuOverride() {
    return _mtuOverride;
  }

  public @Nullable String getDescription() {
    return _description;
  }

  public @Nullable String getInterface() {
    return _interface;
  }

  public @Nonnull Set<String> getMembers() {
    return _members;
  }

  public @Nullable Boolean getSecondaryIp() {
    return _secondaryIp;
  }

  /**
   * Get the effective secondaryip enabled-status of the interface, inferring the value even if not
   * explicitly configured.
   */
  public boolean getSecondaryIpEffective() {
    return firstNonNull(_secondaryIp, DEFAULT_SECONDARY_IP_ENABLED);
  }

  public @Nonnull Map<String, SecondaryIp> getSecondaryip() {
    return _secondaryip;
  }

  public @Nullable Speed getSpeed() {
    return _speed;
  }

  public @Nonnull Speed getSpeedEffective() {
    return firstNonNull(_speed, DEFAULT_SPEED);
  }

  public @Nullable Integer getVlanid() {
    return _vlanid;
  }

  @VisibleForTesting
  public @Nullable Integer getVrf() {
    return _vrf;
  }

  /**
   * Get the effective vrf of the interface, inferring the value even if not explicitly configured.
   */
  public int getVrfEffective() {
    return _vrf == null ? DEFAULT_VRF : _vrf;
  }

  public void setAlias(@Nullable String alias) {
    _alias = alias;
  }

  public void setVdom(@Nullable String vdom) {
    _vdom = vdom;
  }

  public void setIp(@Nullable ConcreteInterfaceAddress ip) {
    _ip = ip;
  }

  public void setIp6Address(@Nullable ConcreteInterfaceAddress6 ip6Address) {
    _ip6Address = ip6Address;
  }

  public void setIp6LinkLocal(@Nullable ConcreteInterfaceAddress6 ip6LinkLocal) {
    _ip6LinkLocal = ip6LinkLocal;
  }

  public void setType(@Nullable Type type) {
    _type = type;
  }

  public void setStatus(Status status) {
    _status = status;
  }

  public void setMtuOverride(@Nullable Boolean mtuOverride) {
    _mtuOverride = mtuOverride;
  }

  public void setMtu(@Nullable Integer mtu) {
    _mtu = mtu;
  }

  public void setDescription(@Nullable String description) {
    _description = description;
  }

  public void setInterface(@Nullable String iface) {
    _interface = iface;
  }

  public void setSecondaryIp(@Nullable Boolean secondaryIp) {
    _secondaryIp = secondaryIp;
  }

  public void setSpeed(@Nullable Speed speed) {
    _speed = speed;
  }

  public void setVlanid(@Nullable Integer vlanid) {
    _vlanid = vlanid;
  }

  public void setVrf(@Nullable Integer vrf) {
    _vrf = vrf;
  }

  public Interface(String name) {
    _name = name;
    _status = Status.UNKNOWN;

    _ip6ExtraAddresses = new TreeSet<>();
    _secondaryip = new HashMap<>();
    _members = new HashSet<>();
  }

  private final @Nonnull String _name;
  private @Nullable String _alias;
  private @Nullable String _vdom;
  private @Nullable ConcreteInterfaceAddress _ip;
  private @Nullable ConcreteInterfaceAddress6 _ip6Address;
  private final @Nonnull SortedSet<ConcreteInterfaceAddress6> _ip6ExtraAddresses;
  private @Nullable ConcreteInterfaceAddress6 _ip6LinkLocal;
  private @Nullable Type _type;
  private @Nonnull Status _status;
  private @Nullable Boolean _mtuOverride;
  private @Nullable Integer _mtu;
  private @Nullable String _description;
  private @Nullable String _interface;
  private final @Nonnull Set<String> _members;

  /** Boolean indicating if secondary-IP is enabled, i.e. if secondaryip can be populated */
  private @Nullable Boolean _secondaryIp;

  /** Map of name/number to {@code SecondaryIp} */
  private @Nonnull Map<String, SecondaryIp> _secondaryip;

  private @Nullable Speed _speed;
  private @Nullable Integer _vlanid;
  private @Nullable Integer _vrf;
}
