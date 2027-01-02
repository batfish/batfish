package org.batfish.representation.juniper;

import com.google.common.collect.ImmutableSet;
import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;
import org.batfish.datamodel.InterfaceAddress;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.IsoAddress;
import org.batfish.datamodel.MacAddress;
import org.batfish.datamodel.SubRange;

public class Interface implements Serializable {

  /**
   * A vendor-specific type for an interface.
   *
   * <p>NB: if you update this, update functions like {@link #isPhysicalLike}, {@link #isUnit}, etc.
   */
  public enum InterfaceType {
    /** An aggregated interface, such as ae0. */
    AGGREGATED,
    /** A unit on an aggregated interface, such as ae0.7. */
    AGGREGATED_UNIT,
    /** One domain in the integrated routing and bridging such as irb.7. */
    IRB_UNIT,
    /** Loopback, such as lo0. */
    LOOPBACK,
    /** A unit on a loopback, such as lo0.7. */
    LOOPBACK_UNIT,
    /** Management, such as em0. */
    MANAGEMENT,
    /** A unit on a management interface, such as em0.0. */
    MANAGEMENT_UNIT,
    /** A physical port, such as xe-0/0/0. */
    PHYSICAL,
    /** A unit on a physical port, such as xe-0/0/0.7. */
    PHYSICAL_UNIT,
    /** A PPP service interface, such as pp0. */
    PPP,
    /** A unit on a PPP service interface, such as pp0.7. */
    PPP_UNIT,
    /** A redundant ethernet interface, such as reth0. */
    REDUNDANT,
    /** A unit on a redundant ethernet interface, such as reth0.7. */
    REDUNDANT_UNIT,

    //// Batfish-internal types below.

    /** The Global Master Interface, used for inheriting. */
    MASTER,
    /** An unknown interface type; mostly unsupported. */
    UNKNOWN,
  }

  public enum EthernetSegmentRedundancyMode {
    ALL_ACTIVE,
    SINGLE_ACTIVE
  }

  public enum SpeedMode {
    AUTO,
    AUTO_10M_100M
  }

  /**
   * Returns true if this interface is configured like a physical interface. The main use of this
   * function is for features that can be configured on a group of bundled interfaces.
   */
  public boolean isPhysicalLike() {
    return _type == InterfaceType.PHYSICAL
        || _type == InterfaceType.MANAGEMENT
        || _type == InterfaceType.AGGREGATED
        || _type == InterfaceType.PPP
        || _type == InterfaceType.REDUNDANT;
  }

  /** Returns true if this interface is a unit. */
  public boolean isUnit() {
    return _type == InterfaceType.PHYSICAL_UNIT
        || _type == InterfaceType.IRB_UNIT
        || _type == InterfaceType.LOOPBACK_UNIT
        || _type == InterfaceType.MANAGEMENT_UNIT
        || _type == InterfaceType.PPP_UNIT
        || _type == InterfaceType.AGGREGATED_UNIT
        || _type == InterfaceType.REDUNDANT_UNIT;
  }

  public enum VlanTaggingMode {
    /** By default, physical interfaces do not handle tagged frames. */
    NONE,
    /**
     * support dot1q encapsulation.
     * https://www.juniper.net/documentation/us/en/software/junos/multicast-l2/topics/ref/statement/vlan-tagging-edit-interfaces.html
     */
    VLAN_TAGGING,
    /**
     * support dot1q encapsulation and q-in-q encapsulation.
     * https://www.juniper.net/documentation/us/en/software/junos/multicast-l2/topics/ref/statement/flexible-vlan-tagging-edit-interfaces.html
     */
    FLEXIBLE_VLAN_TAGGING,
  }

