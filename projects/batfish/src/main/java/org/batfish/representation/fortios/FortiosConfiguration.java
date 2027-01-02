package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;
import static org.batfish.representation.fortios.FortiosBgpConversions.convertBgp;
import static org.batfish.representation.fortios.FortiosBgpConversions.convertRouteMap;
import static org.batfish.representation.fortios.FortiosIpsecConversions.convertIpsec;
import static org.batfish.representation.fortios.FortiosOspfConversions.convertOspf;
import static org.batfish.representation.fortios.FortiosPolicyConversions.computeOutgoingFilterName;
import static org.batfish.representation.fortios.FortiosPolicyConversions.convertPolicies;
import static org.batfish.representation.fortios.FortiosPolicyConversions.generateCrossZoneFilters;
import static org.batfish.representation.fortios.FortiosPolicyConversions.generateOutgoingFilters;
import static org.batfish.representation.fortios.FortiosPolicyConversions.getZonesAndUnzonedInterfaces;
import static org.batfish.representation.fortios.FortiosPolicyConversions.toIpSpace;
import static org.batfish.representation.fortios.FortiosPolicyConversions.toIpSpaceMetadata;
import static org.batfish.representation.fortios.FortiosPolicyConversions.toMatchExpr;
import static org.batfish.representation.fortios.FortiosRouteConversions.convertStaticRoutes;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.VendorConversionException;
import org.batfish.common.Warnings;
import org.batfish.datamodel.AclLine;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.DeviceModel;
import org.batfish.datamodel.Interface.Dependency;
import org.batfish.datamodel.Interface.DependencyType;
import org.batfish.datamodel.InterfaceAddress;
import org.batfish.datamodel.InterfaceType;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.RouteFilterLine;
import org.batfish.datamodel.RouteFilterList;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.collections.InsertOrderedMap;
import org.batfish.representation.fortios.Interface.Type;
import org.batfish.vendor.VendorConfiguration;
import org.batfish.vendor.VendorStructureId;

public class FortiosConfiguration extends VendorConfiguration {

  /** The VDOM of configuration outside any VDOM, and of a device without VDOMs. */
  public static final String DEFAULT_VDOM = "root";

  public FortiosConfiguration() {
    _accessLists = new HashMap<>();
    _addresses = new HashMap<>();
    _addrgrps = new HashMap<>();
    _address6s = new HashMap<>();
    _addrgrp6s = new HashMap<>();
    _vips = new HashMap<>();
    _interfaces = new HashMap<>();
    _internetServiceNames = new HashMap<>();
    _ipsecPhase1Interfaces = new HashMap<>();
    _ipsecPhase2Interfaces = new HashMap<>();
    _policies = new InsertOrderedMap<>();
    _prefixLists = new HashMap<>();
    _renameableObjects = new HashMap<>();
    _replacemsgs = new HashMap<>();
    _routeMaps = new HashMap<>();
    _services = new HashMap<>();
    _serviceGroups = new HashMap<>();
    _sdwans = new HashMap<>();
    _staticRoutes = new HashMap<>();
    _zones = new HashMap<>();
  }

  @Override
  public String getHostname() {
    return _hostname;
  }

  @Override
  public void setHostname(String hostname) {
    _hostname = hostname.toLowerCase();
    _rawHostname = hostname;
  }

  @Override
  public void setVendor(ConfigurationFormat format) {}

  @Override
  public List<Configuration> toVendorIndependentConfigurations() throws VendorConversionException {
    return ImmutableList.of(toVendorIndependentConfiguration());
  }

  public @Nonnull Map<String, AccessList> getAccessLists() {
    return _accessLists;
  }

  /** {@link #computeVdomObjectName name} -> address */
  public @Nonnull Map<String, Address> getAddresses() {
    return _addresses;
  }

  /** {@link #computeVdomObjectName name} -> addrgrp */
  public @Nonnull Map<String, Addrgrp> getAddrgrps() {
    return _addrgrps;
  }

