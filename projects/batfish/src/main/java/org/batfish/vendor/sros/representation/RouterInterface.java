package org.batfish.vendor.sros.representation;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Ip6;

/**
 * An SR-OS router interface (e.g. {@code router "Base" interface "system"}), keyed by its
 * interface-name string. The "system" and {@code loopback} interfaces need no binding; others bind
 * to a {@link Port} or, for IES interfaces, a routed VPLS, and are down without one. The IPv4
 * primary address is modeled as an {@link Ip} plus prefix-length, since SR-OS configures the two as
 * separate leaves.
 */
public final class RouterInterface implements Serializable {

  public RouterInterface(String name) {
    _name = name;
  }

  public @Nonnull String getName() {
    return _name;
  }

  /** The bound port path (e.g. {@code 1/1/c1/1}), or {@code null}. */
  public @Nullable String getPort() {
    return _port;
  }

  public void setPort(@Nullable String port) {
    _port = port;
  }

  /** The dot1q tag of the bound SAP or port, or {@code null} if the binding has none. */
  public @Nullable Integer getEncapsulationVlan() {
    return _encapsulationVlan;
  }

  public void setEncapsulationVlan(@Nullable Integer encapsulationVlan) {
    _encapsulationVlan = encapsulationVlan;
  }

  /** The routed VPLS an IES interface is bound to, or {@code null}. */
  public @Nullable String getVpls() {
    return _vpls;
  }

  public void setVpls(@Nullable String vpls) {
    _vpls = vpls;
  }

  /** Whether the interface is configured as a {@code loopback}. */
  public boolean getLoopback() {
    return _loopback;
  }

  public void setLoopback(boolean loopback) {
    _loopback = loopback;
  }

  /** Whether the interface has a binding that is not modeled, such as a {@code spoke-sdp}. */
  public boolean getUnmodeledBinding() {
    return _unmodeledBinding;
  }

  public void setUnmodeledBinding(boolean unmodeledBinding) {
    _unmodeledBinding = unmodeledBinding;
  }

  /**
   * Whether the interface has nothing that can bring it up: it is not {@code system} or a {@code
   * loopback}, and has no binding.
   */
  public boolean isUnbound() {
    return !_name.equals("system")
        && !_loopback
        && _port == null
        && _vpls == null
        && !_unmodeledBinding;
  }

  /** Whether the interface's own {@code admin-state} is enabled. */
  public boolean getAdminStateEnable() {
    return _adminStateEnable;
  }

  public void setAdminStateEnable(boolean adminStateEnable) {
    _adminStateEnable = adminStateEnable;
  }

  /**
   * Whether the {@code service} holding an IES interface is {@code admin-state enable}; true for
   * other interfaces. A disabled service leaves its interfaces admin up but operationally down.
   */
  public boolean getServiceAdminStateEnable() {
    return _serviceAdminStateEnable;
  }

  public void setServiceAdminStateEnable(boolean serviceAdminStateEnable) {
    _serviceAdminStateEnable = serviceAdminStateEnable;
  }

  /** The {@code ipv4 primary address}, or {@code null} if unset. */
  public @Nullable Ip getPrimaryAddress() {
    return _primaryAddress;
  }

  public void setPrimaryAddress(@Nullable Ip primaryAddress) {
    _primaryAddress = primaryAddress;
  }

  /** The {@code ipv4 primary prefix-length}, or {@code null} if unset. */
  public @Nullable Integer getPrimaryPrefixLength() {
    return _primaryPrefixLength;
  }

  public void setPrimaryPrefixLength(@Nullable Integer primaryPrefixLength) {
    _primaryPrefixLength = primaryPrefixLength;
  }

  /**
   * The combined primary {@link ConcreteInterfaceAddress} if both address and prefix-length are
   * set, else {@code null}.
   */
  public @Nullable ConcreteInterfaceAddress getPrimaryConcreteAddress() {
    if (_primaryAddress == null || _primaryPrefixLength == null) {
      return null;
    }
    return ConcreteInterfaceAddress.create(_primaryAddress, _primaryPrefixLength);
  }

  /** Whether the interface has an {@code ipv6} context, with or without addresses. */
  public boolean getIpv6Enabled() {
    return _ipv6Enabled;
  }

  public void setIpv6Enabled(boolean ipv6Enabled) {
    _ipv6Enabled = ipv6Enabled;
  }

  /** The {@code ipv6 address} entries, keyed by address, in configuration order. */
  public @Nonnull Map<Ip6, RouterInterfaceIpv6Address> getIpv6Addresses() {
    return _ipv6Addresses;
  }

  /** The {@code ipv6 link-local-address address}, or {@code null} if unset. */
  public @Nullable Ip6 getIpv6LinkLocalAddress() {
    return _ipv6LinkLocalAddress;
  }

  public void setIpv6LinkLocalAddress(@Nullable Ip6 ipv6LinkLocalAddress) {
    _ipv6LinkLocalAddress = ipv6LinkLocalAddress;
  }

  private final @Nonnull String _name;
  private @Nullable String _port;
  private @Nullable Integer _encapsulationVlan;
  private @Nullable String _vpls;
  private boolean _loopback;
  private boolean _unmodeledBinding;
  private boolean _adminStateEnable = true;
  private boolean _serviceAdminStateEnable = true;
  private @Nullable Ip _primaryAddress;
  private @Nullable Integer _primaryPrefixLength;
  private boolean _ipv6Enabled;
  private final @Nonnull Map<Ip6, RouterInterfaceIpv6Address> _ipv6Addresses =
      new LinkedHashMap<>();
  private @Nullable Ip6 _ipv6LinkLocalAddress;
}