  public static double getDefaultBandwidthByName(String name) {
    if (name.startsWith("xe")) {
      return 1E10;
    } else if (name.startsWith("mge")) {
      return 1E10;
    } else if (name.startsWith("sxe")) {
      return 1E10;
    } else if (name.startsWith("ge")) {
      return 1E9;
    } else if (name.startsWith("fe")) {
      return 1E8;
    } else if (name.startsWith("irb")) {
      return 1E9;
    } else if (name.startsWith("et")) {
      return 1E11;
    } else if (name.startsWith("em")) {
      // In show data, management interfaces have bandwidth of 1 Gbps.
      return 1E9;
    } else {
      return 1E12;
    }
  }

  public static InterfaceType getInterfaceTypeByName(String name) {
    int colonIndex = name.indexOf(':');
    String unqualifiedName =
        colonIndex < 0 || Character.isDigit(name.charAt(colonIndex + 1))
            ? name
            : name.substring(colonIndex + 1);
    if (unqualifiedName.startsWith("et")
        || unqualifiedName.startsWith("fe")
        || unqualifiedName.startsWith("ge")
        || unqualifiedName.startsWith("mge")
        || unqualifiedName.startsWith("sxe")
        || unqualifiedName.startsWith("xe")) {
      return name.contains(".") ? InterfaceType.PHYSICAL_UNIT : InterfaceType.PHYSICAL;
    } else if (unqualifiedName.startsWith("irb.")) {
      return InterfaceType.IRB_UNIT;
    } else if (unqualifiedName.startsWith("lo")) {
      return name.contains(".") ? InterfaceType.LOOPBACK_UNIT : InterfaceType.LOOPBACK;
    } else if (unqualifiedName.startsWith("em")
        || unqualifiedName.startsWith("fxp")
        || unqualifiedName.startsWith("mgmt")) {
      return name.contains(".") ? InterfaceType.MANAGEMENT_UNIT : InterfaceType.MANAGEMENT;
    } else if (unqualifiedName.startsWith("pp")) {
      return name.contains(".") ? InterfaceType.PPP_UNIT : InterfaceType.PPP;
    } else if (unqualifiedName.startsWith("ae")) {
      return name.contains(".") ? InterfaceType.AGGREGATED_UNIT : InterfaceType.AGGREGATED;
    } else if (unqualifiedName.startsWith("reth")) {
      return name.contains(".") ? InterfaceType.REDUNDANT_UNIT : InterfaceType.REDUNDANT;
    } else if (name.equals(RoutingInstance.MASTER_INTERFACE_NAME)) {
      return InterfaceType.MASTER;
    }
    return InterfaceType.UNKNOWN;
  }

  public @Nullable EthernetSwitching getEthernetSwitching() {
    return _ethernetSwitching;
  }

  /** Whether a spanning-tree protocol configures this port as an edge port. */
  public boolean getSpanningTreeEdge() {
    return _spanningTreeEdge;
  }

  public void setSpanningTreeEdge(boolean spanningTreeEdge) {
    _spanningTreeEdge = spanningTreeEdge;
  }

  public void initEthernetSwitching() {
    if (_ethernetSwitching == null) {
      _ethernetSwitching = new EthernetSwitching();
    }
  }

  public @Nullable BridgeSwitching getBridgeSwitching() {
    return _bridgeSwitching;
  }

  public void initBridgeSwitching() {
    if (_bridgeSwitching == null) {
      _bridgeSwitching = new BridgeSwitching();
    }
  }

