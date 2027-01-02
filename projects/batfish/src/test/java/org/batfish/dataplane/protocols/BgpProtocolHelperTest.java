package org.batfish.dataplane.protocols;

import static org.batfish.datamodel.AbstractRoute.MAX_TAG;
import static org.batfish.datamodel.Route.UNSET_NEXT_HOP_INTERFACE;
import static org.batfish.datamodel.Route.UNSET_ROUTE_TAG;
import static org.batfish.datamodel.bgp.AllowRemoteAsOutMode.ALWAYS;
import static org.batfish.datamodel.bgp.AllowRemoteAsOutMode.EXCEPT_FIRST;
import static org.batfish.datamodel.bgp.AllowRemoteAsOutMode.EXCEPT_RECEIVED_FROM;
import static org.batfish.datamodel.bgp.AllowRemoteAsOutMode.NEVER;
import static org.batfish.dataplane.protocols.BgpProtocolHelper.allowAsPathOut;
import static org.batfish.dataplane.protocols.BgpProtocolHelper.convertGeneratedRouteToBgp;
import static org.batfish.dataplane.protocols.BgpProtocolHelper.isReflectable;
import static org.batfish.dataplane.protocols.BgpProtocolHelper.receivedFromPeer;
import static org.batfish.dataplane.protocols.BgpProtocolHelper.removeNonTransitiveExtendedCommunities;
import static org.batfish.dataplane.protocols.BgpProtocolHelper.transformBgpRouteOnImport;
import static org.batfish.dataplane.protocols.BgpProtocolHelper.transformBgpRoutePostExport;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.AsSet;
import org.batfish.datamodel.BgpProcess;
import org.batfish.datamodel.BgpSessionProperties;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Bgpv4Route.Builder;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.GeneratedRoute;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.NetworkFactory;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.ReceivedFromInterface;
import org.batfish.datamodel.ReceivedFromIp;
import org.batfish.datamodel.ReceivedFromSelf;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.bgp.AddressFamily;
import org.batfish.datamodel.bgp.AllowRemoteAsOutMode;
import org.batfish.datamodel.bgp.BgpAggregate;
import org.batfish.datamodel.bgp.BgpTopologyUtils.ConfedSessionType;
import org.batfish.datamodel.bgp.Ipv4UnicastAddressFamily;
import org.batfish.datamodel.bgp.RouteDistinguisher;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.bgp.community.StandardCommunity;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopIp;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.LiteralCommunitySet;
import org.batfish.datamodel.routing_policy.communities.SetCommunities;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BgpProtocolHelperTest {
  private static final Ip DEST_IP = Ip.parse("3.3.3.3");
  private static final Prefix DEST_NETWORK = Prefix.parse("4.4.4.0/24");
  private static final Ip ORIGINATOR_IP = Ip.parse("1.1.1.1");
  private final BgpProcess _process = BgpProcess.testBgpProcess(ORIGINATOR_IP);
  private Builder _baseBgpRouteBuilder;

  @Test
  void testIsReflectableEbgp() {
    Bgpv4Route route =
        Bgpv4Route.testBuilder().setProtocol(RoutingProtocol.BGP).setNetwork(Prefix.ZERO).build();
    assertThat(
        isReflectable(
            route,
            true,
            BgpSessionProperties.builder()
                .setRemoteAs(2)
                .setLocalAs(3)
                .setRemoteIp(Ip.create(0))
                .setLocalIp(Ip.create(1))
                .setSessionType(BgpSessionProperties.SessionType.EBGP_SINGLEHOP)
                .setAddressFamilies(ImmutableSet.of(AddressFamily.Type.IPV4_UNICAST))
                .build(),
            Ipv4UnicastAddressFamily.builder().build()),
        equalTo(false));
  }

  @Test
  void testIsReflectableIbgp() {
    Bgpv4Route rrc =
        Bgpv4Route.testBuilder()
            .setProtocol(RoutingProtocol.IBGP)
            .setNetwork(Prefix.ZERO)
            .setReceivedFromRouteReflectorClient(true)
            .build();
    Bgpv4Route norrc =
        Bgpv4Route.testBuilder()
            .setProtocol(RoutingProtocol.IBGP)
            .setNetwork(Prefix.ZERO)
            .setReceivedFromRouteReflectorClient(false)
            .build();
    BgpSessionProperties props =
        BgpSessionProperties.builder()
            .setRemoteAs(2)
            .setLocalAs(2)
            .setRemoteIp(Ip.create(0))
            .setLocalIp(Ip.create(1))
            .setSessionType(BgpSessionProperties.SessionType.IBGP)
            .setAddressFamilies(ImmutableSet.of(AddressFamily.Type.IPV4_UNICAST))
            .build();
    Ipv4UnicastAddressFamily toRrc =
        Ipv4UnicastAddressFamily.builder().setRouteReflectorClient(true).build();
    Ipv4UnicastAddressFamily toNonRrc =
        Ipv4UnicastAddressFamily.builder().setRouteReflectorClient(false).build();
    // route learned from rrc is reflected to non-rrc and rrc if c2c is enabled
    assertThat(isReflectable(rrc, true, props, toRrc), equalTo(true));
    assertThat(isReflectable(rrc, true, props, toNonRrc), equalTo(true));
    // route learned from rrc is reflected to non-rrc but not rrc if c2c is disabled
    assertThat(isReflectable(rrc, false, props, toRrc), equalTo(false));
    assertThat(isReflectable(rrc, false, props, toNonRrc), equalTo(true));
    // route learned from non-rrc is reflected to rrc but not non-rrc in either case
    assertThat(isReflectable(norrc, true, props, toRrc), equalTo(true));
    assertThat(isReflectable(norrc, false, props, toRrc), equalTo(true));
    assertThat(isReflectable(norrc, true, props, toNonRrc), equalTo(false));
    assertThat(isReflectable(norrc, false, props, toNonRrc), equalTo(false));
  }

  /** Reset route builder */
  @BeforeEach
  void resetDefaultRouteBuilders() {
    _baseBgpRouteBuilder =
        Bgpv4Route.testBuilder()
            .setOriginatorIp(ORIGINATOR_IP)
            .setOriginType(OriginType.IGP)
            .setNetwork(DEST_NETWORK)
            .setNextHopIp(DEST_IP)
            .setProtocol(RoutingProtocol.IBGP)
            .setReceivedFrom(ReceivedFromSelf.instance());
  }

  @Test
  void testTransformOnImportNoAllowAsIn() {
    assertThat(
        "AS path loop, return null",
        transformBgpRouteOnImport(
            _baseBgpRouteBuilder.setAsPath(AsPath.ofSingletonAsSets(1L)).build(),
            1L,
            false,
            true,
            _process,
            Ip.ZERO,
            null),
        nullValue());
  }

  @Test
  void testTransformOnImportAllowAsIn() {
    assertThat(
        "AS path loop allowed",
        transformBgpRouteOnImport(
            _baseBgpRouteBuilder.setAsPath(AsPath.ofSingletonAsSets(1L)).build(),
            1L,
            true,
            true,
            _process,
            Ip.parse("192.0.2.1"),
            null),
        notNullValue());
  }

  @Test
  void testTransformOnImportEbgp() {
    assertThat(
        "No AS path loop, eBGP",
        transformBgpRouteOnImport(
                _baseBgpRouteBuilder.setAsPath(AsPath.ofSingletonAsSets(1L)).build(),
                2L,
                false,
                true,
                _process,
                Ip.parse("192.0.2.1"),
                null)
            .getProtocol(),
        equalTo(RoutingProtocol.BGP));
  }

  @Test
  void testTransformOnImportClearsNextHop() {
    assertThat(
        "NextHopInterface should be cleared even if peerInterface is null",
        transformBgpRouteOnImport(
                _baseBgpRouteBuilder
                    .setAsPath(AsPath.ofSingletonAsSets(1L))
                    .setNextHopInterface("foobar")
                    .build(),
                2L,
                false,
                true,
                _process,
                Ip.parse("192.0.2.1"),
                null)
            .getNextHopInterface(),
        equalTo(UNSET_NEXT_HOP_INTERFACE));
  }

  @Test
  void testTransformOnImportWithPeerInterface() {
    assertThat(
        "NextHopInterface should be set to peerInterface",
        transformBgpRouteOnImport(
                _baseBgpRouteBuilder
                    .setAsPath(AsPath.ofSingletonAsSets(1L))
                    .setNextHopInterface("foobar")
                    .build(),
                2L,
                false,
                true,
                _process,
                Ip.parse("169.254.0.1"),
                "baz")
            .getNextHopInterface(),
        equalTo("baz"));
  }

  @Test
  void testTransformOnImportIbgp() {
    assertThat(
        "No AS path loop, iBGP",
        transformBgpRouteOnImport(
                _baseBgpRouteBuilder.build(),
                1L,
                false,
                false,
                _process,
                Ip.parse("192.0.2.1"),
                null)
            .getProtocol(),
        equalTo(RoutingProtocol.IBGP));
  }

  @Test
  void testTransformOnImportReceivedFrom() {
    assertThat(
        transformBgpRouteOnImport(
                _baseBgpRouteBuilder.build(), 1L, false, false, _process, Ip.parse("1.2.3.4"), null)
            .build()
            .getReceivedFrom(),
        equalTo(ReceivedFromIp.of(Ip.parse("1.2.3.4"))));
  }

  @Test
  void testTransformOnImportClearAdminSetInterface() {
    final Builder builder =
        transformBgpRouteOnImport(
            _baseBgpRouteBuilder.setAdmin(AbstractRoute.MAX_ADMIN_DISTANCE).build(),
            2L,
            false,
            true,
            _process,
            Ip.parse("169.254.0.1"),
            "eth0");
    assertThat("PeerInterface is set", builder.getNextHopInterface(), equalTo("eth0"));
    assertThat("AdminDistance is set", builder.getAdmin(), equalTo(20L));
  }

  @Test
  void testTransformPostExportClearTag2() {
    Builder builder = _baseBgpRouteBuilder.setTag2(5L);
    transformBgpRoutePostExport(
        builder,
        false,
        true,
        false,
        false,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat("Tag2 is cleared", builder.getTag2(), equalTo(0L));
  }

  @Test
  void testTransformPostExportClearSourceRouteDistinguisher() {
    Builder builder =
        _baseBgpRouteBuilder.setSourceRouteDistinguisher(RouteDistinguisher.parse("1.1.1.1:1"));
    transformBgpRoutePostExport(
        builder,
        false,
        true,
        false,
        false,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(builder.build().getSourceRouteDistinguisher(), nullValue());
  }

  @Test
  void testTransformPostExportClearColors() {
    Builder builder = _baseBgpRouteBuilder.setColor(5L).setColor2(6L);
    transformBgpRoutePostExport(
        builder,
        false,
        true,
        false,
        false,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat("Color is cleared", builder.getColor(), equalTo(0L));
    assertThat("Color2 is cleared", builder.getColor2(), equalTo(0L));
  }

  @Test
  void testTransformPostExportClearTag() {
    Builder builder = _baseBgpRouteBuilder.setTag(MAX_TAG);
    transformBgpRoutePostExport(
        builder,
        true,
        true,
        false,
        false,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat("Tag is cleared", builder.getTag(), equalTo(UNSET_ROUTE_TAG));

    builder.setTag(MAX_TAG);
    transformBgpRoutePostExport(
        builder,
        false,
        true,
        false,
        false,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat("Tag is cleared", builder.getTag(), equalTo(UNSET_ROUTE_TAG));
  }

  @Test
  void testTransformPostExportCommunities() {
    CommunitySet mixedComms =
        CommunitySet.of(StandardCommunity.of(5), ExtendedCommunity.parse("1:1:1"));

    // Nothing sent
    Builder builder = _baseBgpRouteBuilder.setCommunities(mixedComms).build().toBuilder();
    transformBgpRoutePostExport(
        builder,
        true,
        true,
        false,
        false,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat("Communities cleared", builder.getCommunities(), equalTo(CommunitySet.empty()));

    // only standard sent
    builder = _baseBgpRouteBuilder.setCommunities(mixedComms).build().toBuilder();
    transformBgpRoutePostExport(
        builder,
        true,
        true,
        true,
        false,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(
        "Only standard communities",
        builder.getCommunities().getCommunities(),
        equalTo(mixedComms.getStandardCommunities()));

    // only extended sent
    builder = _baseBgpRouteBuilder.setCommunities(mixedComms).build().toBuilder();
    transformBgpRoutePostExport(
        builder,
        true,
        true,
        false,
        true,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(
        "Only extended communities",
        builder.getCommunities().getCommunities(),
        equalTo(mixedComms.getExtendedCommunities()));

    // both sent
    builder = _baseBgpRouteBuilder.setCommunities(mixedComms).build().toBuilder();
    transformBgpRoutePostExport(
        builder,
        true,
        true,
        true,
        true,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat("All communities", builder.getCommunities(), equalTo(mixedComms));
  }

  @Test
  void testRemoveNonTransitiveExtendedCommunities() {
    StandardCommunity standard = StandardCommunity.of(5);
    // Transitive bit clear (type octet high bit 0x40 == 0): crosses AS boundaries.
    ExtendedCommunity transitiveExt = ExtendedCommunity.target(65000, 100);
    assertTrue(transitiveExt.isTransitive());
    // Transitive bit set (non-transitive): the generic Junos literal "65000:672277L:36867" whose
    // type octet 0xFD has 0x40 set.
    ExtendedCommunity nonTransitiveExt = ExtendedCommunity.parse("65000:672277L:36867");
    assertFalse(nonTransitiveExt.isTransitive());

    // Non-transitive extended community is removed; standard and transitive extended remain.
    assertThat(
        removeNonTransitiveExtendedCommunities(
            CommunitySet.of(standard, transitiveExt, nonTransitiveExt)),
        equalTo(CommunitySet.of(standard, transitiveExt)));

    // No non-transitive extended communities: returns the same instance (no allocation).
    CommunitySet allTransitive = CommunitySet.of(standard, transitiveExt);
    assertThat(removeNonTransitiveExtendedCommunities(allTransitive), equalTo(allTransitive));

    // Empty set is unchanged.
    assertThat(
        removeNonTransitiveExtendedCommunities(CommunitySet.empty()),
        equalTo(CommunitySet.empty()));
  }

  @Test
  void testTransformPostExportNonTransitiveExtendedCommunities() {
    ExtendedCommunity transitiveExt = ExtendedCommunity.target(65000, 100);
    ExtendedCommunity nonTransitiveExt = ExtendedCommunity.parse("65000:672277L:36867");
    CommunitySet comms = CommunitySet.of(StandardCommunity.of(5), transitiveExt, nonTransitiveExt);

    // eBGP outside a confederation: non-transitive extended community is dropped.
    Builder builder = _baseBgpRouteBuilder.setCommunities(comms).build().toBuilder();
    transformBgpRoutePostExport(
        builder,
        true,
        true,
        true,
        true,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(
        builder.getCommunities(), equalTo(CommunitySet.of(StandardCommunity.of(5), transitiveExt)));

    // eBGP within a confederation: all communities preserved.
    builder = _baseBgpRouteBuilder.setCommunities(comms).build().toBuilder();
    transformBgpRoutePostExport(
        builder,
        true,
        true,
        true,
        true,
        ConfedSessionType.WITHIN_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(builder.getCommunities(), equalTo(comms));

    // eBGP across a confederation border (true AS boundary): non-transitive dropped.
    builder = _baseBgpRouteBuilder.setCommunities(comms).build().toBuilder();
    transformBgpRoutePostExport(
        builder,
        true,
        true,
        true,
        true,
        ConfedSessionType.ACROSS_CONFED_BORDER,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(
        builder.getCommunities(), equalTo(CommunitySet.of(StandardCommunity.of(5), transitiveExt)));

    // iBGP: all communities preserved.
    builder = _baseBgpRouteBuilder.setCommunities(comms).build().toBuilder();
    transformBgpRoutePostExport(
        builder,
        false,
        true,
        true,
        true,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(builder.getCommunities(), equalTo(comms));
  }

  @Test
  void testTransformPostExportPrependAs() {
    AsPath baseAsPath = AsPath.of(ImmutableList.of(AsSet.of(777), AsSet.confed(888)));
    // Prepend own as
    _baseBgpRouteBuilder.setAsPath(baseAsPath);
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        true,
        true,
        false,
        false,
        ConfedSessionType.NO_CONFED,
        1,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(
        _baseBgpRouteBuilder.getAsPath(),
        equalTo(
            AsPath.of(
                ImmutableList.<AsSet>builder()
                    .add(AsSet.of(1))
                    .addAll(baseAsPath.getAsSets())
                    .build())));

    // Prepend own as across border
    resetDefaultRouteBuilders();
    _baseBgpRouteBuilder.setAsPath(baseAsPath);
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        true,
        true,
        false,
        false,
        ConfedSessionType.ACROSS_CONFED_BORDER,
        2,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(
        _baseBgpRouteBuilder.getAsPath(),
        equalTo(
            AsPath.of(ImmutableList.<AsSet>builder().add(AsSet.of(2)).add(AsSet.of(777)).build())));

    // Prepend confederation AS set
    resetDefaultRouteBuilders();
    _baseBgpRouteBuilder.setAsPath(baseAsPath);
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        true,
        true,
        false,
        false,
        ConfedSessionType.WITHIN_CONFED,
        4,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(
        _baseBgpRouteBuilder.getAsPath(),
        equalTo(
            AsPath.of(
                ImmutableList.<AsSet>builder()
                    .add(AsSet.confed(4))
                    .addAll(baseAsPath.getAsSets())
                    .build())));

    // Do not prepend for IBGP
    resetDefaultRouteBuilders();
    _baseBgpRouteBuilder.setAsPath(baseAsPath);
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        false,
        true,
        false,
        false,
        ConfedSessionType.NO_CONFED,
        5,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(_baseBgpRouteBuilder.getAsPath(), equalTo(baseAsPath));

    // Do not prepend for IBGP within confed
    resetDefaultRouteBuilders();
    _baseBgpRouteBuilder.setAsPath(baseAsPath);
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        false,
        true,
        false,
        false,
        ConfedSessionType.WITHIN_CONFED,
        6,
        DEST_IP,
        Ip.ZERO,
        null,
        false);
    assertThat(_baseBgpRouteBuilder.getAsPath(), equalTo(baseAsPath));
  }

  @Test
  void testTransformPostExportNextHopIp() {
    Ip nextHopIp = Ip.parse("1.2.3.4");
    _baseBgpRouteBuilder.setNextHop(NextHopDiscard.instance());

    // Pure eBGP, not set by the policy
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        true,
        true,
        false,
        false,
        ConfedSessionType.NO_CONFED,
        1,
        nextHopIp,
        DEST_IP,
        null,
        false);
    assertThat(_baseBgpRouteBuilder.getNextHopIp(), equalTo(nextHopIp));

    // eBGP across confederation border
    _baseBgpRouteBuilder.setNextHop(NextHopDiscard.instance());
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        true,
        true,
        false,
        false,
        ConfedSessionType.ACROSS_CONFED_BORDER,
        1,
        nextHopIp,
        DEST_IP,
        null,
        false);
    assertThat(_baseBgpRouteBuilder.getNextHopIp(), equalTo(nextHopIp));

    // eBGP within confederation -- change
    _baseBgpRouteBuilder.setNextHop(NextHopDiscard.instance());
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        true,
        true,
        false,
        false,
        ConfedSessionType.WITHIN_CONFED,
        1,
        nextHopIp,
        DEST_IP,
        null,
        false);
    assertThat(_baseBgpRouteBuilder.getNextHopIp(), equalTo(nextHopIp));

    // iBGP no confederation -- no change
    _baseBgpRouteBuilder.setNextHop(NextHopDiscard.instance());
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        false,
        true,
        false,
        false,
        ConfedSessionType.NO_CONFED,
        1,
        nextHopIp,
        DEST_IP,
        null,
        false);
    assertThat(_baseBgpRouteBuilder.getNextHopIp(), equalTo(DEST_IP));

    // iBGP within confederation -- no change
    _baseBgpRouteBuilder.setNextHop(NextHopDiscard.instance());
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        false,
        true,
        false,
        false,
        ConfedSessionType.WITHIN_CONFED,
        1,
        nextHopIp,
        DEST_IP,
        null,
        false);
    assertThat(_baseBgpRouteBuilder.getNextHopIp(), equalTo(DEST_IP));

    // eBGP within confederation, unset original IP -- overwrite
    _baseBgpRouteBuilder.setNextHop(NextHopDiscard.instance());
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        true,
        true,
        false,
        false,
        ConfedSessionType.WITHIN_CONFED,
        1,
        nextHopIp,
        null,
        null,
        false);
    assertThat(_baseBgpRouteBuilder.getNextHopIp(), equalTo(nextHopIp));

    // iBGP no confederation, unset original IP -- overwrite
    _baseBgpRouteBuilder.setNextHop(NextHopDiscard.instance());
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        false,
        true,
        false,
        false,
        ConfedSessionType.NO_CONFED,
        1,
        nextHopIp,
        null,
        null,
        false);
    assertThat(_baseBgpRouteBuilder.getNextHopIp(), equalTo(nextHopIp));

    // iBGP within confederation, unset original IP -- overwrite
    _baseBgpRouteBuilder.setNextHop(NextHopDiscard.instance());
    transformBgpRoutePostExport(
        _baseBgpRouteBuilder,
        false,
        true,
        false,
        false,
        ConfedSessionType.WITHIN_CONFED,
        1,
        nextHopIp,
        null,
        null,
        false);
    assertThat(_baseBgpRouteBuilder.getNextHopIp(), equalTo(nextHopIp));
  }

  @Test
  void testTransformGeneratedRouteWithAttrPolicy() {
    NetworkFactory nf = new NetworkFactory();
    Configuration c =
        nf.configurationBuilder()
            .setHostname("c")
            .setConfigurationFormat(ConfigurationFormat.ARISTA)
            .build();
    StandardCommunity community = StandardCommunity.of(1L);
    Bgpv4Route result =
        convertGeneratedRouteToBgp(
            GeneratedRoute.builder().setNetwork(Prefix.ZERO).setDiscard(true).build(),
            nf.routingPolicyBuilder()
                .setOwner(c)
                .setStatements(
                    ImmutableList.of(
                        new SetCommunities(new LiteralCommunitySet(CommunitySet.of(community))),
                        Statements.ReturnTrue.toStaticStatement()))
                .build(),
            Ip.parse("1.1.1.1"),
            NextHopIp.of(Ip.parse("1.1.1.1")),
            true);

    assertThat(result.getCommunities().getCommunities(), equalTo(ImmutableSet.of(community)));
  }

  @Test
  void testAllowAsPathOutEmptyAsPath() {
    long peerAs = 1L;
    AsPath asPath = AsPath.empty();
    for (AllowRemoteAsOutMode mode : AllowRemoteAsOutMode.values()) {
      assertTrue(allowAsPathOut(asPath, peerAs, mode));
    }
  }

  @Test
  void testAllowAsPathOutAlways() {
    long peerAs = 1L;
    AsPath asPath = AsPath.ofSingletonAsSets(peerAs);
    assertTrue(allowAsPathOut(asPath, peerAs, ALWAYS));
  }

  @Test
  void testAllowAsPathOutNever() {
    long peerAs = 1L;
    assertFalse(allowAsPathOut(AsPath.ofSingletonAsSets(peerAs), peerAs, NEVER));
    assertFalse(allowAsPathOut(AsPath.ofSingletonAsSets(2L, peerAs), peerAs, NEVER));
    assertTrue(allowAsPathOut(AsPath.ofSingletonAsSets(2L), peerAs, NEVER));
  }

  @Test
  void testAllowAsPathOutExceptFirst() {
    long peerAs = 1L;
    assertFalse(allowAsPathOut(AsPath.ofSingletonAsSets(peerAs), peerAs, EXCEPT_FIRST));
    assertTrue(allowAsPathOut(AsPath.ofSingletonAsSets(2L, peerAs), peerAs, EXCEPT_FIRST));
    assertTrue(allowAsPathOut(AsPath.ofSingletonAsSets(2L), peerAs, EXCEPT_FIRST));
  }

  @Test
  void testAllowAsPathOutExceptReceivedFrom() {
    long peerAs = 1L;
    // AS-path filtering is disabled for EXCEPT_RECEIVED_FROM — always allows
    assertTrue(allowAsPathOut(AsPath.ofSingletonAsSets(peerAs), peerAs, EXCEPT_RECEIVED_FROM));
    assertTrue(allowAsPathOut(AsPath.ofSingletonAsSets(2L, peerAs), peerAs, EXCEPT_RECEIVED_FROM));
    assertTrue(allowAsPathOut(AsPath.ofSingletonAsSets(2L), peerAs, EXCEPT_RECEIVED_FROM));
  }

  @Test
  void testReceivedFromPeer() {
    Ip peerIp = Ip.parse("10.0.0.1");
    Ip otherIp = Ip.parse("10.0.0.2");
    Ip linkLocalIp = Ip.parse("169.254.0.1");

    // ReceivedFromIp: matches if IP equals peer IP
    assertTrue(receivedFromPeer(ReceivedFromIp.of(peerIp), peerIp));
    assertFalse(receivedFromPeer(ReceivedFromIp.of(otherIp), peerIp));

    // ReceivedFromInterface: matches if link-local IP equals peer IP
    assertTrue(receivedFromPeer(ReceivedFromInterface.of("eth0", linkLocalIp), linkLocalIp));
    assertFalse(receivedFromPeer(ReceivedFromInterface.of("eth0", linkLocalIp), peerIp));

    // ReceivedFromSelf: never matches
    assertFalse(receivedFromPeer(ReceivedFromSelf.instance(), peerIp));
  }

  @Test
  void testToBgpv4RouteFromAggregate() {
    Prefix network = Prefix.parse("1.0.0.0/8");
    Ip routerId = Ip.parse("1.1.1.1");
    AsPath asPath = AsPath.ofSingletonAsSets(65000L);

    // installInMainRib=true => routing (installed in main RIB)
    Bgpv4Route routing =
        BgpProtocolHelper.toBgpv4Route(
            BgpAggregate.of(network, null, null, null), null, 200, routerId, asPath);
    assertFalse(routing.getNonRouting());

    // installInMainRib=false (e.g. advertise-only) => non-routing
    Bgpv4Route nonRouting =
        BgpProtocolHelper.toBgpv4Route(
            BgpAggregate.of(network, null, null, null, false), null, 200, routerId, asPath);
    assertTrue(nonRouting.getNonRouting());
  }

  @Test
  void testToBgpv4RouteFromAggregateAsPath() {
    Prefix network = Prefix.parse("1.0.0.0/8");
    Ip routerId = Ip.parse("1.1.1.1");

    // The AS_PATH passed in is assigned to the generated aggregate verbatim.
    Bgpv4Route withAsPath =
        BgpProtocolHelper.toBgpv4Route(
            BgpAggregate.of(network, null, null, null),
            null,
            200,
            routerId,
            AsPath.ofSingletonAsSets(65000L));
    assertThat(withAsPath.getAsPath(), equalTo(AsPath.ofSingletonAsSets(65000L)));

    Bgpv4Route emptyAsPath =
        BgpProtocolHelper.toBgpv4Route(
            BgpAggregate.of(network, null, null, null), null, 200, routerId, AsPath.empty());
    assertThat(emptyAsPath.getAsPath(), equalTo(AsPath.empty()));
  }
}
