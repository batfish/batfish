package org.batfish.vendor.check_point_gateway.representation;

import static org.batfish.datamodel.Names.generatedBgpPeerExportPolicyName;
import static org.batfish.datamodel.bgp.LocalOriginationTypeTieBreaker.NO_PREFERENCE;
import static org.batfish.datamodel.bgp.NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSortedMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpProcess;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.InterfaceType;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.LongSpace;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.bgp.Ipv4UnicastAddressFamily;
import org.batfish.datamodel.ospf.OspfAddresses;
import org.batfish.datamodel.ospf.OspfArea;
import org.batfish.datamodel.ospf.OspfInterfaceSettings;
import org.batfish.datamodel.ospf.OspfNetworkType;
import org.batfish.datamodel.ospf.OspfProcess;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.LiteralOrigin;
import org.batfish.datamodel.routing_policy.expr.MatchInterface;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.expr.Not;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.SetOrigin;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.batfish.datamodel.routing_policy.statement.Statements;

/** Converts Gaia dynamic routing configuration to the VI model. */
@ParametersAreNonnullByDefault
final class CheckPointGatewayRoutingConversions {

  private static final String OSPF_PROCESS_NAME = "default";
  private static final int DEFAULT_OSPF_COST = 1;
  private static final int DEFAULT_OSPF_HELLO_INTERVAL = 10;
  private static final int DEFAULT_OSPF_DEAD_INTERVAL = 40;
  // Every interface gets an explicit cost, so this is not used to compute one.
  private static final double OSPF_REFERENCE_BANDWIDTH = 1e8;

  // Gaia route ranks
  private static final int OSPF_INTERNAL_RANK = 10;
  private static final int OSPF_EXTERNAL_RANK = 150;
  private static final int BGP_RANK = 170;

  private static final Prefix LOOPBACK_NET = Prefix.parse("127.0.0.0/8");

  static void convertRouting(CheckPointGatewayConfiguration vc, Configuration c, Warnings w) {
    convertOspf(vc, c, w);
    convertBgp(vc, c, w);
  }

  private static void convertOspf(CheckPointGatewayConfiguration vc, Configuration c, Warnings w) {
    Map<String, Long> ifaceAreas = new TreeMap<>(vc.getOspfInterfaceAreas());
    ifaceAreas
        .keySet()
        .removeIf(name -> {
          Interface iface = c.getAllInterfaces().get(name);
          return iface == null || iface.getConcreteAddress() == null;
        });
    if (ifaceAreas.isEmpty()) {
      return;
    }
    Optional<Ip> routerId = routerId(vc, c);
    if (!routerId.isPresent()) {
      w.redFlag("Ignoring OSPF: no router ID is configured or can be inferred");
      return;
    }

    OspfProcess proc =
        OspfProcess.builder()
            .setProcessId(OSPF_PROCESS_NAME)
            .setRouterId(routerId.get())
            .setReferenceBandwidth(OSPF_REFERENCE_BANDWIDTH)
            .setAdminCosts(
                ImmutableMap.of(
                    RoutingProtocol.OSPF, OSPF_INTERNAL_RANK,
                    RoutingProtocol.OSPF_IA, OSPF_INTERNAL_RANK,
                    RoutingProtocol.OSPF_IS, OSPF_INTERNAL_RANK,
                    RoutingProtocol.OSPF_E1, OSPF_EXTERNAL_RANK,
                    RoutingProtocol.OSPF_E2, OSPF_EXTERNAL_RANK))
            .setSummaryAdminCost(OSPF_INTERNAL_RANK)
            .build();

    Map<Long, Set<String>> areaIfaces = new TreeMap<>();
    ifaceAreas.forEach((name, area) -> {
      Interface iface = c.getAllInterfaces().get(name);
      areaIfaces.computeIfAbsent(area, a -> new TreeSet<>()).add(name);
      iface.setOspfSettings(
          OspfInterfaceSettings.builder()
              .setProcess(OSPF_PROCESS_NAME)
              .setAreaName(area)
              .setPassive(false)
              .setNetworkType(OspfNetworkType.BROADCAST)
              .setHelloInterval(DEFAULT_OSPF_HELLO_INTERVAL)
              .setDeadInterval(DEFAULT_OSPF_DEAD_INTERVAL)
              .setCost(DEFAULT_OSPF_COST)
              .setOspfAddresses(OspfAddresses.of(ImmutableList.of(iface.getConcreteAddress())))
              .build());
    });

    ImmutableSortedMap.Builder<Long, OspfArea> areas = ImmutableSortedMap.naturalOrder();
    areaIfaces.forEach((number, names) ->
        areas.put(number, OspfArea.builder().setNumber(number).addInterfaces(names).build()));
    proc.setAreas(areas.build());

    c.getDefaultVrf().addOspfProcess(proc);
  }