  private boolean _active;
  private Set<Ip> _additionalArpIps;
  private final Set<Ip6> _additionalNdpIps;
  private final Set<ConcreteInterfaceAddress> _allAddresses;
  private final Set<ConcreteInterfaceAddress6> _allAddresses6;
  // Dumb name to appease checkstyle
  private String _agg8023adInterface;
  private @Nullable String _arpPolicer;
  private final Set<Ip> _allAddressIps;
  private final List<SubRange> _allowedVlans;
  private final List<String> _allowedVlanNames;
  private double _bandwidth;
  private @Nullable String _demuxUnderlyingInterface;
  private String _description;
  private boolean _defined;
  private @Nullable BridgeSwitching _bridgeSwitching;
  private @Nullable Ip _destinationAddress;
  private @Nullable Ip6 _destinationAddress6;
  private @Nullable String _ethernetSegmentIdentifier;
  private final Set<ConcreteInterfaceAddress6> _eui64Addresses6;
  private boolean _familyInet6;
  private @Nullable EthernetSegmentRedundancyMode _ethernetSegmentRedundancyMode;
  private @Nullable EthernetSwitching _ethernetSwitching;
  private @Nullable String _incomingFilter;
  private @Nullable List<String> _incomingFilterList;
  private @Nullable String _incomingFilter6;
  private @Nullable List<String> _incomingFilterList6;
  private @Nullable String _incomingPolicer;
  private @Nullable String _incomingPolicer6;
  private @Nullable InterfaceVlanTag _innerVlanTag;
  private @Nullable Integer _interfaceGroup;
  private @Nullable Integer _interfaceGroup6;
  private transient boolean _inherited;
  private @Nullable IsisInterfaceSettings _isisSettings;
  private IsoAddress _isoAddress;
  private @Nullable String _macsecConnectivityAssociation;
  private @Nullable Boolean _lacpForceUp;
  private Integer _mtu;
  private @Nullable Boolean _multipoint;
  private final String _name;
  private @Nullable Integer _nativeVlan;
  private @Nullable OspfInterfaceSettings _ospfSettings;
  private @Nullable InterfaceVlanTag _outerVlanTag;
  private @Nullable String _outgoingFilter;
  private @Nullable List<String> _outgoingFilterList;
  private @Nullable String _outgoingFilter6;
  private @Nullable List<String> _outgoingFilterList6;
  private @Nullable String _outgoingPolicer;
  private @Nullable String _outgoingPolicer6;
  private Interface _parent;
  private InterfaceAddress _preferredAddress;
  private @Nullable ConcreteInterfaceAddress6 _preferredAddress6;
  private ConcreteInterfaceAddress _primaryAddress;
  private @Nullable ConcreteInterfaceAddress6 _primaryAddress6;
  private boolean _primary;
  private @Nullable String _redundantParentInterface;
  private RoutingInstance _routingInstance;
  private boolean _spanningTreeEdge;
  private @Nullable SpeedMode _speedMode;
  private final @Nonnull InterfaceType _type;
  private final SortedMap<String, Interface> _units;
  private final SortedMap<Integer, VrrpGroup> _vrrpGroups;
  private @Nullable Integer _vlanId;
  private @Nonnull VlanTaggingMode _vlanTagging;
  private boolean _virtualGatewayAcceptData;
  private @Nullable MacAddress _virtualGatewayV4Mac;
  private Integer _tcpMss;
  private boolean _tunnelTermination;
  private @Nullable Ip _tunnelDestination;
  private @Nullable Ip6 _tunnelDestination6;
  private @Nullable String _tunnelDestinationRoutingInstance;
  private @Nullable Ip _tunnelSource;
  private @Nullable Ip6 _tunnelSource6;

  public Interface(String name) {
    _active = true;
    _additionalArpIps = ImmutableSet.of();
    _additionalNdpIps = new LinkedHashSet<>();
    _allAddresses = new LinkedHashSet<>();
    _allAddresses6 = new LinkedHashSet<>();
    _allAddressIps = new LinkedHashSet<>();
    _bandwidth = getDefaultBandwidthByName(name);
    _defined = false;
    _eui64Addresses6 = new LinkedHashSet<>();
    _name = name;
    _allowedVlans = new LinkedList<>();
    _allowedVlanNames = new LinkedList<>();
    _type = getInterfaceTypeByName(name);
    _units = new TreeMap<>();
    _vlanTagging = VlanTaggingMode.NONE;
    _vrrpGroups = new TreeMap<>();
  }

  public String get8023adInterface() {
    return _agg8023adInterface;
  }

  public @Nullable String getEthernetSegmentIdentifier() {
    return _ethernetSegmentIdentifier;
  }

  public @Nullable EthernetSegmentRedundancyMode getEthernetSegmentRedundancyMode() {
    return _ethernetSegmentRedundancyMode;
  }

