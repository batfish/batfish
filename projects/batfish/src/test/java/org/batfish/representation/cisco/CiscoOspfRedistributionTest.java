package org.batfish.representation.cisco;

import static org.batfish.datamodel.RoutingProtocol.BGP;
import static org.batfish.datamodel.routing_policy.statement.Statements.ExitAccept;
import static org.batfish.representation.cisco.CiscoConfiguration.NOT_DEFAULT_ROUTE;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;

import java.util.List;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.ospf.OspfMetricType;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.CallExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.expr.RouteIsClassful;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.SetMetric;
import org.batfish.datamodel.routing_policy.statement.SetOspfMetricType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CiscoOspfRedistributionTest {
  private static CiscoConfiguration makeConfig() {
    CiscoConfiguration config = new CiscoConfiguration();
    config.setVendor(ConfigurationFormat.CISCO_IOS);
    return config;
  }

  private CiscoConfiguration _config;
  private OspfProcess _proc;

  @BeforeEach
  void before() {
    _proc = new OspfProcess("10", ConfigurationFormat.CISCO_IOS);
    _config = makeConfig();
  }

  @Test
  void testBasicConvertRedistributionPolicy() {
    OspfRedistributionPolicy rp = new OspfRedistributionPolicy(RoutingProtocolInstance.bgp(10L));
    rp.setOnlyClassfulRoutes(true);
    rp.setOspfMetricType(OspfMetricType.E2);
    rp.setRouteMap("some-map");
    _config.getRouteMaps().put("some-map", new RouteMap("some-map"));

    If policy = _config.convertOspfRedistributionPolicy(rp, _proc, Configuration.DEFAULT_VRF_NAME);
    List<BooleanExpr> guard = ((Conjunction) policy.getGuard()).getConjuncts();
    assertThat(
        guard,
        contains(
            new MatchProtocol(BGP),
            NOT_DEFAULT_ROUTE,
            RouteIsClassful.instance(),
            new CallExpr("some-map")));
    assertThat(
        policy.getTrueStatements(),
        contains(
            new SetOspfMetricType(OspfMetricType.E2),
            new SetMetric(new LiteralLong(1L)),
            ExitAccept.toStaticStatement()));
  }

  @Test
  void testConvertRedistributionPolicyMetric() {
    OspfRedistributionPolicy rp = new OspfRedistributionPolicy(RoutingProtocolInstance.bgp(10L));
    rp.setOspfMetricType(OspfMetricType.E2);

    // Vendor default BGP metric is 1 for IOS.
    If policy = _config.convertOspfRedistributionPolicy(rp, _proc, Configuration.DEFAULT_VRF_NAME);
    assertThat(policy.getTrueStatements(), hasItem(new SetMetric(new LiteralLong(1L))));

    // Vendor default overridden by process default.
    _proc.setDefaultMetric(3L);
    policy = _config.convertOspfRedistributionPolicy(rp, _proc, Configuration.DEFAULT_VRF_NAME);
    assertThat(policy.getTrueStatements(), hasItem(new SetMetric(new LiteralLong(3L))));

    // RedistributionPolicy metric configured wins.
    rp.setMetric(5L);
    policy = _config.convertOspfRedistributionPolicy(rp, _proc, Configuration.DEFAULT_VRF_NAME);
    assertThat(policy.getTrueStatements(), hasItem(new SetMetric(new LiteralLong(5L))));
  }

  @Test
  void testConvertRedistributionPolicyDefaultMetricSkipsConnected() {
    _proc.setDefaultMetric(100L);
    OspfRedistributionPolicy connected =
        new OspfRedistributionPolicy(RoutingProtocolInstance.connected());
    connected.setOspfMetricType(OspfMetricType.E2);
    OspfRedistributionPolicy staticRp =
        new OspfRedistributionPolicy(RoutingProtocolInstance.staticRoutingProtocol());
    staticRp.setOspfMetricType(OspfMetricType.E2);

    If policy =
        _config.convertOspfRedistributionPolicy(connected, _proc, Configuration.DEFAULT_VRF_NAME);
    assertThat(policy.getTrueStatements(), hasItem(new SetMetric(new LiteralLong(20L))));
    policy =
        _config.convertOspfRedistributionPolicy(staticRp, _proc, Configuration.DEFAULT_VRF_NAME);
    assertThat(policy.getTrueStatements(), hasItem(new SetMetric(new LiteralLong(100L))));

    // Other formats apply the process default to connected routes.
    _config.setVendor(ConfigurationFormat.FORCE10);
    policy =
        _config.convertOspfRedistributionPolicy(connected, _proc, Configuration.DEFAULT_VRF_NAME);
    assertThat(policy.getTrueStatements(), hasItem(new SetMetric(new LiteralLong(100L))));

    // RedistributionPolicy metric configured wins for connected routes.
    connected.setMetric(5L);
    policy =
        _config.convertOspfRedistributionPolicy(connected, _proc, Configuration.DEFAULT_VRF_NAME);
    assertThat(policy.getTrueStatements(), hasItem(new SetMetric(new LiteralLong(5L))));
  }
}
