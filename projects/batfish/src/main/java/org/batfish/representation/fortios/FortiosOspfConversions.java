package org.batfish.representation.fortios;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.common.Warnings;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.ospf.OspfAddresses;
import org.batfish.datamodel.ospf.OspfArea;
import org.batfish.datamodel.ospf.OspfInterfaceSettings;
import org.batfish.datamodel.ospf.OspfMetricType;
import org.batfish.datamodel.ospf.OspfNetworkType;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.CallExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.SetMetric;
import org.batfish.datamodel.routing_policy.statement.SetOspfMetricType;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.batfish.representation.fortios.OspfRedistribution.Protocol;

/** Helper functions for generating VI OSPF structures for {@link FortiosConfiguration}. */
public final class FortiosOspfConversions {
  private static final String OSPF_PROCESS_NAME = "1";

  /** Name of the OSPF export policy generated for the given VRF. */
  public static @Nonnull String computeOspfExportPolicyName(String vrfName) {
    return String.format("~OSPF_EXPORT_POLICY:%s~", vrfName);
  }

  /**
   * Converts the given {@link OspfProcess} to VI OSPF processes, one for each VRF that contains an
   * interface that participates in OSPF.
   */
  public static void convertOspf(OspfProcess ospfProcess, Configuration c, Warnings w) {
    // Determine which interfaces participate in OSPF, and in which areas.
    Map<String, Long> ifaceAreas = new HashMap<>();
    Map<String, Interface> ifacesByName = new HashMap<>();
    for (Interface iface : c.getAllInterfaces().values()) {
      ConcreteInterfaceAddress address = iface.getConcreteAddress();
      if (address == null) {
        continue;
      }
      // The most specific network statement that contains the interface's prefix wins
      Optional<OspfNetwork> network =
          ospfProcess.getNetworks().values().stream()
              .filter(n -> n.getPrefix().containsPrefix(address.getPrefix()))
              .max(
                  Comparator.<OspfNetwork>comparingInt(n -> n.getPrefix().getPrefixLength())
                      .thenComparing(OspfNetwork::getId, Comparator.reverseOrder()));
      if (!network.isPresent()) {
        continue;
      }
      ifaceAreas.put(iface.getName(), network.get().getAreaEffective());
      ifacesByName.put(iface.getName(), iface);
    }

    Map<String, OspfInterface> settingsByIface = new HashMap<>();
    ospfProcess
        .getOspfInterfaces()
        .values()
        .forEach(oi -> {
          String ifaceName = oi.getInterface();
          assert ifaceName != null; // guaranteed by extraction
          settingsByIface.put(ifaceName, oi);
        });

    Map<String, List<Interface>> ifacesByVrf = new HashMap<>();
    ifaceAreas.keySet().stream()
        .sorted()
        .forEach(name -> {
          Interface iface = ifacesByName.get(name);
          OspfInterface settings = settingsByIface.get(name);
          if (settings != null && !settings.getStatusEffective()) {
            return;
          }
          ifacesByVrf.computeIfAbsent(iface.getVrfName(), k -> new ArrayList<>()).add(iface);
        });

    ifacesByVrf.forEach((vrfName, ifaces) ->
        convertOspfForVrf(ospfProcess, vrfName, ifaces, ifaceAreas, settingsByIface, c, w));
  }

  private static void convertOspfForVrf(
      OspfProcess ospfProcess,
      String vrfName,
      List<Interface> ifaces,
      Map<String, Long> ifaceAreas,
      Map<String, OspfInterface> settingsByIface,
      Configuration c,
      Warnings w) {
    Ip routerId = ospfProcess.getRouterId();
    if (routerId == null) {
      // TODO Check how FortiOS infers its router ID. Assume it is the highest interface address.
      routerId = inferRouterId(c);
    }
    if (routerId == null) {
      w.redFlag("Ignoring OSPF process: No router ID configured or inferred");
      return;
    }

    double referenceBandwidth = ospfProcess.getAutoCostRefBandwidthEffective() * 1e6;

    String exportPolicyName = computeOspfExportPolicyName(vrfName);
    org.batfish.datamodel.ospf.OspfProcess viProc =
        org.batfish.datamodel.ospf.OspfProcess.builder()
            .setProcessId(OSPF_PROCESS_NAME)
            .setRouterId(routerId)
            .setReferenceBandwidth(referenceBandwidth)
            .setExportPolicy(generateExportPolicy(ospfProcess, exportPolicyName, c, w))
            .build();

    Map<Long, ImmutableSet.Builder<String>> areaIfaces = new HashMap<>();
    for (Interface iface : ifaces) {
      OspfInterface settings = settingsByIface.get(iface.getName());
      long area = ifaceAreas.get(iface.getName());
      areaIfaces.computeIfAbsent(area, k -> ImmutableSet.builder()).add(iface.getName());
      iface.setOspfSettings(
          OspfInterfaceSettings.builder()
              .setPassive(ospfProcess.getPassiveInterfaces().contains(iface.getName()))
              .setAreaName(area)
              .setNetworkType(toOspfNetworkType(settings))
              .setDeadInterval(
                  settings == null
                      ? OspfInterface.DEFAULT_DEAD_INTERVAL
                      : settings.getDeadIntervalEffective())
              .setHelloInterval(
                  settings == null
                      ? OspfInterface.DEFAULT_HELLO_INTERVAL
                      : settings.getHelloIntervalEffective())
              .setProcess(viProc.getProcessId())
              // A cost of 0 means the cost is computed from the reference bandwidth
              .setCost(settings == null || isAutoCost(settings) ? null : settings.getCost())
              .setOspfAddresses(
                  OspfAddresses.of(
                      ImmutableList.of(
                          Optional.ofNullable(iface.getConcreteAddress()).orElseThrow())))
              .build());
    }

    ImmutableSortedMap.Builder<Long, OspfArea> areas = ImmutableSortedMap.naturalOrder();
    areaIfaces.forEach((number, names) ->
        areas.put(
            number, OspfArea.builder().setNumber(number).addInterfaces(names.build()).build()));
    viProc.setAreas(areas.build());

    c.getVrfs().get(vrfName).addOspfProcess(viProc);
  }

