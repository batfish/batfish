package org.batfish.representation.juniper;

import java.io.Serializable;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.vendor_family.juniper.JuniperFamily;
import org.batfish.representation.juniper.Nat.Type;

@ParametersAreNonnullByDefault
public class LogicalSystem implements Serializable {

  public static final String GLOBAL_ADDRESS_BOOK_NAME = "global";
  public static final String MANAGEMENT_ROUTING_INSTANCE_NAME = "mgmt_junos";

  private final Map<String, AddressBook> _addressBooks;

  private final Map<String, AdminGroup> _adminGroups;

  private final Map<String, BaseApplication> _applications;

  private final Map<String, ApplicationSet> _applicationSets;

  private final @Nonnull Map<String, AsPath> _asPaths;

  private final Map<String, AsPathGroup> _asPathGroups;

  private final NavigableMap<String, JuniperAuthenticationKeyChain> _authenticationKeyChains;

  private @Nullable Accounting _accounting;

  private final Map<Integer, Boolean> _chassisFpcAutoSpeedDetection;

  private final Map<String, Integer> _chassisPicPortCounts;

  private final Map<String, Double> _chassisPicSpeeds;

  private final Map<String, Double> _chassisPicTunnelServiceBandwidths;

  private final Map<String, Integer> _chassisPortSubPortCounts;

  private final Map<String, Double> _chassisPortSpeeds;

  private final Login _login;

  private boolean _managementInstance;
  private final Map<String, MacsecConnectivityAssociation> _macsecConnectivityAssociations;
  private final Map<String, String> _macsecInterfaceConnectivityAssociations;

  private @Nullable Integer _maximumEcmp;

  private final Map<String, NamedCommunity> _namedCommunities;

  private final Map<String, ClassOfServiceInterface> _classOfServiceInterfaces;

  private boolean _defaultAddressSelection;

  private LineAction _defaultCrossZoneAction;

  private LineAction _defaultInboundAction;

  private RoutingInstance _defaultRoutingInstance;

  private NavigableSet<String> _dnsServers;

  private final NavigableSet<Ip> _dnsForwarders;

  private final Set<String> _dnsProxyInterfaces;

  private final Map<String, Integer> _dscpAliases;

  private final Map<String, Integer> _expAliases;

  private final Map<String, ForwardingClassSet> _forwardingClassSets;

  private @Nullable String _systemDefaultExpClassifier;

  private final Map<String, Integer> _ieee8021pAliases;

  private final Map<String, Integer> _inetPrecedenceAliases;

  private Evpn _evpn;

  private final Map<String, FirewallFilter> _filters;

  private final Map<String, ConcreteFirewallFilter> _filters6;

  private final Map<String, Policer> _policers;

  private final Map<String, PkiCaProfile> _pkiCaProfiles;

  private final Map<String, ConcreteFirewallFilter> _securityPolicies;

  private final SecurityForwardingOptions _securityForwardingOptions;

  private final Map<String, IkeGateway> _ikeGateways;

  private final Map<String, IkePolicy> _ikePolicies;

  private final Map<String, IkeProposal> _ikeProposals;

  private final Map<String, InterfaceRange> _interfaceRanges;

  private final Map<String, Interface> _interfaces;
  private final @Nonnull Map<String, InterfaceSet> _interfaceSets;
  private final Map<String, Zone> _interfaceZones;

  private final Map<String, IpsecPolicy> _ipsecPolicies;

  private final Map<String, IpsecProposal> _ipsecProposals;

  private final Map<String, IpsecVpn> _ipsecVpns;

  private final Map<String, Screen> _screens;

  private final JuniperFamily _jf;

  private boolean _mplsDisabled;

  private boolean _mplsNoPropagateTtl;

  private final String _name;

  private @Nullable Nat _natDestination;

  private @Nullable Nat _natSource;

  private @Nullable Nat _natStatic;
  // Keyed by interface name
  private final Map<String, Set<IpSpace>> _natProxyArp;

  private final Map<String, NtpServer> _ntpServers;

  private final Set<Integer> _ntpAuthenticationKeys;

  private final Set<Integer> _ntpTrustedKeys;

  private final Map<String, Condition> _conditions;

  private final Map<String, DampingProfile> _dampingProfiles;

  private final Map<String, PolicyStatement> _policyStatements;

  private final Map<String, PrefixList> _prefixLists;

  private final @Nonnull Map<String, RibGroup> _ribGroups;

  private @Nullable Integer _rstpBridgePriority;

  private final Map<String, RouteFilter> _routeFilters;

  private final Map<String, RoutingInstance> _routingInstances;

