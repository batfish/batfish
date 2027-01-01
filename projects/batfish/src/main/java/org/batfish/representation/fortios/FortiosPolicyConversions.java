package org.batfish.representation.fortios;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkState;
import static org.batfish.datamodel.ExprAclLine.accepting;
import static org.batfish.datamodel.ExprAclLine.rejecting;
import static org.batfish.datamodel.acl.AclLineMatchExprs.ORIGINATING_FROM_DEVICE;
import static org.batfish.datamodel.acl.AclLineMatchExprs.TRUE;
import static org.batfish.datamodel.acl.AclLineMatchExprs.and;
import static org.batfish.datamodel.acl.AclLineMatchExprs.deniedByAcl;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchDstPort;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchIcmpCode;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchIcmpType;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchIpProtocol;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchSrcInterface;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchSrcPort;
import static org.batfish.datamodel.acl.AclLineMatchExprs.not;
import static org.batfish.datamodel.acl.AclLineMatchExprs.or;
import static org.batfish.datamodel.acl.AclLineMatchExprs.permittedByAcl;
import static org.batfish.representation.fortios.FortiosTraceElementCreators.matchPolicyTraceElement;
import static org.batfish.representation.fortios.FortiosTraceElementCreators.matchServiceGroupTraceElement;
import static org.batfish.representation.fortios.FortiosTraceElementCreators.matchServiceTraceElement;
import static org.batfish.representation.fortios.FortiosTraceElementCreators.matchVipTraceElement;
import static org.batfish.representation.fortios.FortiosTraceElementCreators.zoneToZoneDefaultTraceElement;
import static org.batfish.representation.fortios.InterfaceOrZoneUtils.getDefaultIntrazoneAction;
import static org.batfish.representation.fortios.InterfaceOrZoneUtils.getIncludedInterfaces;
import static org.batfish.representation.fortios.InterfaceOrZoneUtils.policyMatchesFrom;
import static org.batfish.representation.fortios.InterfaceOrZoneUtils.policyMatchesTo;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Strings;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Maps;
import com.google.common.collect.Range;
import com.google.common.collect.Sets;
import com.google.common.collect.Streams;
import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.common.Warnings;
import org.batfish.datamodel.AclIpSpace;
import org.batfish.datamodel.AclLine;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.EmptyIpSpace;
import org.batfish.datamodel.ExprAclLine;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.IpRange;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.IpSpaceMetadata;
import org.batfish.datamodel.IpSpaceReference;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.Names;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.TraceElement;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.AclLineMatchExprs;
import org.batfish.datamodel.acl.AndMatchExpr;
import org.batfish.datamodel.acl.FalseExpr;
import org.batfish.datamodel.acl.MatchSrcInterface;
import org.batfish.vendor.VendorStructureId;

/** Helper functions for generating VI ACLs for {@link FortiosConfiguration}. */
public final class FortiosPolicyConversions {
  /**
   * Generates an {@link IpAccessList} for each zone or interface in {@code
   * zonesAndUnzonedInterfaces} to be applied to traffic leaving that zone or interface.
   */
  static void generateOutgoingFilters(
      List<InterfaceOrZone> zonesAndUnzonedInterfaces, Configuration c) {
    for (InterfaceOrZone interfaceOrZone : zonesAndUnzonedInterfaces) {
      IpAccessList outgoingFilter =
          generateOutgoingFilter(interfaceOrZone, zonesAndUnzonedInterfaces);
      c.getIpAccessLists().put(outgoingFilter.getName(), outgoingFilter);
    }
  }

  /**
   * Generates {@link IpAccessList} to be used as outgoing filter by interfaces in {@code to}. This
   * filter will incorporate the cross-zone policies from each of the provided {@code
   * zonesAndUnzonedInterfaces}.
   */
  private static @Nonnull IpAccessList generateOutgoingFilter(
      InterfaceOrZone to, List<InterfaceOrZone> zonesAndUnzonedInterfaces) {
    ImmutableList.Builder<AclLine> lines = ImmutableList.builder();

    // TODO Should originated traffic always be allowed out? Is it subject to intrazone policies or
    //  default intrazone action?
    lines.add(ExprAclLine.accepting().setMatchCondition(ORIGINATING_FROM_DEVICE).build());

    // Add lines for each possible source:
    // 1. If from that source and matching the associated cross-zone policy, permit
    // 2. If from that source, deny
    zonesAndUnzonedInterfaces.stream()
        .flatMap(from -> generateCrossZoneCalls(from, to))
        .forEach(lines::add);

    return IpAccessList.builder()
        .setName(computeOutgoingFilterName(to))
        .setLines(lines.build())
        .build();
  }

