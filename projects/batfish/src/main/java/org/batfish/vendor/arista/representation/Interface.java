package org.batfish.vendor.arista.representation;

import static com.google.common.base.MoreObjects.firstNonNull;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedSet;
import com.google.common.collect.Sets;
import java.io.Serializable;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.SwitchportEncapsulationType;
import org.batfish.datamodel.SwitchportMode;
import org.batfish.datamodel.isis.IsisInterfaceMode;

public class Interface implements Serializable {

  private static final double DEFAULT_ARISTA_ETHERNET_SPEED = 1E9D;

  private static final double DEFAULT_INTERFACE_BANDWIDTH = 1E12D;

  private static final double DEFAULT_VLAN_BANDWIDTH = 1E9D;

  private static final int DEFAULT_INTERFACE_MTU = 1500;

  /** Loopback bandwidth */
  private static final double DEFAULT_LOOPBACK_BANDWIDTH = 8E9D;

  public static @Nullable Double getDefaultBandwidth(@Nonnull String name) {
    Double defaultSpeed = getDefaultSpeed(name);
    if (defaultSpeed != null) {
      return defaultSpeed;
    } else if (name.startsWith("Bundle-Ethernet")) {
      // Derived from member interfaces
      return null;
    } else if (name.startsWith("Loopback")) {
      return DEFAULT_LOOPBACK_BANDWIDTH;
    } else if (name.startsWith("Port-Channel")) {
      // Derived from member interfaces
      return null;
    } else if (name.startsWith("Vlan")) {
      return DEFAULT_VLAN_BANDWIDTH;
    } else {
      // Use default bandwidth for other interface types that have no speed
      return DEFAULT_INTERFACE_BANDWIDTH;
    }
  }

  public static @Nullable Double getDefaultSpeed(@Nonnull String name) {
    if (name.startsWith("Ethernet")) {
      return DEFAULT_ARISTA_ETHERNET_SPEED;
    } else {
      // Bundle-Ethernet
      // Loopback
      // Port-Channel
      // Vlan
      // Wlan-ap0 (a management interface)
      // ... others
      return null;
    }
  }

  public static int getDefaultMtu() {
    return DEFAULT_INTERFACE_MTU;
  }

  private @Nullable Integer _accessVlan;

  private boolean _shutdown;

  private @Nullable IntegerSpace _allowedVlans;

  private List<AristaDestinationStaticNat> _destinationStaticNats;
  private List<AristaDynamicSourceNat> _dynamicSourceNats;

  private List<AristaStaticSourceNat> _staticSourceNats;

  private boolean _autoState;

  private @Nullable Double _bandwidth;

  private String _channelGroup;

  private String _cryptoMap;

  private String _description;

  private SortedSet<Ip> _dhcpRelayAddresses;

  private boolean _dhcpRelayClient;

  private @Nullable Integer _encapsulationVlan;

  private String _incomingFilter;

  private @Nullable Long _isisCost;

  private @Nullable IsisInterfaceMode _isisInterfaceMode;

  private @Nullable Boolean _localProxyArp;

  private final @Nonnull Set<String> _memberInterfaces;

  private @Nullable Integer _mlagId;

  private int _mtu;

  private final String _name;

  private @Nullable Integer _nativeVlan;

  private Long _ospfArea;

  private Integer _ospfCost;

  private @Nullable Integer _ospfDeadInterval;

  private @Nullable Integer _ospfHelloInterval;

  private int _ospfHelloMultiplier;

  private @Nullable OspfNetworkType _ospfNetworkType;

  private @Nullable Boolean _ospfPassive;

  private @Nullable String _ospfProcess;

  private boolean _ospfShutdown;

  private String _outgoingFilter;

  private ConcreteInterfaceAddress _address;
  private boolean _addressVirtual;