  /** {@link #computeVdomObjectName name} -> address6 */
  public @Nonnull Map<String, Address6> getAddress6s() {
    return _address6s;
  }

  /** {@link #computeVdomObjectName name} -> addrgrp6 */
  public @Nonnull Map<String, Addrgrp> getAddrgrp6s() {
    return _addrgrp6s;
  }

  /** {@link #computeVdomObjectName name} -> virtual IP */
  public @Nonnull Map<String, Vip> getVips() {
    return _vips;
  }

  public @Nullable BgpProcess getBgpProcess() {
    return _bgpProcess;
  }

  public @Nonnull Map<String, Interface> getInterfaces() {
    return _interfaces;
  }

  /** name -> internet-service-name */
  public @Nonnull Map<String, InternetServiceName> getInternetServiceNames() {
    return _internetServiceNames;
  }

  /** name -> vpn ipsec phase1-interface */
  public @Nonnull Map<String, IpsecPhase1Interface> getIpsecPhase1Interfaces() {
    return _ipsecPhase1Interfaces;
  }

  /** name -> vpn ipsec phase2-interface */
  public @Nonnull Map<String, IpsecPhase2Interface> getIpsecPhase2Interfaces() {
    return _ipsecPhase2Interfaces;
  }

  /** name -> policy */
  public @Nonnull InsertOrderedMap<String, Policy> getPolicies() {
    return _policies;
  }

  /** name -> prefix-list */
  public @Nonnull Map<String, PrefixList> getPrefixLists() {
    return _prefixLists;
  }

  /** majorType -> minorType -> replacemsg config */
  public @Nonnull Map<String, Map<String, Replacemsg>> getReplacemsgs() {
    return _replacemsgs;
  }

  /** UUID -> renameable object */
  public @Nonnull Map<BatfishUUID, FortiosRenameableObject> getRenameableObjects() {
    return _renameableObjects;
  }

  /** name -> route-map */
  public @Nonnull Map<String, RouteMap> getRouteMaps() {
    return _routeMaps;
  }

  /** {@link #computeVdomObjectName name} -> service */
  public @Nonnull Map<String, Service> getServices() {
    return _services;
  }

  /** {@link #computeVdomObjectName name} -> service group */
  public @Nonnull Map<String, ServiceGroup> getServiceGroups() {
    return _serviceGroups;
  }

  /** VDOM name -> SD-WAN configuration */
  public @Nonnull Map<String, Sdwan> getSdwans() {
    return _sdwans;
  }

  /** route seq num -> static route */
  public @Nonnull Map<String, Map<String, StaticRoute>> getStaticRoutes() {
    return _staticRoutes;
  }

  /** name -> zone */
  public @Nonnull Map<String, Zone> getZones() {
    return _zones;
  }

  public @Nullable OspfProcess getOspfProcess() {
    return _ospfProcess;
  }

  /** Initializes configuration's {@link OspfProcess} if it isn't already initialized */
  public void initOspfProcess() {
    if (_ospfProcess == null) {
      _ospfProcess = new OspfProcess();
    }
  }

  /** Initializes configuration's {@link BgpProcess} if it isn't already initialized */
  public void initBgpProcess() {
    if (_bgpProcess == null) {
      _bgpProcess = new BgpProcess();
    }
  }