  /**
   * Generates outgoing filter lines that will match traffic that entered {@code from} and was
   * routed out {@code to}, and permit or deny it according to the corresponding cross-zone filter.
   */
  private static @Nonnull Stream<ExprAclLine> generateCrossZoneCalls(
      InterfaceOrZone from, InterfaceOrZone to) {
    MatchSrcInterface matchSrcInterfaces = matchSrcInterface(getIncludedInterfaces(from));
    String crossZoneFilterName = Names.zoneToZoneFilter(from.getName(), to.getName());
    return Stream.of(
        accepting(and(matchSrcInterfaces, permittedByAcl(crossZoneFilterName))),
        // For traffic from the source interfaces, the deniedByAcl expr is guaranteed to match if it
        // reaches this line, since we know it wasn't permitted by the ACL in the last line.
        // In other words, rejecting(matchSrcInterfaces) would be logically identical here.
        // However, having an explicit deniedByAcl expr results in better ACL traces.
        rejecting(and(matchSrcInterfaces, deniedByAcl(crossZoneFilterName))));
  }

  /**
   * Generates filters ({@link IpAccessList}) for traffic from each member of {@code
   * zonesAndUnzonedInterfaces} to every other member of {@code zonesAndUnzonedInterfaces},
   * including both cross-zone and intrazone filters. All filters are named using {@link
   * Names#zoneToZoneFilter}.
   *
   * @param convertedPolicies Map of policy number to {@link AclLine} representing that policy
   */
  static void generateCrossZoneFilters(
      List<InterfaceOrZone> zonesAndUnzonedInterfaces,
      Map<String, AclLine> convertedPolicies,
      FortiosConfiguration vc,
      Configuration c) {
    // Generate cross-zone filters for each interface-interface, interface-zone, zone-interface, and
    // zone-zone pair
    for (InterfaceOrZone from : zonesAndUnzonedInterfaces) {
      for (InterfaceOrZone to : zonesAndUnzonedInterfaces) {
        IpAccessList acl =
            generateCrossZoneFilter(
                from, to, vc.getPolicies(), convertedPolicies, vc.getFilename());
        c.getIpAccessLists().put(acl.getName(), acl);
      }
    }
  }

  /**
   * Generates {@link IpAccessList} to apply to traffic from {@code fromZoneOrIface} to {@code
   * toZoneOrIface}.
   *
   * @param policies Map of policy number to {@link Policy} from {@link FortiosConfiguration}
   * @param convertedPolicies Map of policy number to {@link AclLine} representing that policy
   */
  private static IpAccessList generateCrossZoneFilter(
      InterfaceOrZone fromZoneOrIface,
      InterfaceOrZone toZoneOrIface,
      Map<String, Policy> policies,
      Map<String, AclLine> convertedPolicies,
      String filename) {
    checkArgument(
        fromZoneOrIface instanceof Interface || fromZoneOrIface instanceof Zone,
        String.format(
            "Cannot generate cross-zone filter for source type %s",
            fromZoneOrIface.getClass().getTypeName()));
    checkArgument(
        toZoneOrIface instanceof Interface || toZoneOrIface instanceof Zone,
        String.format(
            "Cannot generate cross-zone filter for destination type %s",
            toZoneOrIface.getClass().getTypeName()));

    String crossZoneFilterName =
        Names.zoneToZoneFilter(fromZoneOrIface.getName(), toZoneOrIface.getName());

    ImmutableList.Builder<AclLine> lines = ImmutableList.builder();
    policies.values().stream()
        .filter(p -> policyMatchesFrom(p, fromZoneOrIface) && policyMatchesTo(p, toZoneOrIface))
        .map(Policy::getNumber)
        .map(convertedPolicies::get)
        .filter(Objects::nonNull)
        .forEach(lines::add);

    // Add a line to apply the default action. All cross-zone policies default-deny; intrazone
    // policies can allow by default if configured to do so.
    ExprAclLine.Builder defaultLine =
        fromZoneOrIface == toZoneOrIface
                && getDefaultIntrazoneAction(fromZoneOrIface) == Zone.IntrazoneAction.ALLOW
            ? ExprAclLine.accepting()
            : ExprAclLine.rejecting();
    defaultLine
        .setMatchCondition(TRUE)
        .setTraceElement(zoneToZoneDefaultTraceElement(fromZoneOrIface, toZoneOrIface, filename));
    lines.add(defaultLine.build());

    return IpAccessList.builder().setName(crossZoneFilterName).setLines(lines.build()).build();
  }