  private static boolean isAutoCost(OspfInterface settings) {
    return settings.getCost() == null || settings.getCost() == 0;
  }

  private static @Nullable Ip inferRouterId(Configuration c) {
    return c.getAllInterfaces().values().stream()
        .map(Interface::getConcreteAddress)
        .filter(a -> a != null)
        .map(ConcreteInterfaceAddress::getIp)
        .max(Ip::compareTo)
        .orElse(null);
  }

  private static @Nonnull OspfNetworkType toOspfNetworkType(@Nullable OspfInterface settings) {
    OspfInterface.NetworkType type =
        settings == null ? OspfInterface.DEFAULT_NETWORK_TYPE : settings.getNetworkTypeEffective();
    return switch (type) {
      case BROADCAST -> OspfNetworkType.BROADCAST;
      case NON_BROADCAST -> OspfNetworkType.NON_BROADCAST_MULTI_ACCESS;
      case POINT_TO_MULTIPOINT -> OspfNetworkType.POINT_TO_MULTIPOINT;
      case POINT_TO_MULTIPOINT_NON_BROADCAST -> OspfNetworkType.POINT_TO_MULTIPOINT;
      case POINT_TO_POINT -> OspfNetworkType.POINT_TO_POINT;
    };
  }

  /**
   * Generates the OSPF export policy for the given process, adds it to {@code c}, and returns it.
   */
  private static @Nonnull RoutingPolicy generateExportPolicy(
      OspfProcess ospfProcess, String name, Configuration c, Warnings w) {
    RoutingPolicy.Builder policy = RoutingPolicy.builder().setOwner(c).setName(name);
    ospfProcess.getRedistributions().values().stream()
        .filter(OspfRedistribution::getStatusEffective)
        .sorted(Comparator.comparing(OspfRedistribution::getProtocol))
        .forEach(redistribution -> {
          If statement = convertRedistribution(redistribution, ospfProcess, c, w);
          if (statement != null) {
            policy.addStatement(statement);
          }
        });
    policy.addStatement(Statements.ReturnFalse.toStaticStatement());
    return policy.build();
  }

  private static @Nullable If convertRedistribution(
      OspfRedistribution redistribution, OspfProcess ospfProcess, Configuration c, Warnings w) {
    Protocol protocol = redistribution.getProtocol();
    RoutingProtocol[] viProtocols =
        switch (protocol) {
          case BGP -> new RoutingProtocol[] {RoutingProtocol.BGP, RoutingProtocol.IBGP};
          case CONNECTED -> new RoutingProtocol[] {RoutingProtocol.CONNECTED};
          case ISIS -> new RoutingProtocol[] {RoutingProtocol.ISIS_ANY};
          case RIP -> new RoutingProtocol[] {RoutingProtocol.RIP};
          case STATIC -> new RoutingProtocol[] {RoutingProtocol.STATIC};
        };
    ImmutableList.Builder<BooleanExpr> conditions = ImmutableList.builder();
    conditions.add(new MatchProtocol(viProtocols));
    String routeMap = redistribution.getRoutemap();
    if (routeMap != null) {
      if (c.getRoutingPolicies().containsKey(routeMap)) {
        conditions.add(new CallExpr(routeMap));
      } else {
        w.redFlagf(
            "Ignoring route-map %s for OSPF redistribution of %s: it was not converted",
            routeMap, protocol);
      }
    }
    long metric =
        redistribution.getMetric() != null
            ? redistribution.getMetric()
            : ospfProcess.getDefaultMetricEffective();
    OspfMetricType metricType =
        redistribution.getMetricTypeEffective() == OspfRedistribution.MetricType.E1
            ? OspfMetricType.E1
            : OspfMetricType.E2;
    List<Statement> actions =
        ImmutableList.of(
            new SetOspfMetricType(metricType),
            new SetMetric(new LiteralLong(metric)),
            Statements.ExitAccept.toStaticStatement());
    return new If(
        String.format("OSPF redistribution of %s", protocol),
        new Conjunction(conditions.build()),
        actions,
        ImmutableList.of());
  }

  private FortiosOspfConversions() {}
}