  private static void convertBgp(CheckPointGatewayConfiguration vc, Configuration c, Warnings w) {
    if (vc.getBgpInternalPeers().isEmpty()
        && vc.getBgpExternalPeers().values().stream().allMatch(Set::isEmpty)) {
      return;
    }
    Long localAs = vc.getAs();
    if (localAs == null) {
      w.redFlag("Ignoring BGP: no local AS is configured");
      return;
    }
    Optional<Ip> routerId = routerId(vc, c);
    if (!routerId.isPresent()) {
      w.redFlag("Ignoring BGP: no router ID is configured or can be inferred");
      return;
    }
    BgpProcess proc =
        BgpProcess.builder()
            .setRouterId(routerId.get())
            .setEbgpAdminCost(BGP_RANK)
            .setIbgpAdminCost(BGP_RANK)
            .setLocalAdminCost(BGP_RANK)
            .setLocalOriginationTypeTieBreaker(NO_PREFERENCE)
            .setNetworkNextHopIpTieBreaker(HIGHEST_NEXT_HOP_IP)
            .setRedistributeNextHopIpTieBreaker(HIGHEST_NEXT_HOP_IP)
            .build();
    c.getDefaultVrf().setBgpProcess(proc);

    Map<String, Integer> internalRoutemaps = vc.getBgpInternalExportRoutemaps();
    vc.getBgpInternalPeers()
        .forEach(peer -> addPeer(vc, c, proc, localAs, localAs, peer, internalRoutemaps, w));
    vc.getBgpExternalPeers()
        .forEach((remoteAs, peers) -> {
          Map<String, Integer> routemaps =
              vc.getBgpExternalExportRoutemaps().getOrDefault(remoteAs, ImmutableMap.of());
          peers.forEach(peer -> addPeer(vc, c, proc, localAs, remoteAs, peer, routemaps, w));
        });
  }

  private static void addPeer(
      CheckPointGatewayConfiguration vc,
      Configuration c,
      BgpProcess proc,
      long localAs,
      long remoteAs,
      Ip peer,
      Map<String, Integer> exportRoutemaps,
      Warnings w) {
    String exportPolicy =
        generatedBgpPeerExportPolicyName(c.getDefaultVrf().getName(), peer.toString());
    RoutingPolicy.builder()
        .setOwner(c)
        .setName(exportPolicy)
        .setStatements(toExportStatements(vc, exportRoutemaps, w))
        .build();
    BgpActivePeerConfig.builder()
        .setBgpProcess(proc)
        .setPeerAddress(peer)
        .setLocalIp(connectedAddress(c, peer).orElse(null))
        .setLocalAs(localAs)
        .setRemoteAsns(LongSpace.of(remoteAs))
        .setIpv4UnicastAddressFamily(
            Ipv4UnicastAddressFamily.builder().setExportPolicy(exportPolicy).build())
        .build();
  }

  /**
   * The statements of a BGP export policy that applies the given route maps in order of preference.
   * A route that no rule matches is not advertised.
   */
  private static @Nonnull List<Statement> toExportStatements(
      CheckPointGatewayConfiguration vc, Map<String, Integer> exportRoutemaps, Warnings w) {
    if (exportRoutemaps.isEmpty()) {
      w.redFlag(
          "Batfish does not yet model route redistribution on Check Point gateways, so BGP peers"
              + " with no export route map are sent no routes");
      return ImmutableList.of(Statements.ExitReject.toStaticStatement());
    }
    ImmutableList.Builder<Statement> statements = ImmutableList.builder();
    // Routes that enter BGP here have origin IGP. BGP routes keep theirs.
    statements.add(
        new If(
            new Not(new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP)),
            ImmutableList.of(new SetOrigin(new LiteralOrigin(OriginType.IGP, null)))));
    exportRoutemaps.entrySet().stream()
        .sorted(
            Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
        .forEach(entry -> {
          Routemap routemap = vc.getRoutemaps().get(entry.getKey());
          if (routemap == null) {
            w.redFlagf("BGP export route map %s is not defined", entry.getKey());
            return;
          }
          routemap
              .getRules()
              .values()
              .forEach(rule -> toStatement(rule).ifPresent(statements::add));
        });
    statements.add(Statements.ExitReject.toStaticStatement());
    return statements.build();
  }