  private String _hostname;
  private String _rawHostname;
  private final @Nonnull Map<String, AccessList> _accessLists;
  private final @Nonnull Map<String, Address> _addresses;
  private final @Nonnull Map<String, Addrgrp> _addrgrps;
  private final @Nonnull Map<String, Address6> _address6s;
  private final @Nonnull Map<String, Addrgrp> _addrgrp6s;
  private final @Nonnull Map<String, Vip> _vips;
  private final @Nonnull Map<String, Interface> _interfaces;
  private final @Nonnull Map<String, InternetServiceName> _internetServiceNames;
  private final @Nonnull Map<String, IpsecPhase1Interface> _ipsecPhase1Interfaces;
  private final @Nonnull Map<String, IpsecPhase2Interface> _ipsecPhase2Interfaces;
  // Note: using InsertOrderedMap to preserve insertion order and permit reordering policies
  private final @Nonnull InsertOrderedMap<String, Policy> _policies;
  private final @Nonnull Map<String, PrefixList> _prefixLists;
  private final @Nonnull Map<BatfishUUID, FortiosRenameableObject> _renameableObjects;
  private final @Nonnull Map<String, Map<String, Replacemsg>> _replacemsgs;
  private final @Nonnull Map<String, RouteMap> _routeMaps;
  private final @Nonnull Map<String, Service> _services;
  private final @Nonnull Map<String, ServiceGroup> _serviceGroups;
  private final @Nonnull Map<String, Sdwan> _sdwans;
  private final @Nonnull Map<String, Map<String, StaticRoute>> _staticRoutes;
  private final @Nonnull Map<String, Zone> _zones;

  private @Nullable BgpProcess _bgpProcess;
  private @Nullable OspfProcess _ospfProcess;

  private @Nonnull Configuration toVendorIndependentConfiguration() {
    Configuration c = new Configuration(_hostname, ConfigurationFormat.FORTIOS);
    c.setHumanName(_rawHostname);
    c.setDeviceModel(DeviceModel.FORTIOS_UNSPECIFIED);
    // TODO: verify
    c.setDefaultCrossZoneAction(LineAction.DENY);
    // TODO: verify
    c.setDefaultInboundAction(LineAction.DENY);

    // Convert addresses
    _addresses.values().forEach(address -> addIpSpaceForAddress(c, address, _w, _filename));
    _addrgrps.values().forEach(addrgrp -> addIpSpaceForAddrgrp(c, addrgrp, _w, _filename));

    // Convert policies. Must happen after c._ipSpaces is populated (addresses are converted)
    // Convert each policy to an AclLine
    Map<String, AclLine> convertedPolicies = getConvertedPolicies(c.getIpSpaces().keySet());
    // An SD-WAN zone may have no members, in which case no traffic enters or leaves it
    List<Zone> zones =
        _zones.values().stream()
            .filter(zone -> !zone.getInterface().isEmpty())
            .collect(ImmutableList.toImmutableList());
    // Identify the structures for which cross-zone filters are needed (zones and unzoned ifaces)
    List<InterfaceOrZone> zonesAndUnzonedInterfaces =
        getZonesAndUnzonedInterfaces(zones, _interfaces.values());
    // Generate a cross-zone filter (IpAccessList) for every pair of structures that need them
    generateCrossZoneFilters(zonesAndUnzonedInterfaces, convertedPolicies, this, c);
    // Generate an outgoing IpAccessList for every zone and every unzoned interface
    generateOutgoingFilters(zonesAndUnzonedInterfaces, c);

    // Convert interfaces. Must happen after converting policies
    _interfaces.values().forEach(iface -> convertInterface(iface, c));

    // Convert IPsec tunnels. Must happen after interface conversion
    convertIpsec(this, c, _w);

    // Convert zones
    c.setZones(
        zones.stream()
            .collect(
                ImmutableMap.toImmutableMap(Zone::getName, FortiosConfiguration::convertZone)));

    // Convert access-lists
    _accessLists.forEach((name, accessList) ->
        c.getRouteFilterLists().put(name, convertAccessList(accessList, _filename)));

    // Convert prefix-lists. Extraction ensures no access-list has the same name.
    _prefixLists.forEach((name, prefixList) -> {
      assert !c.getRouteFilterLists().containsKey(name);
      c.getRouteFilterLists().put(name, convertPrefixList(prefixList, _filename));
    });

    // Convert route-maps. Must happen after access-list and prefix-list conversion
    _routeMaps.values().forEach(routeMap -> convertRouteMap(routeMap, c, _w));

    // Convert BGP. Must happen after interface conversion
    if (_bgpProcess != null) {
      convertBgp(_bgpProcess, c, _w);
    }

    // Convert OSPF. Must happen after interface and route-map conversion
    if (_ospfProcess != null) {
      convertOspf(_ospfProcess, c, _w);
    }

    // Convert static routes. Must happen after all VRFs are created (interfaces must be
    // converted).
    _staticRoutes.forEach((vdom, routes) -> convertVdomStaticRoutes(vdom, routes.values(), c));

    // Count structure references
    markConcreteStructure(FortiosStructureType.ROUTE_MAP);
    markConcreteStructure(FortiosStructureType.ADDRESS);
    markConcreteStructure(FortiosStructureType.ADDRGRP);
    markConcreteStructure(FortiosStructureType.ADDRESS6);
    markConcreteStructure(FortiosStructureType.ADDRGRP6);
    markConcreteStructure(FortiosStructureType.VIP);
    markConcreteStructure(FortiosStructureType.SERVICE_CUSTOM);
    markConcreteStructure(FortiosStructureType.SERVICE_GROUP);
    markConcreteStructure(FortiosStructureType.INTERFACE);
    markConcreteStructure(FortiosStructureType.ZONE);
    markConcreteStructure(FortiosStructureType.ACCESS_LIST);
    markConcreteStructure(FortiosStructureType.PREFIX_LIST);
    markConcreteStructure(FortiosStructureType.POLICY);
    return c;
  }