  /**
   * Gets the structures that need unique cross-zone policies: all zones and all interfaces not
   * claimed by any zone.
   */
  static List<InterfaceOrZone> getZonesAndUnzonedInterfaces(
      Collection<Zone> zones, Collection<Interface> interfaces) {
    Set<String> ifacesInZones =
        zones.stream()
            .flatMap(z -> z.getInterface().stream())
            .collect(ImmutableSet.toImmutableSet());
    List<Interface> unzonedIfaces =
        interfaces.stream()
            .filter(iface -> !ifacesInZones.contains(iface.getName()))
            .collect(ImmutableList.toImmutableList());
    return Streams.concat(zones.stream(), unzonedIfaces.stream())
        .collect(ImmutableList.toImmutableList());
  }

  /**
   * Computes name for {@link IpAccessList} to act as the outgoing filter for all interfaces
   * included in the given {@code zoneOrIface}.
   */
  static String computeOutgoingFilterName(InterfaceOrZone zoneOrIface) {
    return computeOutgoingFilterName(
        zoneOrIface instanceof Interface ? "interface" : "zone", zoneOrIface.getName());
  }

  @VisibleForTesting
  public static String computeOutgoingFilterName(String type, String name) {
    return String.format("%s~%s~OUTGOING_FILTER", type, name);
  }

  /**
   * Converts each {@link Policy} in {@code policies} to an {@link AclLine} if the policy can and
   * should be converted.
   *
   * @param convertedServices Map of {@link Service} names to {@link AclLineMatchExpr} representing
   *     traffic that matches the service.
   * @param namedIpSpaces VI names of successfully converted {@link Address} objects
   */
  static Map<String, AclLine> convertPolicies(
      Map<String, Policy> policies,
      Map<String, AclLineMatchExpr> convertedServices,
      Map<String, AddrgrpMember> addrgrpMembers,
      Set<String> namedIpSpaces,
      Map<String, AclLineMatchExpr> convertedVips,
      Map<String, Vip> vips,
      String filename,
      Warnings w) {
    return policies.values().stream()
        .map(p ->
            convertPolicy(
                    p,
                    convertedServices,
                    addrgrpMembers,
                    namedIpSpaces,
                    convertedVips,
                    vips,
                    filename,
                    w)
                .map(line -> Maps.immutableEntry(p.getNumber(), line)))
        .filter(Optional::isPresent)
        .collect(ImmutableMap.toImmutableMap(e -> e.get().getKey(), e -> e.get().getValue()));
  }