  public boolean getActive() {
    return _active;
  }

  public Set<Ip> getAdditionalArpIps() {
    return _additionalArpIps;
  }

  /** The addresses of the published static NDP entries of this interface. */
  public Set<Ip6> getAdditionalNdpIps() {
    return _additionalNdpIps;
  }

  public Set<ConcreteInterfaceAddress> getAllAddresses() {
    return _allAddresses;
  }

  public Set<ConcreteInterfaceAddress6> getAllAddresses6() {
    return _allAddresses6;
  }

  /**
   * The members of {@link #getAllAddresses6} configured with {@code eui-64}: the device derives the
   * interface identifier, so the host bits of these are not those of the device's address.
   */
  public Set<ConcreteInterfaceAddress6> getEui64Addresses6() {
    return _eui64Addresses6;
  }

  /** Whether {@code family inet6} is configured, with or without an address. */
  public boolean getFamilyInet6() {
    return _familyInet6;
  }

  public Set<Ip> getAllAddressIps() {
    return _allAddressIps;
  }

  public List<SubRange> getAllowedVlans() {
    return _allowedVlans;
  }

  public List<String> getAllowedVlanNames() {
    return _allowedVlanNames;
  }

  public double getBandwidth() {
    return _bandwidth;
  }

  public @Nullable SpeedMode getSpeedMode() {
    return _speedMode;
  }

  public @Nullable String getArpPolicer() {
    return _arpPolicer;
  }

  public String getDescription() {
    return _description;
  }

  public @Nullable String getDemuxUnderlyingInterface() {
    return _demuxUnderlyingInterface;
  }

  public @Nullable Ip getDestinationAddress() {
    return _destinationAddress;
  }

  public @Nullable Ip6 getDestinationAddress6() {
    return _destinationAddress6;
  }

  public @Nullable String getIncomingFilter() {
    return _incomingFilter;
  }

  public @Nullable List<String> getIncomingFilterList() {
    return _incomingFilterList;
  }

  public @Nullable String getIncomingFilter6() {
    return _incomingFilter6;
  }

  public @Nullable List<String> getIncomingFilterList6() {
    return _incomingFilterList6;
  }

  public @Nullable String getIncomingPolicer() {
    return _incomingPolicer;
  }

  public @Nullable String getIncomingPolicer6() {
    return _incomingPolicer6;
  }

  public @Nullable Integer getInterfaceGroup() {
    return _interfaceGroup;
  }

  public @Nullable Integer getInterfaceGroup6() {
    return _interfaceGroup6;
  }

  public @Nullable IsisInterfaceSettings getIsisSettings() {
    return _isisSettings;
  }

  public @Nullable Boolean getLacpForceUp() {
    return _lacpForceUp;
  }

  /** Initializes {@link IsisInterfaceSettings} for this interface if not already initialized */
  public IsisInterfaceSettings getOrInitIsisSettings() {
    if (_isisSettings == null) {
      _isisSettings = new IsisInterfaceSettings();
    }
    return _isisSettings;
  }

  public IsoAddress getIsoAddress() {
    return _isoAddress;
  }

  public @Nullable Integer getMtu() {
    return _mtu;
  }

  /**
   * Returns the protocol MTU of this unit: its own {@code mtu} if set, and otherwise one derived
   * from the {@code mtu} of its port, if set.
   *
   * <p>The {@code mtu} of an Ethernet port counts the Ethernet header and VLAN tags, which the
   * protocol MTU of a layer-3 unit does not.
   */
  public @Nullable Integer getProtocolMtu() {
    if (_mtu != null || _parent == null || _parent._mtu == null) {
      return _mtu;
    }
    boolean ethernet =
        _parent._type == InterfaceType.PHYSICAL
            || _parent._type == InterfaceType.AGGREGATED
            || _parent._type == InterfaceType.REDUNDANT
            || _parent._type == InterfaceType.MANAGEMENT;
    if (!ethernet || _ethernetSwitching != null || _bridgeSwitching != null) {
      return _parent._mtu;
    }
    return _parent._mtu - getEthernetOverhead(_parent._vlanTagging);
  }