  private final Map<String, PrefixList> _snmpClientLists;

  private final Map<String, Srlg> _srlgs;

  private Map<String, JunosSyslogFile> _syslogFiles;

  private Map<String, JunosSyslogHost> _syslogHosts;

  private Map<String, TacplusServer> _tacplusServers;

  private Map<String, TunnelAttribute> _tunnelAttributes;

  private final Map<String, Vlan> _namedVlans;
  private final Map<Integer, VniOptions> _vniOptions;

  private @Nullable SwitchOptions _switchOptions;

  private final Set<String> _xstpInterfaceNames;
  private final Set<String> _vstpVlans;

  private final Map<String, Zone> _zones;

  public LogicalSystem(String name) {
    _name = name;
    _addressBooks = new TreeMap<>();
    // insert the implicit global address book
    _addressBooks.put(GLOBAL_ADDRESS_BOOK_NAME, new AddressBook(GLOBAL_ADDRESS_BOOK_NAME, null));
    _adminGroups = new TreeMap<>();
    _applications = new TreeMap<>();
    _applicationSets = new TreeMap<>();
    _asPaths = new TreeMap<>();
    _asPathGroups = new TreeMap<>();
    _authenticationKeyChains = new TreeMap<>();
    _chassisFpcAutoSpeedDetection = new TreeMap<>();
    _chassisPicPortCounts = new TreeMap<>();
    _chassisPicSpeeds = new TreeMap<>();
    _chassisPicTunnelServiceBandwidths = new TreeMap<>();
    _chassisPortSubPortCounts = new TreeMap<>();
    _chassisPortSpeeds = new TreeMap<>();
    _login = new Login();
    _macsecConnectivityAssociations = new TreeMap<>();
    _macsecInterfaceConnectivityAssociations = new TreeMap<>();
    _namedCommunities = new TreeMap<>();
    _classOfServiceInterfaces = new TreeMap<>();
    _defaultCrossZoneAction = LineAction.PERMIT;
    _defaultRoutingInstance = new RoutingInstance(Configuration.DEFAULT_VRF_NAME);
    _dnsServers = new TreeSet<>();
    _dnsForwarders = new TreeSet<>();
    _dnsProxyInterfaces = new TreeSet<>();
    _dscpAliases = new TreeMap<>();
    _expAliases = new TreeMap<>();
    _forwardingClassSets = new TreeMap<>();
    _ieee8021pAliases = new TreeMap<>();
    _inetPrecedenceAliases = new TreeMap<>();
    _filters = new TreeMap<>();
    _filters6 = new TreeMap<>();
    _policers = new TreeMap<>();
    _pkiCaProfiles = new TreeMap<>();
    _screens = new TreeMap<>();
    _ikeGateways = new TreeMap<>();
    _ikePolicies = new TreeMap<>();
    _ikeProposals = new TreeMap<>();
    _interfaceRanges = new TreeMap<>();
    _interfaces = new TreeMap<>();
    _interfaceSets = new TreeMap<>();
    _interfaceZones = new TreeMap<>();
    _natProxyArp = new TreeMap<>();
    _ipsecPolicies = new TreeMap<>();
    _ipsecProposals = new TreeMap<>();
    _ipsecVpns = new TreeMap<>();
    _jf = new JuniperFamily();
    _ntpServers = new TreeMap<>();
    _ntpAuthenticationKeys = new TreeSet<>();
    _ntpTrustedKeys = new TreeSet<>();
    _prefixLists = new TreeMap<>();
    _conditions = new TreeMap<>();
    _dampingProfiles = new TreeMap<>();
    _policyStatements = new TreeMap<>();
    _ribGroups = new HashMap<>();
    _routeFilters = new TreeMap<>();
    _routingInstances = new TreeMap<>();
    _routingInstances.put(Configuration.DEFAULT_VRF_NAME, _defaultRoutingInstance);
    _securityPolicies = new TreeMap<>();
    _securityForwardingOptions = new SecurityForwardingOptions();
    _snmpClientLists = new TreeMap<>();
    _srlgs = new HashMap<>();
    _syslogFiles = new TreeMap<>();
    _syslogHosts = new TreeMap<>();
    _tacplusServers = new TreeMap<>();
    _tunnelAttributes = new TreeMap<>();
    _namedVlans = new TreeMap<>();
    _vniOptions = new TreeMap<>();
    _switchOptions = new SwitchOptions();
    _xstpInterfaceNames = new TreeSet<>();
    _vstpVlans = new TreeSet<>();
    _zones = new TreeMap<>();
  }