  /**
   * Converts the given {@code policy} to an {@link AclLine}, or an empty optional if the policy
   * can't or shouldn't be converted.
   *
   * @param namedIpSpaces VI names of successfully converted {@link Address} objects
   * @param convertedServices Map of {@link Service} names to {@link AclLineMatchExpr} representing
   *     traffic that matches the service.
   */
  public static Optional<AclLine> convertPolicy(
      Policy policy,
      Map<String, AclLineMatchExpr> convertedServices,
      Map<String, AddrgrpMember> addrgrpMembers,
      Set<String> namedIpSpaces,
      Map<String, AclLineMatchExpr> convertedVips,
      Map<String, Vip> vips,
      String filename,
      Warnings w) {
    if (policy.getStatusEffective() != Policy.Status.ENABLE) {
      return Optional.empty();
    }
    String numAndName = getPolicyName(policy);

    ExprAclLine.Builder line;
    switch (policy.getActionEffective()) {
      case ACCEPT:
        line = ExprAclLine.accepting();
        break;
      case DENY:
        line = ExprAclLine.rejecting();
        break;
      default: // TODO: Support policies with action IPSEC
        w.redFlagf(
            "Ignoring policy %s: Action %s is not supported",
            numAndName, policy.getActionEffective());
        return Optional.empty();
    }

    // TODO Incorporate policy.getComments()
    Set<String> srcAddrs = policy.getSrcAddr();
    Set<String> dstAddrs = policy.getDstAddr();
    Set<String> services = policy.getService();

    // Make sure references were finalized
    assert srcAddrs != null
        && dstAddrs != null
        && services != null
        && policy.getSrcIntfZones() != null
        && policy.getDstIntfZones() != null;

    // Note that src/dst interface filtering will be done in generated export policies.
    ImmutableList.Builder<AclLineMatchExpr> matchConjuncts = ImmutableList.builder();

    // Match src addresses, dst addresses, and services
    List<AclLineMatchExpr> srcAddrExprs =
        Sets.intersection(srcAddrs, namedIpSpaces).stream()
            .map(addr ->
                AclLineMatchExprs.matchSrc(new IpSpaceReference(addr), "Matched source address"))
            .collect(ImmutableList.toImmutableList());

    List<AclLineMatchExpr> dstAddrExprs =
        Stream.concat(
                Sets.intersection(dstAddrs, namedIpSpaces).stream()
                    .map(addr ->
                        AclLineMatchExprs.matchDst(
                            new IpSpaceReference(addr),
                            TraceElement.of("Matched destination address"))),
                Sets.intersection(dstAddrs, convertedVips.keySet()).stream()
                    .map(
                        name -> restrictToExtIntf(convertedVips.get(name), vips.get(name), policy)))
            .collect(ImmutableList.toImmutableList());

    List<AclLineMatchExpr> svcExprs =
        Sets.intersection(services, convertedServices.keySet()).stream()
            .map(convertedServices::get)
            .collect(ImmutableList.toImmutableList());

    boolean srcNegate = policy.getSrcAddrNegateEffective();
    boolean dstNegate = policy.getDstAddrNegateEffective();
    boolean svcNegate = policy.getServiceNegateEffective();
    // A field with no converted entries matches nothing, unless it is negated.
    boolean srcMatchesNothing = srcAddrExprs.isEmpty() && !srcNegate;
    boolean dstMatchesNothing = dstAddrExprs.isEmpty() && !dstNegate;
    boolean svcMatchesNothing = services.isEmpty() && !svcNegate;
    if (srcMatchesNothing || dstMatchesNothing || svcMatchesNothing) {
      String emptyField =
          srcMatchesNothing
              ? "source addresses"
              : dstMatchesNothing ? "destination addresses" : "services";
      w.redFlagf(
          "Policy %s will not match any packets because none of its %s were successfully"
              + " converted",
          numAndName, emptyField);
    }
    // Each negate option inverts only its own field; the fields are still ANDed together.
    boolean accepting = policy.getActionEffective() == Policy.Action.ACCEPT;
    AclLineMatchExpr srcMatch = or(srcAddrExprs);
    if (srcNegate) {
      srcMatch =
          negateAddresses(
              srcMatch,
              isModeled(srcAddrs, addrgrpMembers),
              accepting,
              "source",
              "Source address not in srcaddr (srcaddr-negate enabled)",
              numAndName,
              w);
    }
    matchConjuncts.add(srcMatch);
    AclLineMatchExpr dstMatch = or(dstAddrExprs);
    if (dstNegate) {
      dstMatch =
          negateAddresses(
              dstMatch,
              isModeled(dstAddrs, addrgrpMembers),
              accepting,
              "destination",
              "Destination address not in dstaddr (dstaddr-negate enabled)",
              numAndName,
              w);
    }
    matchConjuncts.add(dstMatch);
    AclLineMatchExpr svcMatch = or(svcExprs); // TODO confirm services should be disjoined
    matchConjuncts.add(
        svcNegate ? not("Service not in service (service-negate enabled)", svcMatch) : svcMatch);

    line.setMatchCondition(and(matchConjuncts.build()));
    line.setTraceElement(matchPolicyTraceElement(policy, filename));
    line.setName(numAndName);
    return Optional.of(line.build());
  }

  /**
   * Restricts the match for a virtual IP to traffic entering its {@code extintf}, unless the policy
   * already only applies to traffic from that interface.
   */
  private static @Nonnull AclLineMatchExpr restrictToExtIntf(
      AclLineMatchExpr vipExpr, Vip vip, Policy policy) {
    String extIntf = vip.getExtIntf();
    if (extIntf == null
        || extIntf.equals(Vip.ANY_INTERFACE)
        || (policy.getSrcIntf().equals(ImmutableSet.of(extIntf))
            && policy.getSrcIntfZones().isEmpty())) {
      return vipExpr;
    }
    return and(matchSrcInterface(extIntf), vipExpr);
  }