  /**
   * The statement for one route map rule, or empty if the rule never decides a route. An
   * unsupported match condition errs toward advertising less: an allow rule matches nothing, while
   * a restrict rule applies its other conditions.
   */
  private static @Nonnull Optional<Statement> toStatement(RoutemapRule rule) {
    RoutemapRule.Action action = rule.getAction();
    if (action == null
        || action == RoutemapRule.Action.INACTIVE
        || (action == RoutemapRule.Action.ALLOW && rule.getHasUnsupportedMatch())) {
      return Optional.empty();
    }
    ImmutableList.Builder<BooleanExpr> conditions = ImmutableList.builder();
    // A rule with no protocol condition matches only routes of the protocol that uses the map.
    conditions.add(
        new MatchProtocol(
            rule.getMatchProtocols().isEmpty()
                ? ImmutableList.of(RoutingProtocol.BGP, RoutingProtocol.IBGP)
                : rule.getMatchProtocols().stream()
                    .flatMap(p -> toRoutingProtocols(p).stream())
                    .collect(ImmutableList.toImmutableList())));
    if (!rule.getMatchInterfaces().isEmpty()) {
      conditions.add(new MatchInterface(rule.getMatchInterfaces()));
    }
    Statements result =
        action == RoutemapRule.Action.ALLOW ? Statements.ExitAccept : Statements.ExitReject;
    return Optional.of(
        new If(new Conjunction(conditions.build()), ImmutableList.of(result.toStaticStatement())));
  }

  private static @Nonnull List<RoutingProtocol> toRoutingProtocols(RoutemapRule.Protocol protocol) {
    return switch (protocol) {
      case AGGREGATE -> ImmutableList.of(RoutingProtocol.AGGREGATE);
      case BGP -> ImmutableList.of(RoutingProtocol.BGP, RoutingProtocol.IBGP);
      case DIRECT -> ImmutableList.of(RoutingProtocol.CONNECTED);
      case OSPF2 -> ImmutableList.of(RoutingProtocol.OSPF, RoutingProtocol.OSPF_IA);
      case OSPF2ASE -> ImmutableList.of(RoutingProtocol.OSPF_E1, RoutingProtocol.OSPF_E2);
      case RIP -> ImmutableList.of(RoutingProtocol.RIP);
      case STATIC -> ImmutableList.of(RoutingProtocol.STATIC);
    };
  }

  /** The address of this device on the subnet that contains {@code peer}. */
  private static @Nonnull Optional<Ip> connectedAddress(Configuration c, Ip peer) {
    return c.getActiveInterfaces().values().stream()
        .map(Interface::getConcreteAddress)
        .filter(a -> a != null && a.getPrefix().containsIp(peer))
        .map(ConcreteInterfaceAddress::getIp)
        .findFirst();
  }

  /** The configured router ID, else the lowest loopback address, else the lowest address. */
  private static @Nonnull Optional<Ip> routerId(
      CheckPointGatewayConfiguration vc, Configuration c) {
    if (vc.getRouterId() != null) {
      return Optional.of(vc.getRouterId());
    }
    Optional<Ip> loopback =
        addresses(
                c.getActiveInterfaces().values().stream()
                    .filter(i -> i.getInterfaceType() == InterfaceType.LOOPBACK))
            .min(Ip::compareTo);
    return loopback.isPresent()
        ? loopback
        : addresses(c.getActiveInterfaces().values().stream()).min(Ip::compareTo);
  }

  private static @Nonnull Stream<Ip> addresses(Stream<Interface> interfaces) {
    return interfaces
        .map(Interface::getConcreteAddress)
        .filter(a -> a != null && !LOOPBACK_NET.containsIp(a.getIp()))
        .map(ConcreteInterfaceAddress::getIp);
  }

  private CheckPointGatewayRoutingConversions() {}
}
