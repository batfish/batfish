package org.batfish.representation.juniper;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public final class FwTerm implements Serializable {

  enum Field {
    ADDRESS,
    DESTINATION,
    DESTINATION_EXCEPT,
    DESTINATION_PORT,
    DSCP,
    DSCP_EXCEPT,
    FRAGMENT_OFFSET,
    FRAGMENT_OFFSET_EXCEPT,
    HOP_LIMIT,
    HOP_LIMIT_EXCEPT,
    ICMP_CODE,
    ICMP_CODE_EXCEPT,
    ICMP_TYPE,
    ICMP_TYPE_EXCEPT,
    LEARN_VLAN_ID,
    PACKET_LENGTH,
    PACKET_LENGTH_EXCEPT,
    PORT,
    PREFIX_LIST,
    PROTOCOL,
    SOURCE,
    SOURCE_EXCEPT,
    SOURCE_INTERFACE,
    SOURCE_PORT,
    SOURCE_ZONE,
    TCP_FLAG,
    TTL,
    TTL_EXCEPT
  }

  private final List<FwFromApplicationSetMember> _fromApplicationSetMembers;

  private final List<HostProtocol> _fromHostProtocols;

  private final List<HostSystemService> _fromHostServices;

  private final List<FwFrom> _froms;

  private final List<Fw6From> _from6s;

  private boolean _destinationAddressExcluded;

  private @Nullable String _filter;

  private @Nullable FwFromIpOptions _fromIpOptions;

  private boolean _ipv6;

  private final String _name;

  private @Nullable SecurityPolicyTcpOptions _securityPolicyTcpOptions;

  private boolean _sourceAddressExcluded;

  private final List<FwThen> _thens;

  private final Set<String> _toZones;

  private boolean _toZoneAny;

  private boolean _toZoneJunosHost;

  public FwTerm(String name) {
    _froms = new ArrayList<>();
    _from6s = new ArrayList<>();
    _fromApplicationSetMembers = new ArrayList<>();
    _fromHostProtocols = new ArrayList<>();
    _fromHostServices = new ArrayList<>();
    _name = name;
    _thens = new ArrayList<>();
    _toZones = new TreeSet<>();
  }

  public List<FwFromApplicationSetMember> getFromApplicationSetMembers() {
    return _fromApplicationSetMembers;
  }

  public List<HostProtocol> getFromHostProtocols() {
    return _fromHostProtocols;
  }

  public List<HostSystemService> getFromHostServices() {
    return _fromHostServices;
  }

  public @Nullable FwFromIpOptions getFromIpOptions() {
    return _fromIpOptions;
  }

  public @Nonnull FwFromIpOptions getOrCreateFromIpOptions() {
    if (_fromIpOptions == null) {
      _fromIpOptions = new FwFromIpOptions();
    }
    return _fromIpOptions;
  }

  public List<FwFrom> getFroms() {
    return _froms;
  }

  /** The IPv6-only matches of a term of a {@code family inet6} filter. */
  public List<Fw6From> getFrom6s() {
    return _from6s;
  }

  public @Nullable String getFilter() {
    return _filter;
  }

  public boolean getIpv6() {
    return _ipv6;
  }

  public String getName() {
    return _name;
  }

  public @Nonnull SecurityPolicyTcpOptions getOrCreateSecurityPolicyTcpOptions() {
    if (_securityPolicyTcpOptions == null) {
      _securityPolicyTcpOptions = new SecurityPolicyTcpOptions();
    }
    return _securityPolicyTcpOptions;
  }

  public @Nullable SecurityPolicyTcpOptions getSecurityPolicyTcpOptions() {
    return _securityPolicyTcpOptions;
  }

  public List<FwThen> getThens() {
    return _thens;
  }

  /** Zones from a global policy's {@code match to-zone}. */
  public @Nonnull Set<String> getToZones() {
    return _toZones;
  }

  /** Whether a global policy has {@code match to-zone any}. */
  public boolean getToZoneAny() {
    return _toZoneAny;
  }

  public void setToZoneAny(boolean toZoneAny) {
    _toZoneAny = toZoneAny;
  }

  /** Whether a global policy has {@code match to-zone junos-host}. */
  public boolean getToZoneJunosHost() {
    return _toZoneJunosHost;
  }

  public void setToZoneJunosHost(boolean toZoneJunosHost) {
    _toZoneJunosHost = toZoneJunosHost;
  }

  /** Whether this term restricts the zones its traffic may go to. */
  public boolean hasToZoneConstraint() {
    return !_toZoneAny && (_toZoneJunosHost || !_toZones.isEmpty());
  }

  /**
   * Whether this term can match traffic going to the given zone, or to an interface in no zone if
   * {@code null}.
   */
  public boolean matchesToZone(@Nullable String zoneName) {
    return !hasToZoneConstraint() || (zoneName != null && _toZones.contains(zoneName));
  }

  public void setIpv6(boolean ipv6) {
    _ipv6 = ipv6;
  }

  /**
   * Whether a security policy has {@code match destination-address-excluded}, so it matches
   * destinations outside its destination addresses.
   */
  public boolean getDestinationAddressExcluded() {
    return _destinationAddressExcluded;
  }

  public void setDestinationAddressExcluded(boolean destinationAddressExcluded) {
    _destinationAddressExcluded = destinationAddressExcluded;
  }

  /**
   * Whether a security policy has {@code match source-address-excluded}, so it matches sources
   * outside its source addresses.
   */
  public boolean getSourceAddressExcluded() {
    return _sourceAddressExcluded;
  }

  public void setSourceAddressExcluded(boolean sourceAddressExcluded) {
    _sourceAddressExcluded = sourceAddressExcluded;
  }

  public void setFilter(String filter) {
    _filter = filter;
  }
}