  private final @Nonnull Set<ConcreteInterfaceAddress6> _ipv6Addresses;
  private boolean _ipv6Enable;
  private @Nullable String _ipv6IncomingFilter;
  private @Nullable ConcreteInterfaceAddress6 _ipv6LinkLocalAddress;
  private @Nullable String _ipv6OutgoingFilter;
  private final @Nonnull Set<ConcreteInterfaceAddress6> _ipv6VirtualAddresses;

  private @Nullable String _unnumberedSourceInterface;

  private boolean _proxyArp;

  private String _routingPolicy;

  private Set<ConcreteInterfaceAddress> _secondaryAddresses;
  private final Set<ConcreteInterfaceAddress> _virtualRouterAddresses;

  private boolean _spanningTreePortfast;

  private boolean _switchport;

  private boolean _switchportAccessDynamic;

  private SwitchportMode _switchportMode;

  private SwitchportEncapsulationType _switchportTrunkEncapsulation;

  private Tunnel _tunnel;

  private @Nonnull Set<String> _vlanTrunkGroups;

  private String _vrf;

  private SortedSet<String> _declaredNames;

  private @Nullable Double _speed;

  public static final IntegerSpace ALL_VLANS = IntegerSpace.of(new SubRange(1, 4094));

  /**
   * Returns the default {@link SwitchportMode} to be used when a switchport is explicitly enabled,
   * ignoring any override of the default mode.
   */
  public static SwitchportMode getUndeclaredDefaultSwitchportMode() {
    return SwitchportMode.ACCESS;
  }

  public Interface(String name, AristaConfiguration c) {
    _shutdown = false;
    _autoState = true;
    _declaredNames = ImmutableSortedSet.of();
    _destinationStaticNats = ImmutableList.of();
    _dhcpRelayAddresses = new TreeSet<>();
    _ipv6Addresses = new LinkedHashSet<>();
    _ipv6VirtualAddresses = new LinkedHashSet<>();
    _isisInterfaceMode = IsisInterfaceMode.UNSET;
    _memberInterfaces = new HashSet<>();
    _name = name;
    _secondaryAddresses = new LinkedHashSet<>();
    _virtualRouterAddresses = new LinkedHashSet<>();

    // Physical interfaces and Port-channels only (not subinterfaces) can be in switchport mode
    if ((name.startsWith("Ethernet") || name.startsWith("Port-Channel")) && !name.contains(".")) {
      SwitchportMode defaultSwitchportMode = c.getCf().getDefaultSwitchportMode();
      // Arista Ethernet and Port-channel default switchport mode is ACCESS unless declared
      _switchportMode = firstNonNull(defaultSwitchportMode, SwitchportMode.ACCESS);
    } else {
      // Default switchport mode for non-Arista and Arista non-Ethernet/Port-Channel is NONE
      _switchportMode = SwitchportMode.NONE;
    }
    _switchport = _switchportMode != SwitchportMode.NONE;
    if (_switchportMode == SwitchportMode.TRUNK) {
      _allowedVlans = ALL_VLANS;
    } else if (_switchportMode == SwitchportMode.ACCESS) {
      _allowedVlans = null;
    }
    _vlanTrunkGroups = ImmutableSet.of();
    _spanningTreePortfast = c.getSpanningTreePortfastDefault();
  }

  public void addVlanTrunkGroup(@Nonnull String groupName) {
    _vlanTrunkGroups =
        ImmutableSet.<String>builder().addAll(_vlanTrunkGroups).add(groupName).build();
  }

  public void clearVlanTrunkGroups() {
    _vlanTrunkGroups = ImmutableSet.of();
  }

  public void removeVlanTrunkGroup(@Nonnull String groupName) {
    _vlanTrunkGroups =
        ImmutableSet.copyOf(Sets.difference(_vlanTrunkGroups, ImmutableSet.of(groupName)));
  }

  public void setAllowedVlans(@Nullable IntegerSpace allowedVlans) {
    _allowedVlans = allowedVlans;
  }

  public @Nullable Integer getAccessVlan() {
    return _accessVlan;
  }

  public boolean getShutdown() {
    return _shutdown;
  }