  private static int getEthernetOverhead(VlanTaggingMode vlanTagging) {
    return switch (vlanTagging) {
      case NONE -> 14;
      case VLAN_TAGGING -> 18;
      // Room for two tags.
      case FLEXIBLE_VLAN_TAGGING -> 22;
    };
  }

  public @Nullable Boolean getMultipoint() {
    return _multipoint;
  }

  public String getName() {
    return _name;
  }

  public @Nullable String getMacsecConnectivityAssociation() {
    return _macsecConnectivityAssociation;
  }

  /**
   * The vlan assigned to untagged packets. These packets are sent to the logical L3 subinterface
   * with the same vlan-id. This is distinct from the concept of trunk native-vlan.
   */
  public @Nullable Integer getNativeVlan() {
    return _nativeVlan;
  }

  public OspfInterfaceSettings getOspfSettings() {
    return _ospfSettings;
  }

  public @Nullable String getOutgoingFilter() {
    return _outgoingFilter;
  }

  public @Nullable List<String> getOutgoingFilterList() {
    return _outgoingFilterList;
  }

  public @Nullable String getOutgoingFilter6() {
    return _outgoingFilter6;
  }

  public @Nullable List<String> getOutgoingFilterList6() {
    return _outgoingFilterList6;
  }

  public @Nullable String getOutgoingPolicer() {
    return _outgoingPolicer;
  }

  public @Nullable String getOutgoingPolicer6() {
    return _outgoingPolicer6;
  }

  public Interface getParent() {
    return _parent;
  }

  public InterfaceAddress getPreferredAddress() {
    return _preferredAddress;
  }

  public @Nullable ConcreteInterfaceAddress6 getPreferredAddress6() {
    return _preferredAddress6;
  }

  public ConcreteInterfaceAddress getPrimaryAddress() {
    return _primaryAddress;
  }

  public @Nullable ConcreteInterfaceAddress6 getPrimaryAddress6() {
    return _primaryAddress6;
  }

  /**
   * Whether this interface is explicitly configured as primary.
   *
   * <p>Primary interfaces are used to decide IP addresses for outgoing packets. If no interface is
   * an explicit primary, Junos has rules for inferring primary.
   */
  public boolean getPrimary() {
    return _primary;
  }

  public @Nullable String getRedundantParentInterface() {
    return _redundantParentInterface;
  }

  public RoutingInstance getRoutingInstance() {
    return _routingInstance;
  }

  public @Nonnull InterfaceType getType() {
    return _type;
  }

  public Map<String, Interface> getUnits() {
    return _units;
  }

  public @Nullable InterfaceVlanTag getInnerVlanTag() {
    return _innerVlanTag;
  }

  public @Nullable InterfaceVlanTag getOuterVlanTag() {
    return _outerVlanTag;
  }

  public @Nullable Integer getVlanId() {
    return _vlanId;
  }

  public void setVlanId(@Nullable Integer vlanId) {
    _vlanId = vlanId;
  }

  public @Nonnull VlanTaggingMode getVlanTagging() {
    return _vlanTagging;
  }

  public boolean getVirtualGatewayAcceptData() {
    return _virtualGatewayAcceptData;
  }

  public @Nullable MacAddress getVirtualGatewayV4Mac() {
    return _virtualGatewayV4Mac;
  }

  public void setVlanTagging(@Nonnull VlanTaggingMode vlanTagging) {
    _vlanTagging = vlanTagging;
  }

  public SortedMap<Integer, VrrpGroup> getVrrpGroups() {
    return _vrrpGroups;
  }

  /**
   * Returns effective ISIS settings, that is, those are directly configured for the interface or
   * those inherited via "interface all" in the routing instance.
   */
  // This behavior wasn't lab tested but assumed to be identical to (lab tested) OSPF
  public @Nullable IsisInterfaceSettings getEffectiveIsisSettings() {
    return _isisSettings != null ? _isisSettings : _routingInstance.getInterfaceAllIsisSettings();
  }