  /**
   * Adds the static routes of a VDOM to its VRFs. A blackhole route is in the VRF it is configured
   * with. Any other route is in the VRF of its device.
   */
  private void convertVdomStaticRoutes(
      String vdom, Collection<StaticRoute> routes, Configuration c) {
    List<StaticRoute> expandedRoutes =
        routes.stream()
            .flatMap(route -> expandSdwanZoneRoute(route, _sdwans.get(vdom)))
            .collect(ImmutableList.toImmutableList());
    for (StaticRoute route : expandedRoutes) {
      Set<org.batfish.datamodel.StaticRoute> viRoutes =
          convertStaticRoutes(ImmutableList.of(route), _ipsecPhase1Interfaces);
      if (viRoutes.isEmpty()) {
        continue;
      }
      Vrf vrf;
      if (route.getBlackholeEffective()) {
        // The VRF of a blackhole route need not have an interface.
        vrf =
            c.getVrfs()
                .computeIfAbsent(
                    computeVrfName(vdom, route.getVrfEffective()),
                    name -> Vrf.builder().setName(name).build());
      } else {
        Interface device = _interfaces.get(route.getDevice());
        vrf =
            device == null || device.getVdom() == null
                ? null
                : c.getVrfs().get(computeVrfName(device.getVdom(), device.getVrfEffective()));
        if (vrf == null) {
          // Device was not converted
          continue;
        }
      }
      vrf.setStaticRoutes(
          ImmutableSortedSet.<org.batfish.datamodel.StaticRoute>naturalOrder()
              .addAll(vrf.getStaticRoutes())
              .addAll(viRoutes)
              .build());
    }
  }

  /**
   * A route on SD-WAN zones is a route through each enabled member of those zones, to the member's
   * gateway. Returns other routes unchanged.
   */
  private static @Nonnull Stream<StaticRoute> expandSdwanZoneRoute(
      StaticRoute route, @Nullable Sdwan sdwan) {
    if (route.getSdwanZones().isEmpty() || route.getBlackholeEffective()) {
      return Stream.of(route);
    } else if (sdwan == null || !sdwan.getStatusEffective()) {
      return Stream.of();
    }
    return sdwan.getMembers().values().stream()
        .filter(SdwanMember::getStatusEffective)
        .filter(member -> route.getSdwanZones().contains(member.getZoneEffective()))
        .map(member -> {
          StaticRoute memberRoute = SerializationUtils.clone(route);
          memberRoute.setDevice(member.getInterface());
          memberRoute.setGateway(member.getGateway());
          return memberRoute;
        });
  }

