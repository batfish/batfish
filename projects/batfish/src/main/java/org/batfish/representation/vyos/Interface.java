package org.batfish.representation.vyos;

import java.io.Serializable;
import java.util.Set;
import java.util.TreeSet;
import org.batfish.common.BatfishException;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;
import org.batfish.datamodel.Prefix6;

public class Interface implements Serializable {

  public static double getDefaultBandwidth(InterfaceType type) {
    // TODO: update with correct values
    return switch (type) {
      case ETHERNET, LOOPBACK, VTI -> 1E12d;
      case BONDING,
          BRIDGE,
          DUMMY,
          INPUT,
          L2TPV3,
          OPENVPN,
          PSEUDO_ETHERNET,
          TUNNEL,
          VXLAN,
          WIRELESS,
          WIRELESSMODEM ->
          throw new BatfishException("unsupported interface type");
    };
  }

  private ConcreteInterfaceAddress _address;

  private final Set<ConcreteInterfaceAddress> _allAddresses;

  private double _bandwidth;

  private String _description;

  private boolean _hasNonIpv6Statement;

  private final Set<ConcreteInterfaceAddress6> _ipv6Addresses;

  private final Set<Prefix6> _ipv6Eui64Prefixes;

  private final String _name;

  private InterfaceType _type;

  public Interface(String name) {
    _allAddresses = new TreeSet<>();
    _ipv6Addresses = new TreeSet<>();
    _ipv6Eui64Prefixes = new TreeSet<>();
    _name = name;
  }

  public Set<ConcreteInterfaceAddress> getAllAddresses() {
    return _allAddresses;
  }

  public ConcreteInterfaceAddress getAddress() {
    return _address;
  }

  public double getBandwidth() {
    return _bandwidth;
  }

  public String getDescription() {
    return _description;
  }

  /**
   * Whether a statement other than an IPv6 one declares this interface. Without one, the interface
   * has no bandwidth and is not converted.
   */
  public boolean getHasNonIpv6Statement() {
    return _hasNonIpv6Statement;
  }

  /** Global and link-local addresses of {@code address}. */
  public Set<ConcreteInterfaceAddress6> getIpv6Addresses() {
    return _ipv6Addresses;
  }

  /** Prefixes of {@code ipv6 address eui64}. */
  public Set<Prefix6> getIpv6Eui64Prefixes() {
    return _ipv6Eui64Prefixes;
  }

  public String getName() {
    return _name;
  }

  public InterfaceType getType() {
    return _type;
  }

  public void setBandwidth(double bandwidth) {
    _bandwidth = bandwidth;
  }

  public void setDescription(String description) {
    _description = description;
  }

  public void setAddress(ConcreteInterfaceAddress address) {
    _address = address;
  }

  public void setHasNonIpv6Statement(boolean hasNonIpv6Statement) {
    _hasNonIpv6Statement = hasNonIpv6Statement;
  }

  public void setType(InterfaceType type) {
    _type = type;
  }
}