  /**
   * Returns effective OSPF settings, that is, those are directly configured for the interface or
   * those inherited via "interface all" in the routing instance.
   */
  // This behavior was tested in lab. See unit test testOspfInterfaceAll in FlatJuniperGrammarTest
  public @Nullable OspfInterfaceSettings getEffectiveOspfSettings() {
    return _ospfSettings != null ? _ospfSettings : _routingInstance.getInterfaceAllOspfSettings();
  }

  public void inheritUnsetFields() {
    if (_parent == null || _inherited) {
      return;
    }
    _inherited = true;
    _parent.inheritUnsetFields();
    if (_description == null) {
      _description = _parent._description;
    }
    // A unit's MTU is a protocol MTU, which differs from its port's MTU: see getProtocolMtu.
    if (_mtu == null && !isUnit()) {
      _mtu = _parent._mtu;
    }
  }

  /**
   * Copies the values of fields associated with physical interfaces from {@code bestower} to this
   * interface.
   *
   * <p>TODO: This list is incomplete. We don't have a clean separation of which properties are
   * physical only
   */
  public void inheritUnsetPhysicalFields(Interface bestower) {
    if (!bestower._active) {
      _active = false;
    }
    if (_agg8023adInterface == null) {
      _agg8023adInterface = bestower._agg8023adInterface;
    }
    if (_description == null) {
      _description = bestower._description;
    }
    if (_lacpForceUp == null) {
      _lacpForceUp = bestower._lacpForceUp;
    }
    if (_mtu == null) {
      _mtu = bestower._mtu;
    }
    if (_nativeVlan == null) {
      _nativeVlan = bestower._nativeVlan;
    }
    if (_redundantParentInterface == null) {
      _redundantParentInterface = bestower._redundantParentInterface;
    }
  }

  /** Copies logical-unit settings from an interface range into a member interface's unit. */
  public void inheritUnsetUnitFields(Interface bestower) {
    if (_description == null) {
      _description = bestower._description;
    }
    if (bestower._ethernetSwitching != null) {
      if (_ethernetSwitching == null) {
        _ethernetSwitching = new EthernetSwitching();
      }
      if (_ethernetSwitching.getNativeVlan() == null
          && bestower._ethernetSwitching.getNativeVlan() != null) {
        _ethernetSwitching.setNativeVlan(bestower._ethernetSwitching.getNativeVlan());
      }
      if (_ethernetSwitching.getSwitchportMode() == null
          && bestower._ethernetSwitching.getSwitchportMode() != null) {
        _ethernetSwitching.setSwitchportMode(bestower._ethernetSwitching.getSwitchportMode());
      }
      if (_ethernetSwitching.getVlanMembers().isEmpty()) {
        _ethernetSwitching.getVlanMembers().addAll(bestower._ethernetSwitching.getVlanMembers());
      }
    }
    if (bestower._bridgeSwitching != null) {
      initBridgeSwitching();
      if (_bridgeSwitching.getSwitchportMode() == null
          && bestower._bridgeSwitching.getSwitchportMode() != null) {
        _bridgeSwitching.setSwitchportMode(bestower._bridgeSwitching.getSwitchportMode());
      }
      if (_bridgeSwitching.getVlanMembers().isEmpty()) {
        _bridgeSwitching.getVlanMembers().addAll(bestower._bridgeSwitching.getVlanMembers());
      }
    }
  }

  /**
   * Returns true if the interface was defined in the config. Needed to check if interface was
   * referred but not defined
   *
   * @return true if interface was defined.
   */
  public boolean isDefined() {
    return _defined;
  }

  public void set8023adInterface(String interfaceName) {
    _agg8023adInterface = interfaceName;
  }

  public void setActive(boolean active) {
    _active = active;
  }