  private void expandInterfaceRange(InterfaceRange interfaceRange) {
    for (String interfaceName : interfaceRange.getMatchingMembers(_interfaces.keySet())) {
      Interface iface = _interfaces.get(interfaceName);
      iface.inheritUnsetPhysicalFields(interfaceRange);
      iface.setDefined(interfaceRange.isDefined());
      // A member or unit that the configuration names may already be in a routing instance.
      if (iface.getRoutingInstance() == null) {
        iface.setRoutingInstance(interfaceRange.getRoutingInstance());
      }
      iface.setParent(interfaceRange.getParent());
      for (Interface rangeUnit : interfaceRange.getUnits().values()) {
        String unitName =
            interfaceName + rangeUnit.getName().substring(interfaceRange.getName().length());
        Interface unit = iface.getUnits().computeIfAbsent(unitName, Interface::new);
        unit.inheritUnsetUnitFields(rangeUnit);
        unit.setDefined(rangeUnit.isDefined());
        if (unit.getRoutingInstance() == null) {
          unit.setRoutingInstance(rangeUnit.getRoutingInstance());
        }
        unit.setParent(iface);
      }
    }
  }

  /** Inserts members of interface ranges into the interfaces */
  public void expandInterfaceRanges() {
    // First create every interface that a range names, so that a '*' member of any range covers it.
    for (InterfaceRange interfaceRange : _interfaceRanges.values()) {
      for (String interfaceName : interfaceRange.getAllMembers()) {
        _interfaces.computeIfAbsent(interfaceName, Interface::new);
      }
    }
    for (InterfaceRange interfaceRange : _interfaceRanges.values()) {
      expandInterfaceRange(interfaceRange);
    }
  }

  public Map<String, AddressBook> getAddressBooks() {
    return _addressBooks;
  }

  public Map<String, AdminGroup> getAdminGroups() {
    return _adminGroups;
  }

  public Map<String, BaseApplication> getApplications() {
    return _applications;
  }

  public Map<String, ApplicationSet> getApplicationSets() {
    return _applicationSets;
  }

  public @Nonnull Map<String, AsPath> getAsPaths() {
    return _asPaths;
  }

  public Map<String, AsPathGroup> getAsPathGroups() {
    return _asPathGroups;
  }

  public Map<String, JuniperAuthenticationKeyChain> getAuthenticationKeyChains() {
    return _authenticationKeyChains;
  }

  public @Nullable Accounting getAccounting() {
    return _accounting;
  }

  public void setAccounting(@Nullable Accounting accounting) {
    _accounting = accounting;
  }

  public Map<Integer, Boolean> getChassisFpcAutoSpeedDetection() {
    return _chassisFpcAutoSpeedDetection;
  }

  public Map<String, Integer> getChassisPicPortCounts() {
    return _chassisPicPortCounts;
  }

  public Map<String, Double> getChassisPicSpeeds() {
    return _chassisPicSpeeds;
  }

  public Map<String, Double> getChassisPicTunnelServiceBandwidths() {
    return _chassisPicTunnelServiceBandwidths;
  }

  public Map<String, Integer> getChassisPortSubPortCounts() {
    return _chassisPortSubPortCounts;
  }

  public Map<String, Double> getChassisPortSpeeds() {
    return _chassisPortSpeeds;
  }

  public Login getLogin() {
    return _login;
  }

  public Map<String, MacsecConnectivityAssociation> getMacsecConnectivityAssociations() {
    return _macsecConnectivityAssociations;
  }

  public Map<String, String> getMacsecInterfaceConnectivityAssociations() {
    return _macsecInterfaceConnectivityAssociations;
  }

  public @Nullable Integer getMaximumEcmp() {
    return _maximumEcmp;
  }

  public boolean getManagementInstance() {
    return _managementInstance;
  }

  public Map<String, NamedCommunity> getNamedCommunities() {
    return _namedCommunities;
  }

  public Map<String, ClassOfServiceInterface> getClassOfServiceInterfaces() {
    return _classOfServiceInterfaces;
  }

  public boolean getDefaultAddressSelection() {
    return _defaultAddressSelection;
  }

  public LineAction getDefaultCrossZoneAction() {
    return _defaultCrossZoneAction;
  }

  public LineAction getDefaultInboundAction() {
    return _defaultInboundAction;
  }

  public RoutingInstance getDefaultRoutingInstance() {
    return _defaultRoutingInstance;
  }

  public NavigableSet<String> getDnsServers() {
    return _dnsServers;
  }

  public NavigableSet<Ip> getDnsForwarders() {
    return _dnsForwarders;
  }

  public Set<String> getDnsProxyInterfaces() {
    return _dnsProxyInterfaces;
  }