  /**
   * Converts a {@link Vip} to an {@link AclLineMatchExpr} matching the traffic it applies to, as it
   * arrives at the device. The destination NAT the virtual IP performs is not modeled.
   */
  static @Nonnull AclLineMatchExpr toMatchExpr(Vip vip, String filename, Warnings w) {
    TraceElement traceElement = matchVipTraceElement(vip, filename);
    String unsupported = null;
    if (!vip.getStatusEffective()) {
      unsupported = "it is disabled";
    } else if (vip.getTypeEffective() != Vip.Type.STATIC_NAT) {
      unsupported = "only type static-nat is supported";
    } else if (vip.getHasUnsupportedFilter()) {
      unsupported = "src-filter, srcintf-filter, and service are not supported";
    }
    if (unsupported != null) {
      w.redFlagf("Virtual IP %s will not match any packets because %s", vip.getName(), unsupported);
      return new FalseExpr(traceElement);
    }
    w.redFlagf(
        "Virtual IP %s: destination NAT is not modeled. Policies match its external address",
        vip.getName());
    // Guaranteed by extraction
    Range<Ip> extIp = vip.getExtIp();
    assert extIp != null;
    ImmutableList.Builder<AclLineMatchExpr> exprs = ImmutableList.builder();
    exprs.add(
        AclLineMatchExprs.matchDst(IpRange.range(extIp.lowerEndpoint(), extIp.upperEndpoint())));
    if (vip.getPortForwardEffective()) {
      Vip.Protocol protocol = vip.getProtocolEffective();
      exprs.add(matchIpProtocol(toIpProtocol(protocol)));
      if (protocol != Vip.Protocol.ICMP) {
        // Guaranteed by extraction
        assert vip.getExtPort() != null;
        exprs.add(matchDstPort(vip.getExtPort()));
      }
    }
    return new AndMatchExpr(exprs.build(), traceElement);
  }

  private static @Nonnull IpProtocol toIpProtocol(Vip.Protocol protocol) {
    return switch (protocol) {
      case ICMP -> IpProtocol.ICMP;
      case SCTP -> IpProtocol.SCTP;
      case TCP -> IpProtocol.TCP;
      case UDP -> IpProtocol.UDP;
    };
  }

  /**
   * Returns the match for a negated address field.
   *
   * <p>An address that Batfish cannot model converts to match nothing, so its complement is every
   * address. An accept policy then matches nothing, so that it does not permit traffic that the
   * device may not. A deny policy keeps the complement.
   */
  private static @Nonnull AclLineMatchExpr negateAddresses(
      AclLineMatchExpr addresses,
      boolean modeled,
      boolean accepting,
      String field,
      String traceElement,
      String numAndName,
      Warnings w) {
    if (!modeled) {
      w.redFlagf(
          "Policy %s %s because it negates %s addresses that Batfish cannot model",
          numAndName,
          accepting ? "will not match any packets" : "may match more packets than on the device",
          field);
      if (accepting) {
        return FalseExpr.INSTANCE;
      }
    }
    return not(traceElement, addresses);
  }

  /**
   * Whether Batfish models every address that the named addresses and address groups include.
   * Excluded members are not checked: leaving one out only narrows the negated match.
   */
  private static boolean isModeled(Set<String> names, Map<String, AddrgrpMember> addrgrpMembers) {
    return names.stream()
        .map(addrgrpMembers::get)
        .filter(Objects::nonNull)
        .allMatch(member -> isModeled(member, addrgrpMembers));
  }

  private static boolean isModeled(
      AddrgrpMember member, Map<String, AddrgrpMember> addrgrpMembers) {
    if (member instanceof Address address) {
      return switch (address.getTypeEffective()) {
        case IPMASK, IPRANGE, WILDCARD -> true;
        case DYNAMIC, FQDN, GEOGRAPHY, INTERFACE_SUBNET, MAC -> false;
      };
    }
    Set<String> members = ((Addrgrp) member).getMember();
    // Guaranteed by extraction
    assert members != null;
    return isModeled(members, addrgrpMembers);
  }

  /**
   * Convert specified {@link ServiceGroupMember} into its corresponding {@link AclLineMatchExpr}.
   */
  @VisibleForTesting
  public static @Nonnull AclLineMatchExpr toMatchExpr(
      ServiceGroupMember serviceGroupMember,
      Map<String, ServiceGroupMember> serviceGroupMembers,
      String filename) {
    if (serviceGroupMember instanceof Service service) {
      return toMatchExpr(service, filename);
    } else {
      assert serviceGroupMember instanceof ServiceGroup;
      return toMatchExpr((ServiceGroup) serviceGroupMember, serviceGroupMembers, filename);
    }
  }