  @VisibleForTesting
  public @Nonnull Map<String, AclLine> getConvertedPolicies(Set<String> viIpSpaces) {
    Stream<Service> services = _services.values().stream();
    Stream<ServiceGroup> serviceGroups = _serviceGroups.values().stream();
    Map<String, ServiceGroupMember> serviceGroupMembers =
        Stream.concat(services, serviceGroups)
            .collect(ImmutableMap.toImmutableMap(ServiceGroupMember::getName, Function.identity()));
    Map<String, AclLineMatchExpr> convertedServices =
        serviceGroupMembers.values().stream()
            .collect(
                ImmutableMap.toImmutableMap(
                    ServiceGroupMember::getName,
                    sgm -> toMatchExpr(sgm, serviceGroupMembers, _filename)));

    Map<String, AddrgrpMember> addrgrpMembers =
        Stream.concat(_addresses.values().stream(), _addrgrps.values().stream())
            .collect(ImmutableMap.toImmutableMap(AddrgrpMember::getName, Function.identity()));

    Map<String, AclLineMatchExpr> convertedVips =
        _vips.values().stream()
            .collect(
                ImmutableMap.toImmutableMap(Vip::getName, vip -> toMatchExpr(vip, _filename, _w)));

    // Convert each policy to an AclLine
    return convertPolicies(
        _policies,
        convertedServices,
        addrgrpMembers,
        viIpSpaces,
        convertedVips,
        _vips,
        _filename,
        _w);
  }

  private void convertInterface(Interface iface, Configuration c) {
    InterfaceType type = toViType(iface.getTypeEffective());
    if (type == null) {
      _w.redFlagf(
          "Interface %s has unsupported type %s and will not be converted",
          iface.getName(), iface.getTypeEffective());
      return;
    }
    String vdom = iface.getVdom();
    assert vdom != null; // An interface with no VDOM set should fail in extraction
    String vrfName = computeVrfName(vdom, iface.getVrfEffective());
    // Referencing a VRF in an interface implicitly creates it
    Vrf vrf = c.getVrfs().computeIfAbsent(vrfName, name -> Vrf.builder().setName(name).build());
    org.batfish.datamodel.Interface.Builder viIface =
        org.batfish.datamodel.Interface.builder()
            .setOwner(c)
            .setName(iface.getName())
            .setVrf(vrf)
            .setDescription(iface.getDescription())
            .setAdminUp(iface.getStatusEffective())
            .setMtu(iface.getMtuEffective())
            .setSpeed(toSpeed(iface.getSpeedEffective()))
            .setBandwidth(toSpeed(iface.getSpeedEffective()))
            .setType(type);

    List<InterfaceAddress> secondaryAddresses =
        iface.getSecondaryIpEffective()
            ? iface.getSecondaryip().values().stream()
                .map(SecondaryIp::getIp)
                .filter(Objects::nonNull)
                .collect(ImmutableList.toImmutableList())
            : ImmutableList.of();
    viIface.setAddresses(iface.getIp(), secondaryAddresses);

    if (iface.getTypeEffective() == Type.VLAN) {
      // Handled by extraction
      assert iface.getVlanid() != null && iface.getInterface() != null;

      viIface.setEncapsulationVlan(iface.getVlanid());
    }

    if (iface.getInterface() != null) {
      viIface.setDependencies(
          ImmutableSet.of(new Dependency(iface.getInterface(), DependencyType.BIND)));
    }

    Set<String> members = iface.getMembers();
    if (!members.isEmpty()) {
      // AGGREGATE and REDUNDANT
      viIface.setDependencies(
          members.stream()
              .map(member -> new Dependency(member, DependencyType.AGGREGATE))
              .collect(ImmutableSet.toImmutableSet()));
    }

    // TODO Is this the right VI field for interface alias?
    Optional.ofNullable(iface.getAlias())
        .ifPresent(alias -> viIface.setDeclaredNames(ImmutableList.of(iface.getAlias())));
    InterfaceOrZone parentIfaceOrZone = findParentInterfaceOrZone(iface);
    if (parentIfaceOrZone instanceof Zone) {
      viIface.setZoneName(parentIfaceOrZone.getName());
    }
    // TODO Check whether FortiOS should use outgoing filter or outgoing original flow filter (i.e.
    //  whether policies act on post-NAT or original flows)
    String outgoingFilterName = computeOutgoingFilterName(parentIfaceOrZone);
    viIface.setOutgoingFilter(c.getIpAccessLists().get(outgoingFilterName));
    viIface.build();
  }