  public void setAdditionalArpIps(Iterable<Ip> additionalArpIps) {
    _additionalArpIps = ImmutableSet.copyOf(additionalArpIps);
  }

  public void setArpPolicer(@Nullable String arpPolicer) {
    _arpPolicer = arpPolicer;
  }

  public void setBandwidth(double bandwidth) {
    _bandwidth = bandwidth;
  }

  public void setSpeedMode(@Nullable SpeedMode speedMode) {
    _speedMode = speedMode;
  }

  public void setDefined(boolean defined) {
    _defined = defined;
  }

  public void setDescription(String description) {
    _description = description;
  }

  public void setDemuxUnderlyingInterface(@Nullable String demuxUnderlyingInterface) {
    _demuxUnderlyingInterface = demuxUnderlyingInterface;
  }

  public void setDestinationAddress(@Nullable Ip destinationAddress) {
    _destinationAddress = destinationAddress;
  }

  public void setDestinationAddress6(@Nullable Ip6 destinationAddress6) {
    _destinationAddress6 = destinationAddress6;
  }

  public void setEthernetSegmentIdentifier(String ethernetSegmentIdentifier) {
    _ethernetSegmentIdentifier = ethernetSegmentIdentifier;
  }

  public void setEthernetSegmentRedundancyMode(
      EthernetSegmentRedundancyMode ethernetSegmentRedundancyMode) {
    _ethernetSegmentRedundancyMode = ethernetSegmentRedundancyMode;
  }

  public void setFamilyInet6(boolean familyInet6) {
    _familyInet6 = familyInet6;
  }

  public void setIncomingFilter(@Nullable String accessListName) {
    _incomingFilter = accessListName;
    _incomingFilterList = null;
  }

  public void setIncomingPolicer(@Nullable String incomingPolicer) {
    _incomingPolicer = incomingPolicer;
  }

  public void addIncomingFilterList(@Nonnull String accessListName) {
    _incomingFilter = null;
    if (_incomingFilterList == null) {
      _incomingFilterList = new LinkedList<>();
    }
    _incomingFilterList.add(accessListName);
  }

  public void setIncomingFilter6(@Nullable String accessListName) {
    _incomingFilter6 = accessListName;
    _incomingFilterList6 = null;
  }

  public void setIncomingPolicer6(@Nullable String incomingPolicer6) {
    _incomingPolicer6 = incomingPolicer6;
  }

  public void setInterfaceGroup(int interfaceGroup) {
    _interfaceGroup = interfaceGroup;
  }

  public void setInterfaceGroup6(int interfaceGroup6) {
    _interfaceGroup6 = interfaceGroup6;
  }

  public void addIncomingFilterList6(@Nonnull String accessListName) {
    _incomingFilter6 = null;
    if (_incomingFilterList6 == null) {
      _incomingFilterList6 = new LinkedList<>();
    }
    _incomingFilterList6.add(accessListName);
  }

  public void setIsoAddress(IsoAddress address) {
    _isoAddress = address;
  }

  public void setInnerVlanTag(@Nullable InterfaceVlanTag innerVlanTag) {
    _innerVlanTag = innerVlanTag;
  }

  public void setLacpForceUp(boolean lacpForceUp) {
    _lacpForceUp = lacpForceUp;
  }

  public void setMtu(Integer mtu) {
    _mtu = mtu;
  }

  public void setMacsecConnectivityAssociation(String macsecConnectivityAssociation) {
    _macsecConnectivityAssociation = macsecConnectivityAssociation;
  }

  public void setMultipoint(boolean multipoint) {
    _multipoint = multipoint;
  }

  public void setNativeVlan(Integer vlan) {
    _nativeVlan = vlan;
  }

  public void setOspfSettings(OspfInterfaceSettings ospfSettings) {
    _ospfSettings = ospfSettings;
  }

  public void setOuterVlanTag(@Nullable InterfaceVlanTag outerVlanTag) {
    _outerVlanTag = outerVlanTag;
  }

  public void setOutgoingFilter(@Nullable String accessListName) {
    _outgoingFilter = accessListName;
    _outgoingFilterList = null;
  }