  public @Nullable IntegerSpace getAllowedVlans() {
    return _allowedVlans;
  }

  /** Whether the primary address is from {@code ip address virtual}. */
  public boolean getAddressVirtual() {
    return _addressVirtual;
  }

  public void setAddressVirtual(boolean addressVirtual) {
    _addressVirtual = addressVirtual;
  }

  public Set<ConcreteInterfaceAddress> getAllAddresses() {
    Set<ConcreteInterfaceAddress> allAddresses = new TreeSet<>();
    if (_address != null) {
      allAddresses.add(_address);
    }
    allAddresses.addAll(_secondaryAddresses);
    return allAddresses;
  }

  public boolean getAutoState() {
    return _autoState;
  }

  public Double getBandwidth() {
    return _bandwidth;
  }

  public String getChannelGroup() {
    return _channelGroup;
  }

  public String getCryptoMap() {
    return _cryptoMap;
  }

  public String getDescription() {
    return _description;
  }

  public SortedSet<Ip> getDhcpRelayAddresses() {
    return _dhcpRelayAddresses;
  }

  public boolean getDhcpRelayClient() {
    return _dhcpRelayClient;
  }

  public List<AristaDynamicSourceNat> getDynamicSourceNats() {
    return _dynamicSourceNats;
  }

  public @Nullable Integer getEncapsulationVlan() {
    return _encapsulationVlan;
  }

  public String getIncomingFilter() {
    return _incomingFilter;
  }

  /** Addresses of {@code ipv6 address}, excluding the link-local one. */
  public @Nonnull Set<ConcreteInterfaceAddress6> getIpv6Addresses() {
    return _ipv6Addresses;
  }

  /** Whether {@code ipv6 enable} is configured. */
  public boolean getIpv6Enable() {
    return _ipv6Enable;
  }

  public void setIpv6Enable(boolean ipv6Enable) {
    _ipv6Enable = ipv6Enable;
  }

  /** Name of the IPv6 access list of {@code ipv6 access-group ... in}. */
  public @Nullable String getIpv6IncomingFilter() {
    return _ipv6IncomingFilter;
  }

  public void setIpv6IncomingFilter(@Nullable String ipv6IncomingFilter) {
    _ipv6IncomingFilter = ipv6IncomingFilter;
  }

  /** Name of the IPv6 access list of {@code ipv6 access-group ... out}. */
  public @Nullable String getIpv6OutgoingFilter() {
    return _ipv6OutgoingFilter;
  }

  public void setIpv6OutgoingFilter(@Nullable String ipv6OutgoingFilter) {
    _ipv6OutgoingFilter = ipv6OutgoingFilter;
  }

  /** Address of {@code ipv6 address ... link-local}. */
  public @Nullable ConcreteInterfaceAddress6 getIpv6LinkLocalAddress() {
    return _ipv6LinkLocalAddress;
  }

  public void setIpv6LinkLocalAddress(@Nullable ConcreteInterfaceAddress6 ipv6LinkLocalAddress) {
    _ipv6LinkLocalAddress = ipv6LinkLocalAddress;
  }

  /** Addresses of {@code ipv6 address virtual}. */
  public @Nonnull Set<ConcreteInterfaceAddress6> getIpv6VirtualAddresses() {
    return _ipv6VirtualAddresses;
  }

  public Long getIsisCost() {
    return _isisCost;
  }

  public IsisInterfaceMode getIsisInterfaceMode() {
    return _isisInterfaceMode;
  }

  public @Nullable Boolean getLocalProxyArp() {
    return _localProxyArp;
  }

  public void setLocalProxyArp(@Nullable Boolean localProxyArp) {
    _localProxyArp = localProxyArp;
  }

  public @Nonnull Set<String> getMemberInterfaces() {
    return _memberInterfaces;
  }

  public @Nullable Integer getMlagId() {
    return _mlagId;
  }

  public int getMtu() {
    return _mtu;
  }

  public String getName() {
    return _name;
  }

  public @Nullable Integer getNativeVlan() {
    return _nativeVlan;
  }