  /** Convert interface speed setting into bits per second. */
  private static double toSpeed(Interface.Speed speed) {
    return switch (speed) {
      case TEN_FULL, TEN_HALF -> 10e6;
      case HUNDRED_FULL, HUNDRED_HALF -> 100e6;
      case THOUSAND_FULL, THOUSAND_HALF -> 1000e6;
      case TEN_THOUSAND_FULL, TEN_THOUSAND_HALF -> 10000e6;
      case HUNDRED_GFULL, HUNDRED_GHALF -> 100e9;
      case AUTO ->
          // Assume 10Gbps default
          10000e6;
    };
  }

  /**
   * Returns the {@link Zone} that contains the given {@code iface}, or {@code iface} itself if it
   * doesn't belong to a zone.
   */
  private @Nonnull InterfaceOrZone findParentInterfaceOrZone(Interface iface) {
    // extraction guarantees no interface is owned by more than one zone
    return _zones.values().stream()
        .filter(zone -> zone.getInterface().contains(iface.getName()))
        .map(InterfaceOrZone.class::cast)
        .findAny()
        .orElse(iface);
  }

  private @Nullable InterfaceType toViType(Interface.Type vsType) {
    return switch (vsType) {
      case AGGREGATE -> InterfaceType.AGGREGATED;
      case LOOPBACK -> InterfaceType.LOOPBACK;
      case PHYSICAL -> InterfaceType.PHYSICAL;
      case REDUNDANT -> InterfaceType.REDUNDANT;
      case TUNNEL -> InterfaceType.TUNNEL;
      case VLAN -> InterfaceType.LOGICAL;
      // TODO Support this type
      case WL_MESH,
          // TODO Support this type
          EMAC_VLAN ->
          null;
    };
  }

  /**
   * Converts an access-list to a {@link RouteFilterList}. FortiOS applies rules in rule number
   * order, not configuration order.
   */
  @VisibleForTesting
  static @Nonnull RouteFilterList convertAccessList(
      AccessList accessList, String vendorConfigFilename) {
    List<RouteFilterLine> lines =
        accessList.getRules().values().stream()
            .sorted(Comparator.comparingLong(rule -> Long.parseLong(rule.getNumber())))
            .map(rule -> {
              LineAction action =
                  rule.getActionEffective() == AccessListRule.Action.PERMIT
                      ? LineAction.PERMIT
                      : LineAction.DENY;
              if (rule.getPrefix() != null) {
                int prefixLength = rule.getPrefix().getPrefixLength();
                SubRange lengthRange =
                    rule.getExactMatchEffective()
                        ? SubRange.singleton(prefixLength)
                        : new SubRange(prefixLength, Prefix.MAX_PREFIX_LENGTH);
                return new RouteFilterLine(action, rule.getPrefix(), lengthRange);
              } else {
                assert rule.getWildcard() != null;
                // Can match network of any length as long as the IP matches the wildcard
                return new RouteFilterLine(
                    action, rule.getWildcard(), new SubRange(0, Prefix.MAX_PREFIX_LENGTH));
              }
            })
            .collect(ImmutableList.toImmutableList());
    return new RouteFilterList(
        accessList.getName(),
        lines,
        new VendorStructureId(
            vendorConfigFilename,
            FortiosStructureType.ACCESS_LIST.getDescription(),
            accessList.getName()));
  }