  public void setOutgoingPolicer(@Nullable String outgoingPolicer) {
    _outgoingPolicer = outgoingPolicer;
  }

  public void addOutgoingFilterList(@Nonnull String accessListName) {
    _outgoingFilter = null;
    if (_outgoingFilterList == null) {
      _outgoingFilterList = new LinkedList<>();
    }
    _outgoingFilterList.add(accessListName);
  }

  public void setOutgoingFilter6(@Nullable String accessListName) {
    _outgoingFilter6 = accessListName;
    _outgoingFilterList6 = null;
  }

  public void setOutgoingPolicer6(@Nullable String outgoingPolicer6) {
    _outgoingPolicer6 = outgoingPolicer6;
  }

  public void addOutgoingFilterList6(@Nonnull String accessListName) {
    _outgoingFilter6 = null;
    if (_outgoingFilterList6 == null) {
      _outgoingFilterList6 = new LinkedList<>();
    }
    _outgoingFilterList6.add(accessListName);
  }

  public void setParent(Interface parent) {
    _parent = parent;
  }

  public void setPreferredAddress(InterfaceAddress address) {
    _preferredAddress = address;
  }

  public void setPreferredAddress6(@Nullable ConcreteInterfaceAddress6 address) {
    _preferredAddress6 = address;
  }

  public void setPrimaryAddress(ConcreteInterfaceAddress address) {
    _primaryAddress = address;
  }

  public void setPrimaryAddress6(@Nullable ConcreteInterfaceAddress6 address) {
    _primaryAddress6 = address;
  }

  public void setPrimary(boolean primary) {
    _primary = primary;
  }

  public void setRedundantParentInterface(@Nullable String redundantParentInterface) {
    _redundantParentInterface = redundantParentInterface;
  }

  public void setRoutingInstance(RoutingInstance routingInstance) {
    _routingInstance = routingInstance;
  }

  public void setVirtualGatewayAcceptData(boolean virtualGatewayAcceptData) {
    _virtualGatewayAcceptData = virtualGatewayAcceptData;
  }

  public void setVirtualGatewayV4Mac(@Nullable MacAddress virtualGatewayV4Mac) {
    _virtualGatewayV4Mac = virtualGatewayV4Mac;
  }

  public void setTcpMss(@Nullable Integer tcpMss) {
    _tcpMss = tcpMss;
  }

  public @Nullable Integer getTcpMss() {
    return _tcpMss;
  }

  public @Nullable Ip getTunnelDestination() {
    return _tunnelDestination;
  }

  public void setTunnelDestination(Ip tunnelDestination) {
    _tunnelDestination = tunnelDestination;
  }

  /** The routing instance in which the tunnel destination is looked up, if configured. */
  public @Nullable String getTunnelDestinationRoutingInstance() {
    return _tunnelDestinationRoutingInstance;
  }

  public void setTunnelDestinationRoutingInstance(String routingInstance) {
    _tunnelDestinationRoutingInstance = routingInstance;
  }

  public @Nullable Ip getTunnelSource() {
    return _tunnelSource;
  }

  public void setTunnelSource(Ip tunnelSource) {
    _tunnelSource = tunnelSource;
  }

  public @Nullable Ip6 getTunnelDestination6() {
    return _tunnelDestination6;
  }

  public void setTunnelDestination6(Ip6 tunnelDestination6) {
    _tunnelDestination6 = tunnelDestination6;
  }

  public @Nullable Ip6 getTunnelSource6() {
    return _tunnelSource6;
  }

  public void setTunnelSource6(Ip6 tunnelSource6) {
    _tunnelSource6 = tunnelSource6;
  }

  public boolean getTunnelTermination() {
    return _tunnelTermination;
  }

  public void setTunnelTermination(boolean tunnelTermination) {
    _tunnelTermination = tunnelTermination;
  }

  @Override
  public String toString() {
    return _name + " parent=" + _parent;
  }
}