  public Long getOspfArea() {
    return _ospfArea;
  }

  public Integer getOspfCost() {
    return _ospfCost;
  }

  /** Get the time (in seconds) to wait before neighbors are declared dead */
  public @Nullable Integer getOspfDeadInterval() {
    return _ospfDeadInterval;
  }

  /** Get the time (in seconds) between sending hello messages to neighbors */
  public @Nullable Integer getOspfHelloInterval() {
    return _ospfHelloInterval;
  }

  public int getOspfHelloMultiplier() {
    return _ospfHelloMultiplier;
  }

  public OspfNetworkType getOspfNetworkType() {
    return _ospfNetworkType;
  }

  public @Nullable Boolean getOspfPassive() {
    return _ospfPassive;
  }

  public String getOspfProcess() {
    return _ospfProcess;
  }

  public boolean getOspfShutdown() {
    return _ospfShutdown;
  }

  public String getOutgoingFilter() {
    return _outgoingFilter;
  }

  public ConcreteInterfaceAddress getAddress() {
    return _address;
  }

  public @Nullable String getUnnumberedSourceInterface() {
    return _unnumberedSourceInterface;
  }

  public boolean getProxyArp() {
    return _proxyArp;
  }

  public String getRoutingPolicy() {
    return _routingPolicy;
  }

  /**
   * Addresses of {@code ip virtual-router address} (VARP). One configured without a length is a
   * /32.
   */
  public Set<ConcreteInterfaceAddress> getVirtualRouterAddresses() {
    return _virtualRouterAddresses;
  }

  public Set<ConcreteInterfaceAddress> getSecondaryAddresses() {
    return _secondaryAddresses;
  }

  public boolean getSpanningTreePortfast() {
    return _spanningTreePortfast;
  }

  public @Nullable Double getSpeed() {
    return _speed;
  }

  public List<AristaDestinationStaticNat> getDestinationStaticNats() {
    return _destinationStaticNats;
  }

  public void addDestinationStaticNat(@Nonnull AristaDestinationStaticNat nat) {
    _destinationStaticNats =
        ImmutableList.<AristaDestinationStaticNat>builder()
            .addAll(_destinationStaticNats)
            .add(nat)
            .build();
  }

  public List<AristaStaticSourceNat> getStaticSourceNats() {
    return _staticSourceNats;
  }

  public void setStaticSourceNats(List<AristaStaticSourceNat> staticSourceNats) {
    _staticSourceNats = staticSourceNats;
  }

  public Boolean getSwitchport() {
    return _switchport;
  }

  public boolean getSwitchportAccessDynamic() {
    return _switchportAccessDynamic;
  }

  public SwitchportMode getSwitchportMode() {
    return _switchportMode;
  }

  public SwitchportEncapsulationType getSwitchportTrunkEncapsulation() {
    return _switchportTrunkEncapsulation;
  }

  public Tunnel getTunnel() {
    return _tunnel;
  }

  public Tunnel getTunnelInitIfNull() {
    if (_tunnel == null) {
      _tunnel = new Tunnel();
    }
    return _tunnel;
  }

  /**
   * Retun the (immutable) set of VLAN trunk groups that this interface belongs to. To add trunk
   * groups, see {@link #addVlanTrunkGroup(String)}
   */
  public @Nonnull Set<String> getVlanTrunkGroups() {
    return _vlanTrunkGroups;
  }

  public String getVrf() {
    return _vrf;
  }

  public void setAccessVlan(int vlan) {
    _accessVlan = vlan;
  }

  public void setShutdown(boolean shutdown) {
    _shutdown = shutdown;
  }

  public void setDynamicSourceNats(List<AristaDynamicSourceNat> dynamicSourceNats) {
    _dynamicSourceNats = dynamicSourceNats;
  }

  public void setAutoState(boolean autoState) {
    _autoState = autoState;
  }

  public void setBandwidth(@Nullable Double bandwidth) {
    _bandwidth = bandwidth;
  }