  private static @Nonnull AclLineMatchExpr toMatchExpr(
      ServiceGroup serviceGroup,
      Map<String, ServiceGroupMember> serviceGroupMembers,
      String filename) {
    // Guaranteed once extraction is complete
    assert serviceGroup.getMember() != null;

    ImmutableList<AclLineMatchExpr> exprs =
        serviceGroup.getMember().stream()
            .map(m -> toMatchExpr(serviceGroupMembers.get(m), serviceGroupMembers, filename))
            .collect(ImmutableList.toImmutableList());
    // Any valid service group should match *some* service group members
    assert !exprs.isEmpty();

    return or(exprs, matchServiceGroupTraceElement(serviceGroup, filename));
  }

  private static @Nonnull AclLineMatchExpr toMatchExpr(Service service, String filename) {
    TraceElement traceElement = matchServiceTraceElement(service, filename);
    switch (service.getProtocolEffective()) {
      case ICMP:
      case IP:
      case TCP_UDP_SCTP:
        List<AclLineMatchExpr> exprs =
            toServiceMatchExprs(service).collect(ImmutableList.toImmutableList());
        // Any valid service should match *some* packets
        assert !exprs.isEmpty();
        return or(exprs, traceElement);
      default:
        return new FalseExpr(traceElement);
    }
  }

  private static @Nonnull Stream<AclLineMatchExpr> toServiceMatchExprs(Service service) {
    return switch (service.getProtocolEffective()) {
      case TCP_UDP_SCTP ->
          Stream.of(
                  buildMatchExprWithPorts(
                      IpProtocol.TCP,
                      service.getTcpPortRangeSrcEffective(),
                      service.getTcpPortRangeDst()),
                  buildMatchExprWithPorts(
                      IpProtocol.UDP,
                      service.getUdpPortRangeSrcEffective(),
                      service.getUdpPortRangeDst()),
                  buildMatchExprWithPorts(
                      IpProtocol.SCTP,
                      service.getSctpPortRangeSrcEffective(),
                      service.getSctpPortRangeDst()))
              .filter(Objects::nonNull);
      case ICMP ->
          Stream.of(
              buildIcmpMatchExpr(IpProtocol.ICMP, service.getIcmpCode(), service.getIcmpType()));
      case IP -> {
        // Note that tcp/udp/sctp/icmp fields can't be configured for protocol IP, even if the
        // protocol number specifies one of those protocols
        int protocolNumber = service.getProtocolNumberEffective();
        if (protocolNumber == 0) {
          // Protocol number 0 indicates all protocols.
          // TODO Figure out how one would define a service to specify protocol 0 (HOPOPT)
          yield Stream.of(TRUE);
        }
        yield Stream.of(matchIpProtocol(protocolNumber));
      }
      case ICMP6 ->
          throw new UnsupportedOperationException("Should not be called with ICMP6 service.");
    };
  }

  /**
   * Returns an {@link AclLineMatchExpr} with the given ports, or null if {@code dstPorts} are null
   */
  private static @Nullable AclLineMatchExpr buildMatchExprWithPorts(
      @Nonnull IpProtocol protocol,
      @Nullable IntegerSpace srcPorts,
      @Nullable IntegerSpace dstPorts) {
    if (dstPorts == null) {
      return null;
    }
    List<AclLineMatchExpr> exprs = new LinkedList<>();
    exprs.add(matchIpProtocol(protocol));
    exprs.add(matchDstPort(dstPorts));
    if (srcPorts != null) {
      exprs.add(matchSrcPort(srcPorts));
    }
    return and(exprs);
  }

  private static AclLineMatchExpr buildIcmpMatchExpr(
      IpProtocol icmpProtocol, @Nullable Integer icmpCode, @Nullable Integer icmpType) {
    List<AclLineMatchExpr> exprs = new LinkedList<>();
    exprs.add(matchIpProtocol(icmpProtocol));
    if (icmpType != null) {
      exprs.add(matchIcmpType(icmpType));
    }
    if (icmpCode != null) {
      exprs.add(matchIcmpCode(icmpCode));
    }
    return and(exprs);
  }