  public Map<String, Integer> getDscpAliases() {
    return _dscpAliases;
  }

  public Map<String, Integer> getExpAliases() {
    return _expAliases;
  }

  public Map<String, ForwardingClassSet> getForwardingClassSets() {
    return _forwardingClassSets;
  }

  public @Nullable String getSystemDefaultExpClassifier() {
    return _systemDefaultExpClassifier;
  }

  public Map<String, Integer> getIeee8021pAliases() {
    return _ieee8021pAliases;
  }

  public Map<String, Integer> getInetPrecedenceAliases() {
    return _inetPrecedenceAliases;
  }

  public Evpn getEvpn() {
    return _evpn;
  }

  public Map<String, FirewallFilter> getFirewallFilters() {
    return _filters;
  }

  /** {@code firewall family inet6} filters, whose names are apart from those of other filters. */
  public Map<String, ConcreteFirewallFilter> getFirewallFilters6() {
    return _filters6;
  }

  public Map<String, Policer> getPolicers() {
    return _policers;
  }

  public Map<String, PkiCaProfile> getPkiCaProfiles() {
    return _pkiCaProfiles;
  }

  public Map<String, ConcreteFirewallFilter> getSecurityPolicies() {
    return _securityPolicies;
  }

  public SecurityForwardingOptions getSecurityForwardingOptions() {
    return _securityForwardingOptions;
  }

  public @Nonnull AddressBook getGlobalAddressBook() {
    return _addressBooks.get(GLOBAL_ADDRESS_BOOK_NAME);
  }

  public Interface getGlobalMasterInterface() {
    return _defaultRoutingInstance.getGlobalMasterInterface();
  }

  public String getHostname() {
    return _defaultRoutingInstance.getHostname();
  }

  public Map<String, Screen> getScreens() {
    return _screens;
  }

  public Map<String, IkeGateway> getIkeGateways() {
    return _ikeGateways;
  }

  public Map<String, IkePolicy> getIkePolicies() {
    return _ikePolicies;
  }

  public Map<String, IkeProposal> getIkeProposals() {
    return _ikeProposals;
  }

  public Map<String, InterfaceRange> getInterfaceRanges() {
    return _interfaceRanges;
  }

  public Map<String, Interface> getInterfaces() {
    return _interfaces;
  }

  public @Nonnull Map<String, InterfaceSet> getInterfaceSets() {
    return _interfaceSets;
  }

  public Map<String, Zone> getInterfaceZones() {
    return _interfaceZones;
  }

  public Map<String, IpsecPolicy> getIpsecPolicies() {
    return _ipsecPolicies;
  }

  public Map<String, IpsecProposal> getIpsecProposals() {
    return _ipsecProposals;
  }

  public Map<String, IpsecVpn> getIpsecVpns() {
    return _ipsecVpns;
  }

  public JuniperFamily getJf() {
    return _jf;
  }

  public boolean getMplsDisabled() {
    return _mplsDisabled;
  }

  public boolean getMplsNoPropagateTtl() {
    return _mplsNoPropagateTtl;
  }

  public @Nonnull String getName() {
    return _name;
  }

  public SwitchOptions getOrInitSwitchOptions() {
    if (_switchOptions == null) {
      _switchOptions = new SwitchOptions();
    }
    return _switchOptions;
  }

  /** Addresses for which {@code security nat proxy-arp} answers ARP, keyed by interface name. */
  public @Nonnull Map<String, Set<IpSpace>> getNatProxyArp() {
    return _natProxyArp;
  }

  public Nat getNatDestination() {
    return _natDestination;
  }

  public Nat getNatSource() {
    return _natSource;
  }

  public Nat getNatStatic() {
    return _natStatic;
  }

  public @Nonnull Map<String, NtpServer> getNtpServers() {
    return _ntpServers;
  }

  public @Nonnull Set<Integer> getNtpAuthenticationKeys() {
    return _ntpAuthenticationKeys;
  }

  public @Nonnull Set<Integer> getNtpTrustedKeys() {
    return _ntpTrustedKeys;
  }

  public Nat getOrCreateNat(Nat.Type natType) {
    return switch (natType) {
      case DESTINATION -> {
        if (_natDestination == null) {
          _natDestination = new Nat(Type.DESTINATION);
        }
        yield _natDestination;
      }
      case SOURCE -> {
        if (_natSource == null) {
          _natSource = new Nat(Type.SOURCE);
        }
        yield _natSource;
      }
      case STATIC -> {
        if (_natStatic == null) {
          _natStatic = new Nat(Type.STATIC);
        }
        yield _natStatic;
      }
    };
  }