  public void setChannelGroup(String channelGroup) {
    _channelGroup = channelGroup;
  }

  public void setCryptoMap(String cryptoMap) {
    _cryptoMap = cryptoMap;
  }

  public void setDescription(String description) {
    _description = description;
  }

  public void setDhcpRelayAddress(SortedSet<Ip> dhcpRelayAddress) {
    _dhcpRelayAddresses = dhcpRelayAddress;
  }

  public void setDhcpRelayClient(boolean dhcpRelayClient) {
    _dhcpRelayClient = dhcpRelayClient;
  }

  public void setEncapsulationVlan(@Nullable Integer encapsulationVlan) {
    _encapsulationVlan = encapsulationVlan;
  }

  public void setIncomingFilter(String accessListName) {
    _incomingFilter = accessListName;
  }

  public void setIsisCost(Long isisCost) {
    _isisCost = isisCost;
  }

  public void setIsisInterfaceMode(IsisInterfaceMode mode) {
    _isisInterfaceMode = mode;
  }

  public void setMlagId(Integer mlagId) {
    _mlagId = mlagId;
  }

  public void setMtu(int mtu) {
    _mtu = mtu;
  }

  public void setNativeVlan(Integer vlan) {
    _nativeVlan = vlan;
  }

  public void setOspfArea(Long ospfArea) {
    _ospfArea = ospfArea;
  }

  public void setOspfCost(int ospfCost) {
    _ospfCost = ospfCost;
  }

  public void setOspfDeadInterval(int seconds) {
    _ospfDeadInterval = seconds;
  }

  public void setOspfHelloInterval(int seconds) {
    _ospfHelloInterval = seconds;
  }

  public void setOspfHelloMultiplier(int multiplier) {
    _ospfHelloMultiplier = multiplier;
  }

  public void setOspfNetworkType(OspfNetworkType ospfNetworkType) {
    _ospfNetworkType = ospfNetworkType;
  }

  public void setOspfPassive(@Nullable Boolean ospfPassive) {
    _ospfPassive = ospfPassive;
  }

  public void setOspfProcess(@Nullable String processName) {
    _ospfProcess = processName;
  }

  public void setOspfShutdown(boolean ospfShutdown) {
    _ospfShutdown = ospfShutdown;
  }

  public void setOutgoingFilter(String accessListName) {
    _outgoingFilter = accessListName;
  }

  public void setAddress(ConcreteInterfaceAddress address) {
    _address = address;
  }

  public void setUnnumberedSourceInterface(@Nullable String unnumberedSourceInterface) {
    _unnumberedSourceInterface = unnumberedSourceInterface;
  }

  public void setProxyArp(boolean proxyArp) {
    _proxyArp = proxyArp;
  }

  public void setRoutingPolicy(String routingPolicy) {
    _routingPolicy = routingPolicy;
  }

  public void setSpanningTreePortfast(boolean spanningTreePortfast) {
    _spanningTreePortfast = spanningTreePortfast;
  }

  public void setSpeed(@Nullable Double speed) {
    _speed = speed;
  }

  public void setSwitchport(boolean switchport) {
    _switchport = switchport;
  }

  public void setSwitchportAccessDynamic(boolean switchportAccessDynamic) {
    _switchportAccessDynamic = switchportAccessDynamic;
  }

  public void setSwitchportMode(SwitchportMode switchportMode) {
    _switchportMode = switchportMode;
  }

  public void setSwitchportTrunkEncapsulation(SwitchportEncapsulationType encapsulation) {
    _switchportTrunkEncapsulation = encapsulation;
  }

  public void setTunnel(Tunnel tunnel) {
    _tunnel = tunnel;
  }

  public void setVrf(String vrf) {
    _vrf = vrf;
  }

  public SortedSet<String> getDeclaredNames() {
    return _declaredNames;
  }

  public void setDeclaredNames(SortedSet<String> declaredNames) {
    _declaredNames = ImmutableSortedSet.copyOf(declaredNames);
  }
}