  public static IpSpace toIpSpace(Addrgrp a, Warnings w) {
    // Guaranteed by extraction
    assert a.getMember() != null && a.getExcludeMember() != null;

    AclIpSpace.Builder builder = AclIpSpace.builder();
    for (String excludeMember : a.getExcludeMember()) {
      builder.thenRejecting(new IpSpaceReference(excludeMember));
    }
    for (String member : a.getMember()) {
      builder.thenPermitting(new IpSpaceReference(member));
    }
    return builder.build();
  }

  public static IpSpace toIpSpace(Address a, Warnings w) {
    // TODO Investigate & support _allowRouting, _associatedInterface, _fabricObject
    if (a.getAssociatedInterface() != null || a.getAssociatedInterfaceZone() != null) {
      w.redFlagf(
          "Address associated-interface is not yet supported and will be ignored for %s",
          a.getName());
    }
    switch (a.getTypeEffective()) {
      case IPMASK:
        Ip subnetIp = a.getTypeSpecificFields().getIp1Effective();
        Ip subnetMask = a.getTypeSpecificFields().getIp2Effective();
        // Throw if mask is invalid; such an address should not have made it through extraction
        checkState(
            subnetMask.isValidNetmask1sLeading(),
            String.format(
                "Cannot convert address %s: %s is an invalid mask", a.getName(), subnetMask));
        return Prefix.create(subnetIp, subnetMask).toIpSpace();
      case IPRANGE:
        Ip startIp = a.getTypeSpecificFields().getIp1Effective();
        Ip endIp = a.getTypeSpecificFields().getIp2Effective();
        // Throw if end IP is zero; such an address should not have made it through extraction.
        // ("end IP cannot be 0" is the warning the CLI gives when end-ip was not set.)
        checkState(
            !endIp.equals(Ip.ZERO),
            String.format("Cannot convert address %s: end IP cannot be 0", a.getName()));
        // Shouldn't have made it through extraction if end IP > start IP; let range throw if so
        return IpRange.range(startIp, endIp);
      case WILDCARD:
        Ip ip = a.getTypeSpecificFields().getIp1Effective();
        // Invert mask because IpWildcard interprets set bits as "don't care", whereas FortiOS
        // interprets unset bits as "don't care"
        Ip mask = a.getTypeSpecificFields().getIp2Effective().inverted();
        return IpWildcard.ipWithWildcardMask(ip, mask).toIpSpace();
      case INTERFACE_SUBNET:
      // TODO test what IPs this actually includes. Docs say it will:
      //  "automatically create an address object that matches the interface subnet"
      //  but it's unclear because it supports both "set subnet" and "set interface".
      case DYNAMIC: // Based on SDN connectors, whose addresses aren't known statically
      case FQDN: // Based on domain names
      case GEOGRAPHY: // Based on countries
      case MAC: // Based on MAC addresses
        // Unsupported address types.
        w.redFlagf(
            "Addresses of type %s are unsupported and will be considered unmatchable.",
            a.getType());
        return EmptyIpSpace.INSTANCE;
    }
    throw new IllegalArgumentException("Should be unreachable");
  }

  public static IpSpaceMetadata toIpSpaceMetadata(Address a, String filename) {
    String displayName =
        !Strings.isNullOrEmpty(a.getComment())
            ? String.format("%s (%s)", a.getName(), a.getComment())
            : a.getName();
    return new IpSpaceMetadata(
        displayName,
        "address",
        new VendorStructureId(
            filename, FortiosStructureType.ADDRESS.getDescription(), a.getName()));
  }

  public static IpSpaceMetadata toIpSpaceMetadata(Addrgrp g, String filename) {
    String displayName =
        !Strings.isNullOrEmpty(g.getComment())
            ? String.format("%s (%s)", g.getName(), g.getComment())
            : g.getName();
    return new IpSpaceMetadata(
        displayName,
        "addrgrp",
        new VendorStructureId(
            filename, FortiosStructureType.ADDRGRP.getDescription(), g.getName()));
  }

  /** Get human-readable name for the specified policy. */
  private static String getPolicyName(Policy policy) {
    return getPolicyName(policy.getNumber(), policy.getName());
  }

  /** Get human-readable name for the specified policy number and name. */
  @VisibleForTesting
  public static String getPolicyName(String number, @Nullable String name) {
    return name == null ? number : String.format("%s named %s", number, name);
  }
}