  /**
   * Converts a prefix-list to a {@link RouteFilterList}. FortiOS evaluates rules in rule number
   * order, not configuration order. A rule with neither ge nor le matches its prefix exactly.
   * Otherwise it matches lengths from ge (or the prefix length) to le (or 32). A rule with {@code
   * set prefix any} matches every route.
   */
  private static @Nonnull RouteFilterList convertPrefixList(
      PrefixList prefixList, String vendorConfigFilename) {
    List<RouteFilterLine> lines =
        prefixList.getRules().values().stream()
            .sorted(Comparator.comparingLong(rule -> Long.parseLong(rule.getNumber())))
            .map(FortiosConfiguration::convertPrefixListRule)
            .collect(ImmutableList.toImmutableList());
    return new RouteFilterList(
        prefixList.getName(),
        lines,
        new VendorStructureId(
            vendorConfigFilename,
            FortiosStructureType.PREFIX_LIST.getDescription(),
            prefixList.getName()));
  }

  private static @Nonnull RouteFilterLine convertPrefixListRule(PrefixListRule rule) {
    LineAction action =
        rule.getActionEffective() == PrefixListRule.Action.PERMIT
            ? LineAction.PERMIT
            : LineAction.DENY;
    if (rule.getAny()) {
      return new RouteFilterLine(action, Prefix.ZERO, new SubRange(0, Prefix.MAX_PREFIX_LENGTH));
    }
    Prefix prefix = rule.getPrefix();
    assert prefix != null; // guaranteed by extraction
    int prefixLength = prefix.getPrefixLength();
    Integer ge = rule.getGe();
    Integer le = rule.getLe();
    // Extraction guarantees prefix length < ge <= le
    int low = firstNonNull(ge, prefixLength);
    int high = le != null ? le : ge != null ? Prefix.MAX_PREFIX_LENGTH : prefixLength;
    return new RouteFilterLine(action, prefix, new SubRange(low, high));
  }

  private static @Nonnull org.batfish.datamodel.Zone convertZone(Zone zone) {
    org.batfish.datamodel.Zone viZone = new org.batfish.datamodel.Zone(zone.getName());
    viZone.setInterfaces(zone.getInterface());
    return viZone;
  }

  /** Computes the VI name for a VRF in the given VDOM with the given VRF number. */
  @VisibleForTesting
  public static @Nonnull String computeVrfName(String vdom, int vrf) {
    return vdom + VRF_NAME_SEPARATOR + vrf;
  }

  /**
   * Computes the name of an object that each VDOM configures for itself, so that objects of
   * different VDOMs can have the same configured name. Objects in the default VDOM keep their
   * configured name.
   */
  public static @Nonnull String computeVdomObjectName(String vdom, String name) {
    return vdom.equals(DEFAULT_VDOM) ? name : vdom + "~" + name;
  }

  /** Separates the VDOM from the VRF number in a VI VRF name. */
  private static final String VRF_NAME_SEPARATOR = ":";

  private static void addIpSpaceForAddress(
      Configuration c, Address address, Warnings w, String filename) {
    c.getIpSpaces().put(address.getName(), toIpSpace(address, w));
    c.getIpSpaceMetadata().put(address.getName(), toIpSpaceMetadata(address, filename));
  }

  private static void addIpSpaceForAddrgrp(
      Configuration c, Addrgrp addrgrp, Warnings w, String filename) {
    c.getIpSpaces().put(addrgrp.getName(), toIpSpace(addrgrp, w));
    c.getIpSpaceMetadata().put(addrgrp.getName(), toIpSpaceMetadata(addrgrp, filename));
  }
}