  public @Nonnull Srlg getOrCreateSrlg(String name) {
    return _srlgs.computeIfAbsent(name, Srlg::new);
  }

  public Map<String, Srlg> getSrlgs() {
    return Collections.unmodifiableMap(_srlgs);
  }

  public Zone getOrCreateZone(String zoneName) {
    if (!_zones.containsKey(zoneName)) {
      Zone zone = new Zone(zoneName, getGlobalAddressBook());
      _securityPolicies.put(zone.getInboundFilter().getName(), zone.getInboundFilter());
      _zones.put(zoneName, zone);
    }
    return _zones.get(zoneName);
  }

  public @Nonnull Map<String, Condition> getConditions() {
    return _conditions;
  }

  public @Nonnull Map<String, DampingProfile> getDampingProfiles() {
    return _dampingProfiles;
  }

  public Map<String, PolicyStatement> getPolicyStatements() {
    return _policyStatements;
  }

  public Map<String, PrefixList> getPrefixLists() {
    return _prefixLists;
  }

  public @Nonnull Map<String, RibGroup> getRibGroups() {
    return _ribGroups;
  }

  public @Nullable Integer getRstpBridgePriority() {
    return _rstpBridgePriority;
  }

  public Map<String, RouteFilter> getRouteFilters() {
    return _routeFilters;
  }

  public Map<String, RoutingInstance> getRoutingInstances() {
    return _routingInstances;
  }

  public Map<String, PrefixList> getSnmpClientLists() {
    return _snmpClientLists;
  }

  public Map<String, JunosSyslogFile> getSyslogFiles() {
    return _syslogFiles;
  }

  public Map<String, JunosSyslogHost> getSyslogHosts() {
    return _syslogHosts;
  }

  public Map<String, TacplusServer> getTacplusServers() {
    return _tacplusServers;
  }

  public Map<String, TunnelAttribute> getTunnelAttributes() {
    return _tunnelAttributes;
  }

  public Map<String, Vlan> getNamedVlans() {
    return _namedVlans;
  }

  public Map<Integer, VniOptions> getVniOptions() {
    return _vniOptions;
  }

  public SwitchOptions getSwitchOptions() {
    return _switchOptions;
  }

  public @Nonnull Set<String> getXstpInterfaceNames() {
    return _xstpInterfaceNames;
  }

  public @Nonnull Set<String> getVstpVlans() {
    return _vstpVlans;
  }

  public Map<String, Zone> getZones() {
    return _zones;
  }

  public void setDefaultAddressSelection(boolean defaultAddressSelection) {
    _defaultAddressSelection = defaultAddressSelection;
  }

  public void setDefaultCrossZoneAction(LineAction defaultCrossZoneAction) {
    _defaultCrossZoneAction = defaultCrossZoneAction;
  }

  public void setDefaultInboundAction(LineAction defaultInboundAction) {
    _defaultInboundAction = defaultInboundAction;
  }

  public void setManagementInstance(boolean managementInstance) {
    _managementInstance = managementInstance;
  }

  public void setMaximumEcmp(@Nullable Integer maximumEcmp) {
    _maximumEcmp = maximumEcmp;
  }

  public void setDefaultRoutingInstance(RoutingInstance defaultRoutingInstance) {
    _defaultRoutingInstance = defaultRoutingInstance;
  }

  public void setEvpn(Evpn evpn) {
    _evpn = evpn;
  }

  public void setMplsDisabled(boolean mplsDisabled) {
    _mplsDisabled = mplsDisabled;
  }

  public void setMplsNoPropagateTtl(boolean mplsNoPropagateTtl) {
    _mplsNoPropagateTtl = mplsNoPropagateTtl;
  }

  public void setHostname(String hostname) {
    _defaultRoutingInstance.setHostname(hostname);
  }

  public void setSystemDefaultExpClassifier(@Nullable String systemDefaultExpClassifier) {
    _systemDefaultExpClassifier = systemDefaultExpClassifier;
  }

  public void setNatDestination(Nat natDestination) {
    _natDestination = natDestination;
  }

  public void setNatSource(Nat natSource) {
    _natSource = natSource;
  }

  public void setNatStatic(Nat natStatic) {
    _natStatic = natStatic;
  }

  public void setRstpBridgePriority(int rstpBridgePriority) {
    _rstpBridgePriority = rstpBridgePriority;
  }

  public void setSyslogFiles(Map<String, JunosSyslogFile> syslogFiles) {
    _syslogFiles = syslogFiles;
  }

  public void setSyslogHosts(Map<String, JunosSyslogHost> syslogHosts) {
    _syslogHosts = syslogHosts;
  }
}
