package org.batfish.dataplane.ibdp;

import static com.google.common.base.MoreObjects.firstNonNull;
import static com.google.common.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;
import static org.batfish.common.util.BgpRouteUtil.convertNonBgpRouteToBgpRoute;
import static org.batfish.common.util.CollectionUtil.toImmutableSortedMap;
import static org.batfish.common.util.CollectionUtil.toOrderedHashCode;
import static org.batfish.datamodel.BgpRoute.DEFAULT_LOCAL_PREFERENCE;
import static org.batfish.datamodel.MultipathEquivalentAsPathMatchMode.EXACT_PATH;
import static org.batfish.datamodel.OriginMechanism.GENERATED;
import static org.batfish.datamodel.OriginMechanism.LEARNED;
import static org.batfish.datamodel.OriginMechanism.NETWORK;
import static org.batfish.datamodel.OriginMechanism.REDISTRIBUTE;
import static org.batfish.datamodel.routing_policy.Environment.Direction.IN;
import static org.batfish.datamodel.routing_policy.Environment.Direction.OUT;
import static org.batfish.dataplane.ibdp.DataplaneUtil.messageQueueStream;
import static org.batfish.dataplane.protocols.BgpProtocolHelper.toBgpv4Route;
import static org.batfish.dataplane.protocols.BgpProtocolHelper.transformBgpRouteOnImport;
import static org.batfish.dataplane.rib.RibDelta.importDeltaToBuilder;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.HashMultiset;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.ImmutableSortedSet;
import com.google.common.collect.Iterables;
import com.google.common.collect.Multimap;
import com.google.common.collect.MultimapBuilder;
import com.google.common.collect.Multiset;
import com.google.common.collect.Sets;
import com.google.common.collect.Streams;
import com.google.common.graph.ValueGraph;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.SortedMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AbstractRouteDecorator;
import org.batfish.datamodel.AnnotatedRoute;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpAdvertisement;
import org.batfish.datamodel.BgpAdvertisement.BgpAdvertisementType;
import org.batfish.datamodel.BgpPeerConfig;
import org.batfish.datamodel.BgpPeerConfigId;
import org.batfish.datamodel.BgpProcess;
import org.batfish.datamodel.BgpRoute;
import org.batfish.datamodel.BgpSessionProperties;
import org.batfish.datamodel.BgpTieBreaker;
import org.batfish.datamodel.BgpVrfLeakConfig;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Bgpv4ToEvpnVrfLeakConfig;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.EvpnRoute;
import org.batfish.datamodel.EvpnToBgpv4VrfLeakConfig;
import org.batfish.datamodel.EvpnType3Route;
import org.batfish.datamodel.EvpnType5Route;
import org.batfish.datamodel.GeneratedRoute;
import org.batfish.datamodel.GenericRibReadOnly;
import org.batfish.datamodel.HasReadableAsPath;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.KernelRoute;
import org.batfish.datamodel.MultipathEquivalentAsPathMatchMode;
import org.batfish.datamodel.NetworkConfigurations;
import org.batfish.datamodel.OriginMechanism;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.PrefixTrieMultiMap;
import org.batfish.datamodel.ReceivedFromIp;
import org.batfish.datamodel.ReceivedFromSelf;
import org.batfish.datamodel.ResolutionRestriction;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.bgp.AddressFamily;
import org.batfish.datamodel.bgp.AddressFamily.Type;
import org.batfish.datamodel.bgp.BgpAggregate;
import org.batfish.datamodel.bgp.BgpTopology;
import org.batfish.datamodel.bgp.BgpTopology.EdgeId;
import org.batfish.datamodel.bgp.EvpnAddressFamily;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.bgp.RouteDistinguisher;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.dataplane.rib.RibGroup;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopIp;
import org.batfish.datamodel.route.nh.NextHopVrf;
import org.batfish.datamodel.routing_policy.Environment.Direction;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.tracking.TrackMethodEvaluator;
import org.batfish.datamodel.tracking.TrackMethodEvaluatorProvider;
import org.batfish.datamodel.tracking.TrackMethods;
import org.batfish.datamodel.vxlan.Layer2Vni;
import org.batfish.dataplane.protocols.BgpProtocolHelper;
import org.batfish.dataplane.protocols.GeneratedRouteHelper;
import org.batfish.dataplane.rib.BgpRib;
import org.batfish.dataplane.rib.Bgpv4Rib;
import org.batfish.dataplane.rib.EvpnMasterRib;
import org.batfish.dataplane.rib.Rib;
import org.batfish.dataplane.rib.RibDelta;
import org.batfish.dataplane.rib.RibDelta.Builder;
import org.batfish.dataplane.rib.RouteAdvertisement;
import org.batfish.dataplane.rib.RouteAdvertisement.Reason;

/**
 * BGP routing process. A dataplane counter-part of {@link BgpProcess}. Maintains state necessary
 * for exchange of BGP routing messages.
 */
@ParametersAreNonnullByDefault
final class BgpRoutingProcess implements RoutingProcess<BgpTopology, BgpRoute<?, ?>> {
  /** Configuration for this process */
  private final @Nonnull BgpProcess _process;

  /** Parent node configuration */
  @Deprecated private final @Nonnull Configuration _c;

  /**
   * Whether routes should be exported from the BGP RIB (as opposed to directly from the main RIB).
   *
   * <p>For those familiar with vendor semantics: if set to {@code true}, the BGP routing process
   * models IOS behavior, and the BGP RIB will contain all active BGP routes (including local routes
   * resulting from redistribution, network statements, and aggregate routes). If set to {@code
   * false}, the routing process follows the Juniper model, where routes are redistributed +
   * exported directly from the main RIB.
   */
  private final boolean _exportFromBgpRib;

  /**
   * Whether {@link BgpAggregate BGP aggregates} should be generated using routes in the main RIB
   * (Arista-like behavior) or in the BGP RIB (Cisco-like behavior).
   */
  private final boolean _generateAggregatesFromMainRib;

  /**
   * Source for assigning path IDs to routes upon export when sending additional paths. The values
   * indicate the last path ID generated for a route with the keyed prefix.
   */
  private final @Nonnull ConcurrentMap<Prefix, Integer> _pathIdGenerators;

  /**
   * Map indicating what path ID this process uses when exporting a given route. Keys can be:
   *
   * <ul>
   *   <li>Routes in our BGP RIB (pre-export)
   *   <li>Non-BGP routes in our main RIB (pre-export), if we do not {@link #_exportFromBgpRib}
   *   <li>BGP routes resulting from applying {@link #processNeighborSpecificGeneratedRoute} to
   *       {@link BgpPeerConfig#getGeneratedRoutes() neighbor-specific generated routes}
   * </ul>
   */
  private final @Nonnull ConcurrentMap<AbstractRouteDecorator, Integer> _routesToPathIds;

  private final @Nonnull PrefixTrieMultiMap<BgpAggregate> _aggregates;

  private final @Nonnull RoutingPolicies _policies;
  private final @Nullable RoutingPolicy _tableMapPolicy;
  private final @Nonnull String _hostname;

  /** Name of our VRF */
  private final @Nonnull String _vrfName;

  /** Reference to the parent {@link VirtualRouter} main RIB (read-only). */
  private final @Nonnull GenericRibReadOnly<AnnotatedRoute<AbstractRoute>> _mainRib;

  /** Current BGP topology */
  private @Nonnull BgpTopology _topology;

  /** Metadata about propagated prefixes to/from neighbors */
  private @Nonnull PrefixTracer _prefixTracer;

  /** Route dependency tracker for BGP IPv4 aggregate routes */
  @Nonnull
  BgpRouteDependencyTracker<Bgpv4Route, AbstractRoute> _bgpAggDeps =
      new BgpRouteDependencyTracker<>();

  /** All BGP neighbor that speaks IPv4 unicast address family that we know of */
  @Nonnull ImmutableSortedSet<EdgeId> _bgpv4Edges;

  /**
   * Incoming EVPN type 3 advertisements into this router from each BGP neighbor that speaks EVPN
   * address family
   */
  @VisibleForTesting @Nonnull
  SortedMap<EdgeId, Queue<RouteAdvertisement<EvpnType3Route>>> _evpnType3IncomingRoutes;

  /**
   * Incoming EVPN type 5 advertisements into this router from each BGP neighbor that speaks EVPN
   * address family
   */
  @Nonnull SortedMap<EdgeId, Queue<RouteAdvertisement<EvpnType5Route>>> _evpnType5IncomingRoutes;

  /**
   * External BGP announcements to be processed upon the first iteration of BGP on this node.
   *
   * <p>Always null after that first iteration.
   */
  @Nullable Set<BgpAdvertisement> _externalAdvertisements;

  // RIBs and RIB delta builders
  /**
   * Helper RIB containing all paths obtained with external BGP, for IPv4 unicast. Only
   * advertise-external export reads it, so it is left empty unless {@link #_maintainEbgpRib}.
   */
  final @Nonnull Bgpv4Rib _ebgpv4Rib;

  /**
   * Whether {@link #_ebgpv4Rib} is maintained: some peer of this process can advertise external.
   * Decided from the peer configurations, so a session that comes up in a later round finds the RIB
   * populated.
   */
  private final boolean _maintainEbgpRib;

  // outgoing RIB deltas for the current round (i.e., deltas generated in the previous round)
  private @Nonnull RibDelta<Bgpv4Route> _ebgpv4DeltaPrev = RibDelta.empty();
  private @Nonnull RibDelta<Bgpv4Route> _ebgpv4DeltaPrevBestPath = RibDelta.empty();
  private @Nonnull RibDelta<Bgpv4Route> _bgpv4DeltaPrev = RibDelta.empty();
  private @Nonnull RibDelta<Bgpv4Route> _bgpv4DeltaPrevBestPath = RibDelta.empty();

  // copy of RIBs from prev round, for new links in the current round.
  // note that we only populate the full Prev (not PrevBestPath) versions when
  // some session has additional paths and we need to be able to send them.
  private boolean _anySessionHasAdditionalPaths = true;
  private boolean _pathIdsInitializedForAdditionalPaths;
  private @Nonnull Set<Bgpv4Route> _ebgpv4Prev;
  private @Nonnull Set<Bgpv4Route> _ebgpv4PrevBestPath;
  private @Nonnull Set<Bgpv4Route> _bgpv4Prev;
  private @Nonnull Set<Bgpv4Route> _bgpv4PrevBestPath;

  /**
   * Routes in the main RIB at the end of the previous round. Unused if {@link #_exportFromBgpRib}
   * is set.
   */
  private @Nonnull Set<AnnotatedRoute<AbstractRoute>> _mainRibPrev;

  /** Combined BGP (both iBGP and eBGP) RIB, for IPv4 unicast */
  @Nonnull Bgpv4Rib _bgpv4Rib;

  /** {@link RibDelta} representing changes to {@link #_bgpv4Rib} in the current iteration */
  private @Nonnull Builder<Bgpv4Route> _bgpv4DeltaBuilder = RibDelta.builder();

  /** {@link RibDelta} representing changes to {@link #_ebgpv4Rib} in the current iteration */
  private @Nonnull Builder<Bgpv4Route> _ebgpv4DeltaBuilder = RibDelta.builder();

  /**
   * {@link RibDelta} representing changes to {@link #_bgpv4Rib} best path routes in the current
   * iteration
   */
  private @Nonnull Builder<Bgpv4Route> _bgpv4DeltaBestPathBuilder = RibDelta.builder();

  /**
   * {@link RibDelta} representing changes to {@link #_ebgpv4Rib} best path routes in the current
   * iteration
   */
  private @Nonnull Builder<Bgpv4Route> _ebgpv4DeltaBestPathBuilder = RibDelta.builder();

  /**
   * Keep track of routes we had imported from other VRF during leaking, to avoid exporting them
   * again (chain leaking).
   */
  private final @Nonnull Multiset<Bgpv4Route> _importedFromOtherVrfs = HashMultiset.create(0);

  /**
   * The previous inner round's deltas that other VRFs leaking from this one may import: {@link
   * #_bgpv4DeltaPrev} less what this VRF itself imported from other VRFs, as of the end of that
   * round. Every VRF runs its iteration, leaks included, in one parallel step, so filtering against
   * the live {@link #_importedFromOtherVrfs} raced with this VRF's own iteration and made what a
   * leak saw depend on thread timing. Sized by the round's delta rather than by everything ever
   * imported, which on a large network is the whole table. Taken only where another VRF leaks from
   * this one.
   */
  private @Nonnull List<RouteAdvertisement<Bgpv4Route>> _routesToLeakPrev = ImmutableList.of();

  /**
   * As {@link #_routesToLeakPrev}, but for every path of {@link #_bgpv4Rib}, selected or not. Empty
   * unless a leak {@link Bgpv4ToEvpnVrfLeakConfig#getLeakAllPaths asks for them}.
   */
  private @Nonnull RibDelta<Bgpv4Route> _allPathsToLeakPrev = RibDelta.empty();

  /** Whether another VRF of this node leaks BGP routes from this one, as BGP or EVPN. */
  private final boolean _isBgpLeakSource;

  /**
   * What each BGP leak has imported: the route as the source holds it, mapped to the route as this
   * VRF imported it. Per leak rather than per source VRF, since two leaks from one VRF apply their
   * own policies. Lets a leak withdraw what it imported.
   */
  private final @Nonnull Map<BgpVrfLeakConfig, Map<Bgpv4Route, Bgpv4Route>> _leakedByConfig =
      new LinkedHashMap<>(0);

  /**
   * The source routes, per leak, whose last evaluation by the leak's import policy read a watched
   * track, accepted or not. These are the only ones a change of the tracks can change; see {@link
   * #reevaluateCrossVrfV4Routes}.
   */
  private final @Nonnull Map<BgpVrfLeakConfig, Set<Bgpv4Route>> _trackDependentByConfig =
      new LinkedHashMap<>(0);

  /**
   * Whether this process's BGP leaks must be re-run in full this topology iteration, because the
   * watched tracks changed. Consumed by the first leak pass that sees it.
   */
  private boolean _leakReevaluationPending;

  /** eBGP RIB for EVPN type 3 routes */
  private @Nonnull EvpnMasterRib<EvpnType3Route> _ebgpType3EvpnRib;

  /** iBGP RIB for EVPN type 3 routes */
  private @Nonnull EvpnMasterRib<EvpnType3Route> _ibgpType3EvpnRib;

  /** Combined RIB for EVPN type 3 routes */
  private @Nonnull EvpnMasterRib<EvpnType3Route> _evpnType3Rib;

  /** eBGP RIB for EVPN type 5 routes */
  private @Nonnull EvpnMasterRib<EvpnType5Route> _ebgpType5EvpnRib;

  /** iBGP RIB for EVPN type 5 routes */
  private @Nonnull EvpnMasterRib<EvpnType5Route> _ibgpType5EvpnRib;

  /**
   * Type 5 routes this device originates, from which the one to advertise is selected. Separate
   * from {@link #_evpnType5Rib}, where routes received with the same route distinguisher compete
   * too.
   */
  private final @Nonnull EvpnMasterRib<EvpnType5Route> _localType5EvpnRib;

  /** Combined RIB for EVPN type 5 routes */
  private @Nonnull EvpnMasterRib<EvpnType5Route> _evpnType5Rib;

  /** Builder for constructing {@link RibDelta} for routes in {@link #_evpnType3Rib} */
  private @Nonnull Builder<EvpnType3Route> _evpnType3DeltaBuilder = RibDelta.builder();

  /** Builder for constructing {@link RibDelta} for routes in {@link #_evpnType5Rib} */
  private @Nonnull Builder<EvpnType5Route> _evpnType5DeltaBuilder = RibDelta.builder();

  /** {@link RibDelta} representing last round's changes to {@link #_evpnType3Rib} */
  private @Nonnull RibDelta<EvpnType3Route> _evpnType3DeltaPrev = RibDelta.empty();

  /** {@link RibDelta} representing last round's changes to {@link #_evpnType5Rib} */
  private @Nonnull RibDelta<EvpnType5Route> _evpnType5DeltaPrev = RibDelta.empty();

  /** Keep track of EVPN type 3 routes initialized from our own VNI settings */
  private @Nonnull RibDelta<EvpnType3Route> _evpnInitializationDelta;

  /**
   * Delta builder for vendors that announce networks to all neighbors regardless of whether they
   * have that network in their main RIB
   */
  private @Nonnull RibDelta<AnnotatedRoute<AbstractRoute>>
      _mainRibIndependentNetworkInitializationDelta;

  /** Delta builder for routes that must be propagated to the main RIB */
  private @Nonnull RibDelta.Builder<BgpRoute<?, ?>> _toMainRib = RibDelta.builder();

  /* Indicates whether this BGP process has been initialized. */
  private boolean _initialized = false;

  /** Changed main RIB routes to be redistributed. Unused if {@link #_exportFromBgpRib} is set. */
  private @Nonnull RibDelta<AnnotatedRoute<AbstractRoute>> _mainRibDelta;

  /** Set of edges (sessions) that came up since previous topology update */
  private Set<EdgeId> _evpnEdgesWentUp = ImmutableSet.of();

  /** Set of edges (sessions) that came up since previous topology update */
  private Set<EdgeId> _unicastEdgesWentUp = ImmutableSet.of();

  /**
   * The neighbor-specific generated routes each IPv4 unicast session last pulled from this process,
   * after export processing. Neighbors pull every round; this is what lets a round send only the
   * routes whose activation changed. Written concurrently by neighbors pulling distinct edges.
   */
  private final Map<EdgeId, Set<Bgpv4Route>> _generatedRoutesSentByEdge = new ConcurrentHashMap<>();

  /**
   * Type 3 routes that were created locally (across all VRFs). Save them so that if new sessions
   * come up, we can easily send out the updates
   */
  private @Nonnull RibDelta<EvpnType3Route> _localType3Routes = RibDelta.empty();

  /** Type 5 route advertisements that have been sent to neighbors. */
  private final @Nonnull RibDelta.Builder<EvpnType5Route> _evpnType5Advertisements =
      RibDelta.builder();

  /**
   * The values of BGP-process-specific watched tracks for the current iteration. Used with {@link
   * #_successfulWatchedTracksPrev} to compute {@link #_successfulWatchedTracksChanged}, and passed
   * to BGP routing policy evaluation for policies that reference tracks.
   *
   * <p>Since this node may be pulled from prior to its own execution in the BGP schedule, this
   * field must be updated prior to the running of schedules.
   */
  private @Nonnull Set<String> _successfulWatchedTracks;

  /**
   * The values of BGP-process-specific watched tracks for the prior iteration. Used with {@link
   * #_successfulWatchedTracks} to compute {@link #_successfulWatchedTracksChanged}.
   *
   * <p>Since this node may be pulled from prior to its own execution in the BGP schedule, this
   * field must be updated prior to the running of schedules.
   */
  private @Nonnull Set<String> _successfulWatchedTracksPrev;

  /**
   * Helper to avoid recomputation of track states for each neighbor pulling from this process in a
   * given iteration. Used to determine whether to re-evaluate all routes on export rather than just
   * routes from deltas. Computed by comparing {@link #_successfulWatchedTracks} and {@link
   * #_successfulWatchedTracksPrev}.
   *
   * <p>Since this node may be pulled from prior to its own execution in the BGP schedule, this
   * field must be updated prior to the running of schedules.
   */
  private boolean _successfulWatchedTracksChanged;

  private static final Logger LOGGER = LogManager.getLogger(BgpRoutingProcess.class);

  private static final Comparator<AbstractRouteDecorator> PATH_ID_ROUTE_COMPARATOR =
      Comparator.comparingInt(AbstractRouteDecorator::hashCode)
          .thenComparing(AbstractRouteDecorator::toString);

  /**
   * Create a new BGP process
   *
   * @param process the {@link BgpProcess} -- configuration for this routing process
   * @param configuration the parent {@link Configuration}
   * @param vrfName name of the VRF this process is in
   * @param mainRib take in a reference to MainRib for read-only use (e.g., getting IGP cost to
   */
  BgpRoutingProcess(
      BgpProcess process,
      Configuration configuration,
      String vrfName,
      Rib mainRib,
      BgpTopology topology,
      PrefixTracer prefixTracer) {
    _process = process;
    _c = configuration;
    _hostname = configuration.getHostname();
    _policies = RoutingPolicies.from(configuration);
    // Both BGP and BGP-to-EVPN leaks read what this VRF offers to leak.
    _isBgpLeakSource =
        configuration.getVrfs().values().stream()
            .map(Vrf::getVrfLeakConfig)
            .filter(Objects::nonNull)
            .flatMap(leaks ->
                Stream.concat(
                    leaks.getBgpVrfLeakConfigs().stream().map(BgpVrfLeakConfig::getImportFromVrf),
                    leaks.getBgpv4ToEvpnVrfLeakConfigs().stream()
                        .map(Bgpv4ToEvpnVrfLeakConfig::getImportFromVrf)))
            .anyMatch(vrfName::equals);
    _tableMapPolicy =
        Optional.ofNullable(process.getTableMapPolicy()).flatMap(_policies::get).orElse(null);
    _vrfName = vrfName;
    _mainRib = mainRib;
    _topology = topology;
    _prefixTracer = prefixTracer;

    _exportFromBgpRib = configuration.getExportBgpFromBgpRib();
    _generateAggregatesFromMainRib = configuration.getGenerateBgpAggregatesFromMainRib();

    _pathIdGenerators = new ConcurrentHashMap<>();
    _routesToPathIds = new ConcurrentHashMap<>();

    // Message queues start out empty
    _bgpv4Edges = ImmutableSortedSet.of();
    _evpnType3IncomingRoutes = ImmutableSortedMap.of();
    _evpnType5IncomingRoutes = ImmutableSortedMap.of();

    _successfulWatchedTracks = ImmutableSet.of();
    _successfulWatchedTracksPrev = ImmutableSet.of();

    // Initialize all RIBs
    BgpTieBreaker bestPathTieBreaker =
        firstNonNull(_process.getTieBreaker(), BgpTieBreaker.ARRIVAL_ORDER);
    MultipathEquivalentAsPathMatchMode multiPathMatchMode =
        firstNonNull(_process.getMultipathEquivalentAsPathMatchMode(), EXACT_PATH);
    boolean clusterListAsIbgpCost = _process.getClusterListAsIbgpCost();
    MedComparisonScope medComparisonScope = _process.getMedComparisonScope();
    ResolutionRestriction<AnnotatedRoute<AbstractRoute>> nextHopIpResolverRestriction;
    String nextHopIpResolverRestrictionPolicyName = process.getNextHopIpResolverRestrictionPolicy();
    if (nextHopIpResolverRestrictionPolicyName == null) {
      nextHopIpResolverRestriction = ResolutionRestriction.alwaysTrue();
    } else {
      nextHopIpResolverRestriction =
          configuration.getRoutingPolicies().get(nextHopIpResolverRestrictionPolicyName)
              ::processReadOnly;
    }
    _ebgpv4Rib =
        new Bgpv4Rib(
            _mainRib,
            bestPathTieBreaker,
            _process.getMultipathEbgp() ? null : 1,
            multiPathMatchMode,
            clusterListAsIbgpCost,
            medComparisonScope,
            _process.getLocalOriginationTypeTieBreaker(),
            _process.getNetworkNextHopIpTieBreaker(),
            _process.getRedistributeNextHopIpTieBreaker(),
            nextHopIpResolverRestriction);
    _maintainEbgpRib =
        _process
            .allPeerConfigsStream()
            .map(BgpPeerConfig::getIpv4UnicastAddressFamily)
            .filter(Objects::nonNull)
            .anyMatch(af -> af.getAddressFamilyCapabilities().getAdvertiseExternal());
    _bgpv4Rib =
        new Bgpv4Rib(
            _mainRib,
            bestPathTieBreaker,
            _process.getMultipathEbgp() || _process.getMultipathIbgp() ? null : 1,
            multiPathMatchMode,
            clusterListAsIbgpCost,
            medComparisonScope,
            _process.getLocalOriginationTypeTieBreaker(),
            _process.getNetworkNextHopIpTieBreaker(),
            _process.getRedistributeNextHopIpTieBreaker(),
            nextHopIpResolverRestriction);
    if (configuration.getVrfs().values().stream()
        .map(Vrf::getVrfLeakConfig)
        .filter(Objects::nonNull)
        .flatMap(leaks -> leaks.getBgpv4ToEvpnVrfLeakConfigs().stream())
        .anyMatch(leak -> leak.getLeakAllPaths() && leak.getImportFromVrf().equals(vrfName))) {
      _bgpv4Rib.trackAllPaths();
    }

    _mainRibDelta = RibDelta.empty();

    // EVPN Ribs
    _ebgpType3EvpnRib =
        new EvpnMasterRib<>(
            bestPathTieBreaker,
            multiPathMatchMode,
            clusterListAsIbgpCost,
            medComparisonScope,
            _process.getLocalOriginationTypeTieBreaker());
    _ibgpType3EvpnRib =
        new EvpnMasterRib<>(
            bestPathTieBreaker,
            multiPathMatchMode,
            clusterListAsIbgpCost,
            medComparisonScope,
            _process.getLocalOriginationTypeTieBreaker());
    _evpnType3Rib =
        new EvpnMasterRib<>(
            bestPathTieBreaker,
            multiPathMatchMode,
            clusterListAsIbgpCost,
            medComparisonScope,
            _process.getLocalOriginationTypeTieBreaker());
    _ebgpType5EvpnRib =
        new EvpnMasterRib<>(
            bestPathTieBreaker,
            multiPathMatchMode,
            clusterListAsIbgpCost,
            medComparisonScope,
            _process.getLocalOriginationTypeTieBreaker());
    _ibgpType5EvpnRib =
        new EvpnMasterRib<>(
            bestPathTieBreaker,
            multiPathMatchMode,
            clusterListAsIbgpCost,
            medComparisonScope,
            _process.getLocalOriginationTypeTieBreaker());
    _localType5EvpnRib =
        new EvpnMasterRib<>(
            bestPathTieBreaker,
            multiPathMatchMode,
            clusterListAsIbgpCost,
            medComparisonScope,
            _process.getLocalOriginationTypeTieBreaker());
    _evpnType5Rib =
        new EvpnMasterRib<>(
            bestPathTieBreaker,
            multiPathMatchMode,
            clusterListAsIbgpCost,
            medComparisonScope,
            _process.getLocalOriginationTypeTieBreaker());
    _evpnInitializationDelta = RibDelta.empty();
    _mainRibIndependentNetworkInitializationDelta = RibDelta.empty();
    _aggregates = new PrefixTrieMultiMap<>();
    _process.getAggregates().forEach(_aggregates::put);

    _mainRibPrev = ImmutableSet.of();
    _bgpv4Prev = ImmutableSet.of();
    _bgpv4PrevBestPath = ImmutableSet.of();
    _ebgpv4Prev = ImmutableSet.of();
    _ebgpv4PrevBestPath = ImmutableSet.of();
  }

  @Override
  public void initialize(Node n) {
    _initialized = true;
    initLocalEvpnRoutes();
    initMainRibIndependentNetworkRoutes();
  }

  /** Initialize routes that will be announced to BGP neighbors regardless of main RIB */
  public void initMainRibIndependentNetworkRoutes() {
    if (_process.getMainRibIndependentNetworkPolicy() == null) {
      return;
    }

    Builder<AnnotatedRoute<AbstractRoute>> initializationBuilder = RibDelta.builder();
    _process
        .getUnconditionalNetworkStatements()
        .forEach(network -> {
          AnnotatedRoute<AbstractRoute> route =
              annotateRoute(KernelRoute.builder().setNetwork(network).build());
          initializationBuilder.add(route);
        });
    _mainRibIndependentNetworkInitializationDelta = initializationBuilder.build();
  }

  /** Returns true if this process has been initialized */
  public boolean isInitialized() {
    return _initialized;
  }

  /**
   * Initialize incoming BGP message queues for all address families.
   *
   * @param bgpTopology source of truth for which sessions get established.
   */
  private void initBgpQueues(BgpTopology bgpTopology) {
    ValueGraph<BgpPeerConfigId, BgpSessionProperties> graph = bgpTopology.getGraph();
    // Create incoming message queues for sessions that exchange IPv4 unicast info
    _bgpv4Edges =
        getEdgeIdStream(graph, BgpPeerConfig::getIpv4UnicastAddressFamily, Type.IPV4_UNICAST)
            .collect(ImmutableSortedSet.toImmutableSortedSet(Comparator.naturalOrder()));
    // Create incoming message queues for sessions that exchange EVPN info
    List<EdgeId> evpnEdgeIds =
        getEdgeIdStream(graph, BgpPeerConfig::getEvpnAddressFamily, Type.EVPN)
            .collect(ImmutableList.toImmutableList());
    _evpnType3IncomingRoutes =
        toImmutableSortedMap(evpnEdgeIds, Function.identity(), e -> new ConcurrentLinkedQueue<>());
    _evpnType5IncomingRoutes =
        toImmutableSortedMap(evpnEdgeIds, Function.identity(), e -> new ConcurrentLinkedQueue<>());
  }

  /**
   * Return a stream of BGP topology {@link EdgeId} based on BGP neighbors configured for this BGP
   * process.
   *
   * <p>Additionally filters the neighbors based on the desired address family (family must be
   * non-null for the neighbor to be considered).
   *
   * @param graph the BGP topology graph
   * @param familyExtractor function to execute on the {@link BgpPeerConfig} that returns the
   *     desired {@link AddressFamily}. If the address family is null, the peer will be omitted from
   *     edge computation
   */
  @VisibleForTesting
  @Nonnull
  Stream<EdgeId> getEdgeIdStream(
      ValueGraph<BgpPeerConfigId, BgpSessionProperties> graph,
      Function<BgpPeerConfig, AddressFamily> familyExtractor,
      Type familyType) {
    return Streams.concat(
            _process.getActiveNeighbors().entrySet().stream()
                .filter(e -> familyExtractor.apply(e.getValue()) != null)
                .map(e -> new BgpPeerConfigId(_hostname, _vrfName, e.getKey().toPrefix(), false)),
            _process.getPassiveNeighbors().entrySet().stream()
                .filter(e -> familyExtractor.apply(e.getValue()) != null)
                .map(e -> new BgpPeerConfigId(_hostname, _vrfName, e.getKey(), true)),
            _process.getInterfaceNeighbors().entrySet().stream()
                .filter(e -> familyExtractor.apply(e.getValue()) != null)
                .map(e -> new BgpPeerConfigId(_hostname, _vrfName, e.getKey())))
        .filter(graph.nodes()::contains) // avoid missing node exceptions
        .flatMap(id ->
            graph.incidentEdges(id).stream()
                .filter(pair -> pair.nodeV().equals(id))) // get all incoming edges for this node
        .filter(edge ->
            graph
                .edgeValue(edge.nodeU(), edge.nodeV())
                .orElseThrow(() ->
                    new IllegalStateException(
                        String.format(
                            "Bgp session without session properties for edge %s -> %s",
                            edge.nodeU(), edge.nodeV())))
                .getAddressFamilies()
                .contains(familyType)) // ensure the session contains desired address family
        .map(edge -> new EdgeId(edge.nodeU(), edge.nodeV()));
  }

  @Override
  public void updateTopology(BgpTopology topology) {
    BgpTopology oldTopology = _topology;
    _topology = topology;
    initBgpQueues(_topology);
    updateAdditionalPathsPathIdState();
    // New sessions got established
    Set<EdgeId> unicastEdges =
        getEdgeIdStream(
                topology.getGraph(), BgpPeerConfig::getIpv4UnicastAddressFamily, Type.IPV4_UNICAST)
            .collect(ImmutableSet.toImmutableSet());
    _unicastEdgesWentUp =
        Sets.difference(
            unicastEdges,
            getEdgeIdStream(
                    oldTopology.getGraph(),
                    BgpPeerConfig::getIpv4UnicastAddressFamily,
                    Type.IPV4_UNICAST)
                .collect(ImmutableSet.toImmutableSet()));
    // Sessions that went down hold nothing from us any more. The map is keyed by the edge as
    // getOutgoingRoutesForEdge sees it, with this process at the tail; unicastEdges have it at the
    // head.
    _generatedRoutesSentByEdge
        .keySet()
        .retainAll(
            unicastEdges.stream().map(EdgeId::reverse).collect(ImmutableSet.toImmutableSet()));
    _evpnEdgesWentUp =
        Sets.difference(
            getEdgeIdStream(topology.getGraph(), BgpPeerConfig::getEvpnAddressFamily, Type.EVPN)
                .collect(ImmutableSet.toImmutableSet()),
            getEdgeIdStream(oldTopology.getGraph(), BgpPeerConfig::getEvpnAddressFamily, Type.EVPN)
                .collect(ImmutableSet.toImmutableSet()));
    if (!_unicastEdgesWentUp.isEmpty()) {
      // We copy these three RIBs here instead of at the end of the previous round to avoid
      // unnecessary space/time use. However, this process is only correct if the RIBs have not
      // changed since the end of the previous round. That means deltas must (still) be empty.
      // Main RIB invariant is checked at the VirtualRouter caller, since this class does not
      // have access to the main RIB delta.
      assert _bgpv4DeltaBuilder.isEmpty();
      assert _ebgpv4DeltaBuilder.isEmpty();
      assert _bgpv4DeltaBestPathBuilder.isEmpty();
      assert _ebgpv4DeltaBestPathBuilder.isEmpty();

      if (!_exportFromBgpRib) {
        _mainRibPrev = _mainRib.getRoutes();
      }
    } else {
      assert _mainRibPrev.isEmpty();
    }
    _topology = topology;
    // TODO: compute edges that went down, remove routes we received from those neighbors
  }

  @Override
  public void executeIteration(Map<String, Node> allNodes, NetworkConfigurations nc) {
    if (!_evpnInitializationDelta.isEmpty()) {
      // If initialization delta has not been sent out, do so now
      sendOutEvpnType3Routes(_evpnInitializationDelta, nc, allNodes);
      _localType3Routes = _evpnInitializationDelta;
      _evpnInitializationDelta = RibDelta.empty();
    }

    if (!_mainRibIndependentNetworkInitializationDelta.isEmpty()
        && _process.getMainRibIndependentNetworkPolicy() != null) {
      RoutingPolicy policy = _policies.get(_process.getMainRibIndependentNetworkPolicy()).get();
      for (RouteAdvertisement<AnnotatedRoute<AbstractRoute>> a :
          _mainRibIndependentNetworkInitializationDelta.getActions()) {
        redistributeRouteToBgpRib(a, policy, NETWORK);
      }
      _mainRibIndependentNetworkInitializationDelta = RibDelta.empty();
    }

    /*
     If we have any new edges, send out our RIB state to them.
     EVPN only
    */
    sendOutRoutesToNewEvpnEdges(allNodes, nc);

    processBgpMessages(nc, allNodes);
  }

  private void sendOutRoutesToNewEvpnEdges(Map<String, Node> allNodes, NetworkConfigurations nc) {
    for (EdgeId edge : _evpnEdgesWentUp) {
      // TODO: _localType3Routes is not enough
      //    Ideally we need to re-send all EVPN routes we have to new neighbors
      sendEvpnType3RoutesToEdge(edge.reverse(), _localType3Routes, nc, allNodes);
      sendEvpnType5RoutesToEdge(edge.reverse(), _evpnType5Advertisements.build(), nc, allNodes);
    }
  }

  @Override
  public @Nonnull RibDelta<BgpRoute<?, ?>> getUpdatesForMainRib() {
    RibDelta<BgpRoute<?, ?>> result = _toMainRib.build();
    _toMainRib = RibDelta.builder();
    return result;
  }

  public void updateResolvableRoutes(RibDelta<AnnotatedRoute<AbstractRoute>> mainRibDelta) {
    BgpRib.MultipathRibDelta<Bgpv4Route> updateDelta = _bgpv4Rib.updateActiveRoutes(mainRibDelta);
    _bgpv4DeltaBuilder.from(updateDelta.getMultipathDelta());
    _bgpv4DeltaBestPathBuilder.from(updateDelta.getBestPathDelta());
  }

  @Override
  public void redistribute(RibDelta<AnnotatedRoute<AbstractRoute>> mainRibDelta) {
    boolean hasRedistPolicy = _process.getRedistributionPolicy() != null;

    if (!_exportFromBgpRib && !hasRedistPolicy) {
      // Export from main RIB; no local routes in BGP RIB (Juniper-like redistribution)
      assert _mainRibDelta.isEmpty();
      _mainRibDelta = mainRibDelta;
    } else if (!_exportFromBgpRib) {
      // Juniper EVPN tenant VRF: redistribute into BGP RIB for getRoutesToLeak() / EVPN type-5
      // origination, but also keep main RIB delta for normal Junos-style per-peer export.
      assert _mainRibDelta.isEmpty();
      _mainRibDelta = mainRibDelta;
      RoutingPolicy redistributionPolicy =
          _policies.get(_process.getRedistributionPolicy()).orElse(null);
      if (redistributionPolicy != null) {
        for (RouteAdvertisement<AnnotatedRoute<AbstractRoute>> a : mainRibDelta.getActions()) {
          redistributeRouteToBgpRib(a, redistributionPolicy, REDISTRIBUTE);
        }
      }
    } else {
      // Place redistributed routes into our RIB
      RoutingPolicy redistributionPolicy =
          _policies.get(_process.getRedistributionPolicy()).orElse(null);
      if (redistributionPolicy == null) {
        LOGGER.debug(
            "Undefined BGP redistribution policy {}. Skipping redistribution",
            _process.getRedistributionPolicy());
      } else {
        for (RouteAdvertisement<AnnotatedRoute<AbstractRoute>> a : mainRibDelta.getActions()) {
          redistributeRouteToBgpRib(a, redistributionPolicy, REDISTRIBUTE);
        }
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug(
              "Redistributed via redistribution policy into local BGP RIB node {}, VRF {}: {}",
              _hostname,
              _vrfName,
              _bgpv4DeltaBuilder.build());
        }
      }

      // If there is an independent network policy, run that as well
      String independentNetworkPolicyName = _process.getIndependentNetworkPolicy();
      if (independentNetworkPolicyName == null) {
        return;
      }
      RoutingPolicy independentNetworkPolicy =
          _policies.get(independentNetworkPolicyName).orElse(null);
      if (independentNetworkPolicy == null) {
        LOGGER.debug(
            "Undefined BGP independent network policy {}. Skipping redistribution",
            independentNetworkPolicyName);
      } else {
        for (RouteAdvertisement<AnnotatedRoute<AbstractRoute>> a : mainRibDelta.getActions()) {
          redistributeRouteToBgpRib(a, independentNetworkPolicy, NETWORK);
        }
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug(
              "Redistributed via independent network policy into local BGP RIB node {}, VRF {}: {}",
              _hostname,
              _vrfName,
              _bgpv4DeltaBuilder.build());
        }
      }
    }
    if (!_exportFromBgpRib && _pathIdsInitializedForAdditionalPaths) {
      preallocatePathIds(
          mainRibDelta.stream()
              .filter(advertisement -> !advertisement.isWithdrawn())
              .map(RouteAdvertisement::getRoute)
              .filter(route -> !(route.getRoute() instanceof BgpRoute)),
          _pathIdGenerators,
          _routesToPathIds);
    }
  }

  /**
   * Convert the advertised route to a BGP route and run it through the provided policy. If it
   * passes, apply the advertisement to the BGP RIB (i.e. merge or withdraw the route) and update
   * BGP delta builders.
   */
  private void redistributeRouteToBgpRib(
      RouteAdvertisement<? extends AnnotatedRoute<AbstractRoute>> routeAdv,
      RoutingPolicy policy,
      OriginMechanism originMechanism) {
    AbstractRouteDecorator route = routeAdv.getRoute();
    if (route.getAbstractRoute() instanceof BgpRoute<?, ?>) {
      // Do not place BGP routes back into BGP process.
      return;
    }
    Bgpv4Route.Builder bgpBuilder =
        convertNonBgpRouteToBgpRoute(
                route,
                getRouterId(),
                route.getAbstractRoute().getNextHopIp(),
                _process.getEbgpAdminCost(),
                RoutingProtocol.BGP,
                originMechanism)
            // Prevent from funneling to main RIB
            .setNonRouting(true);

    // Hopefully, the direction should not matter here.
    boolean accept = policy.process(route, bgpBuilder, OUT, _successfulWatchedTracks::contains);
    if (!accept) {
      return;
    }
    Bgpv4Route builtBgpRoute = bgpBuilder.build();
    processMergeOrRemoveInBgpRib(builtBgpRoute, !routeAdv.isWithdrawn());
  }

  /** Describes what keeps this process {@link #isDirty() dirty}: its pending outgoing deltas. */
  String describeDirtyState(int max) {
    StringBuilder sb = new StringBuilder();
    java.util.function.BiConsumer<String, RibDelta<?>> dump =
        (name, delta) -> {
          if (delta.isEmpty()) {
            return;
          }
          sb.append("  bgp ")
              .append(name)
              .append(" (")
              .append(delta.getActions().size())
              .append("):\n");
          delta.stream()
              .limit(max)
              .forEach(a ->
                  sb.append("    ")
                      .append(a.isWithdrawn() ? "DEL " : "ADD ")
                      .append(a.getRoute())
                      .append('\n'));
        };
    dump.accept("ebgpv4DeltaPrev", _ebgpv4DeltaPrev);
    dump.accept("ebgpv4DeltaPrevBestPath", _ebgpv4DeltaPrevBestPath);
    dump.accept("bgpv4DeltaPrev", _bgpv4DeltaPrev);
    dump.accept("bgpv4DeltaPrevBestPath", _bgpv4DeltaPrevBestPath);
    dump.accept("allPathsToLeakPrev", _allPathsToLeakPrev);
    dump.accept("evpnType3DeltaPrev", _evpnType3DeltaPrev);
    dump.accept("evpnType5DeltaPrev", _evpnType5DeltaPrev);
    dump.accept("mainRibDelta", _mainRibDelta);
    dump.accept("evpnInitializationDelta", _evpnInitializationDelta);
    if (!_evpnType3IncomingRoutes.values().stream().allMatch(Queue::isEmpty)
        || !_evpnType5IncomingRoutes.values().stream().allMatch(Queue::isEmpty)) {
      sb.append("  bgp evpn incoming queues non-empty\n");
    }
    return sb.toString();
  }

  @Override
  public boolean isDirty() {
    // endOfRound gets called before the isDirty check, so delta builders should be empty.
    // We will consider the finalized deltas from the previous round instead.
    assert _ebgpv4DeltaBuilder.isEmpty();
    assert _ebgpv4DeltaBestPathBuilder.isEmpty();
    assert _bgpv4DeltaBuilder.isEmpty();
    assert _bgpv4DeltaBestPathBuilder.isEmpty();
    assert _evpnType3DeltaBuilder.isEmpty();
    assert _evpnType5DeltaBuilder.isEmpty();
    return
    // Message queues
    !_evpnType3IncomingRoutes.values().stream().allMatch(Queue::isEmpty)
        || !_evpnType5IncomingRoutes.values().stream().allMatch(Queue::isEmpty)
        // Outgoing message deltas. We need to send these to neighbors.
        || !_ebgpv4DeltaPrev.isEmpty()
        || !_ebgpv4DeltaPrevBestPath.isEmpty()
        || !_bgpv4DeltaPrev.isEmpty()
        || !_bgpv4DeltaPrevBestPath.isEmpty()
        || !_allPathsToLeakPrev.isEmpty()
        || !_evpnType3DeltaPrev.isEmpty()
        || !_evpnType5DeltaPrev.isEmpty()
        || !_mainRibDelta.isEmpty()
        // Initialization state
        || !_evpnInitializationDelta.isEmpty();
  }

  /**
   * Process all incoming BGP messages: across all neighbors, across all address families.
   *
   * @param nc {@link NetworkConfigurations network configurations} wrapper
   * @param allNodes map of all network nodes
   */
  private void processBgpMessages(NetworkConfigurations nc, Map<String, Node> allNodes) {
    // Process IPv4 unicast messages
    processBgpV4UnicastMessages(_topology, nc, allNodes);

    // Process EVPN messages and send out updates. Don't add deltas to _toMainRib because all EVPN
    // routes are nonrouting.
    DeltaPair<EvpnType3Route> type3Delta = processEvpnType3Messages(nc);
    sendOutEvpnType3Routes(type3Delta.getAllToAdvertise(), nc, allNodes);
    _evpnType3DeltaBuilder.from(importRibDelta(_evpnType3Rib, type3Delta._toMerge._ebgpDelta));
    _evpnType3DeltaBuilder.from(importRibDelta(_evpnType3Rib, type3Delta._toMerge._ibgpDelta));

    DeltaPair<EvpnType5Route> type5Delta = processEvpnType5Messages(nc);
    sendOutEvpnType5Routes(type5Delta.getAllToAdvertise(), nc, allNodes);
    _evpnType5DeltaBuilder.from(importRibDelta(_evpnType5Rib, type5Delta._toMerge._ebgpDelta));
    _evpnType5DeltaBuilder.from(importRibDelta(_evpnType5Rib, type5Delta._toMerge._ibgpDelta));
  }

  /** TODO: remove this function and directly merge/remove evpn routes like we do for v4 routes. */
  private static @Nonnull <T extends EvpnRoute<?, ?>, U extends T> RibDelta<T> importRibDelta(
      EvpnMasterRib<T> rib, RibDelta<U> delta) {
    RibDelta.Builder<T> builder = RibDelta.builder();
    for (RouteAdvertisement<U> action : delta.getActions()) {
      if (action.isWithdrawn()) {
        builder.from(rib.removeRouteGetDelta(action.getRoute()));
      } else {
        builder.from(rib.mergeRouteGetDelta(action.getRoute()));
      }
    }
    return builder.build();
  }

  /** Initialize the EVPN RIBs based on EVPN address family config */
  @VisibleForTesting
  void initLocalEvpnRoutes() {
    Builder<EvpnType3Route> initializationBuilder = RibDelta.builder();
    getAllPeerConfigs(_process)
        .map(BgpPeerConfig::getEvpnAddressFamily)
        .filter(Objects::nonNull)
        .flatMap(af -> af.getL2VNIs().stream())
        .forEach(vniConfig -> {
          // TODO: shouldn't need to access _c
          Layer2Vni l2Vni = _c.getVrfs().get(_vrfName).getLayer2Vnis().get(vniConfig.getVni());
          assert l2Vni != null; // Invariant guaranteed by proper conversion
          if (l2Vni.getSourceAddress() == null) {
            return;
          }
          EvpnType3Route route =
              initEvpnType3Route(
                  l2Vni,
                  vniConfig.getRouteTargets(),
                  vniConfig.getRouteDistinguisher(),
                  _process.getRouterId());
          initializationBuilder.from(_evpnType3Rib.mergeRouteGetDelta(route));
        });
    _evpnInitializationDelta = initializationBuilder.build();
  }

  /**
   * Create a new {@link EvpnType3Route} based on given {@link Layer2Vni}. Assumes {@code vni} is
   * valid (e.g., has properly set source address).
   */
  @VisibleForTesting
  static @Nonnull EvpnType3Route initEvpnType3Route(
      Layer2Vni vni,
      Set<ExtendedCommunity> routeTargets,
      RouteDistinguisher routeDistinguisher,
      Ip routerId) {
    checkArgument(
        vni.getSourceAddress() != null,
        "Cannot construct type 3 route for invalid VNI %s",
        vni.getVni());
    // Locally all routes start as eBGP routes in our own RIB. Attach all export route targets.
    return EvpnType3Route.builder()
        .setCommunities(CommunitySet.of(routeTargets))
        .setLocalPreference(DEFAULT_LOCAL_PREFERENCE)
        // so that this route is not installed back in the main RIB of any of the VRFs
        .setOriginatorIp(routerId)
        .setOriginMechanism(GENERATED)
        // TODO Allow customization of origin type per vendor
        .setOriginType(OriginType.IGP)
        .setProtocol(RoutingProtocol.BGP)
        .setReceivedFrom(ReceivedFromSelf.instance())
        .setRouteDistinguisher(routeDistinguisher)
        .setVni(vni.getVni())
        .setVniIp(vni.getSourceAddress())
        .setNextHop(NextHopDiscard.instance())
        .build();
  }

  /**
   * Process BGP messages from neighbors, merge them into our own RIBs.
   *
   * @param bgpTopology the bgp peering relationships
   */
  void processBgpV4UnicastMessages(
      BgpTopology bgpTopology, NetworkConfigurations nc, Map<String, Node> nodes) {
    // If there are any, process external advertisements. This will only be true once, the first
    // time any BGP routes are pulled.
    if (_externalAdvertisements != null) {
      _externalAdvertisements.forEach(this::processExternalBgpAdvertisement);
      _externalAdvertisements = null;
    }

    // Process updates from each neighbor. What a neighbor sends and how it looks after import
    // processing depend on the neighbor and our configuration, not on our RIBs, so that is done
    // for all neighbors in parallel: a node with many neighbors would otherwise hold up the whole
    // iteration. The results go into the RIBs neighbor by neighbor, in the same order as always.
    List<PreparedEdge> prepared =
        _bgpv4Edges.asList().parallelStream()
            .map(edgeId ->
                prepareV4UnicastMessages(
                    bgpTopology, nc, nodes, edgeId, _unicastEdgesWentUp.contains(edgeId)))
            .collect(ImmutableList.toImmutableList());
    for (PreparedEdge edge : prepared) {
      applyV4UnicastMessages(nodes, edge);
    }

    initBgpAggregateRoutes();

    unstage();
  }

  /** Update main RIB. */
  /**
   * Stages for the main RIB everything this inner round has changed in the BGP RIB so far.
   *
   * <p>Replaces what an earlier call this round staged rather than adding to it. Peer processing
   * stages before the round's leaks run, and a leak can then undo part of it; adding the second
   * staging to the first left the main RIB holding a route the BGP RIB no longer selects.
   */
  private void unstage() {
    // Prepare the delta we will feed into the main RIB
    _toMainRib = RibDelta.builder();
    RibDelta<Bgpv4Route> bgpv4RibDelta = _bgpv4DeltaBuilder.build();
    LOGGER.trace(
        "{}: Unstaged BGP routes, current bgpv4Delta: {}", _c.getHostname(), bgpv4RibDelta);
    if (_tableMapPolicy == null) {
      _toMainRib.from(bgpv4RibDelta);
    } else {
      applyTableMap(bgpv4RibDelta);
    }
  }

  /**
   * Apply the table-map routing policy to filter BGP routes before installation into the main RIB.
   * Routes denied by the policy are marked nonRouting so they remain in the BGP RIB (for
   * advertisement to peers) but are not installed in the main RIB.
   */
  private void applyTableMap(RibDelta<Bgpv4Route> bgpv4RibDelta) {
    assert _tableMapPolicy != null;
    for (RouteAdvertisement<Bgpv4Route> adv : bgpv4RibDelta.getActions()) {
      if (adv.isWithdrawn()) {
        _toMainRib.from(adv);
      } else {
        Bgpv4Route route = adv.getRoute();
        if (_tableMapPolicy.processReadOnly(route)) {
          _toMainRib.from(adv);
        } else {
          _toMainRib.from(RouteAdvertisement.adding(route.toBuilder().setNonRouting(true).build()));
        }
      }
    }
  }

  /** A route a neighbor sent us that passed import processing, as it goes into our RIBs. */
  private record ImportedRoute(Bgpv4Route transformed, boolean withdrawn) {}

  /** Everything {@link #applyV4UnicastMessages} needs about one neighbor's routes. */
  private record PreparedEdge(
      BgpSessionProperties ourSessionProperties,
      BgpPeerConfig ourBgpConfig,
      List<ImportedRoute> routes) {}

  /**
   * Pulls v4Unicast routes from the neighbor on {@code edgeId} and runs them through import
   * processing. Depends on the neighbor's state and our configuration, not on our RIBs, so it can
   * run for all neighbors at once; {@link #applyV4UnicastMessages} then merges the results.
   */
  private PreparedEdge prepareV4UnicastMessages(
      BgpTopology bgpTopology,
      NetworkConfigurations nc,
      Map<String, Node> nodes,
      EdgeId edgeId,
      boolean isNewSession) {
    // Setup helper vars
    BgpPeerConfigId remoteConfigId = edgeId.tail();
    BgpPeerConfigId ourConfigId = edgeId.head();
    // Verify that "ourConfigId" really is ours.
    assert ourConfigId.getHostname().equals(_hostname);
    BgpSessionProperties ourSessionProperties =
        getBgpSessionProperties(bgpTopology, edgeId.reverse());
    BgpPeerConfig ourBgpConfig = requireNonNull(nc.getBgpPeerConfig(edgeId.head()));
    assert ourBgpConfig.getIpv4UnicastAddressFamily() != null;
    BgpRoutingProcess remoteProcess = getNeighborBgpProcess(remoteConfigId, nodes);
    Iterator<RouteAdvertisement<Bgpv4Route>> exportedRoutes =
        remoteProcess
            .getOutgoingRoutesForEdge(edgeId, nodes, bgpTopology, nc, isNewSession)
            // Different incoming routes may be transformed to equivalent learned routes (due to
            // transformBgpRouteOnImport or the import policy). If this occurs with one withdrawn
            // route and another added route, the add should be applied second.
            .sorted(Comparator.comparing(ra -> !ra.isWithdrawn()))
            .iterator();
    // Note whether new route is received from route reflector client
    AddressFamily ourAfSettingsForPeer = ourBgpConfig.getIpv4UnicastAddressFamily();
    assert ourAfSettingsForPeer
        != null; // invariant of proper queue setup and route exchange for this AF type
    boolean receivedFromRouteReflectorClient =
        !ourSessionProperties.isEbgp() && ourAfSettingsForPeer.getRouteReflectorClient();
    // TODO: ensure there is always an import policy
    String importPolicyName = ourAfSettingsForPeer.getImportPolicy();
    RoutingPolicy importPolicy =
        importPolicyName == null ? null : _policies.get(importPolicyName).orElse(null);

    List<ImportedRoute> routes = new ArrayList<>();
    while (exportedRoutes.hasNext()) {
      // consume exported routes
      RouteAdvertisement<Bgpv4Route> remoteRouteAdvert = exportedRoutes.next();
      Bgpv4Route remoteRoute = remoteRouteAdvert.getRoute();
      Bgpv4Route.Builder transformedIncomingRouteBuilder =
          transformBgpRouteOnImport(
              remoteRoute,
              ourSessionProperties.getLocalAs(),
              ourAfSettingsForPeer.getAddressFamilyCapabilities().getAllowLocalAsIn(),
              ourSessionProperties.isEbgp(),
              _process,
              ourSessionProperties.getRemoteIp(),
              ourConfigId.getPeerInterface());
      if (transformedIncomingRouteBuilder == null) {
        // Route could not be imported for core protocol reasons
        _prefixTracer.filtered(
            remoteRoute.getNetwork(),
            remoteConfigId.getHostname(),
            ourSessionProperties.getRemoteIp(),
            remoteConfigId.getVrfName(),
            null,
            IN);
        continue;
      }
      transformedIncomingRouteBuilder.setReceivedFromRouteReflectorClient(
          receivedFromRouteReflectorClient);
      // Process route through import policy, if one exists
      if (importPolicy != null
          && !importPolicy.processBgpRoute(
              remoteRoute,
              transformedIncomingRouteBuilder,
              ourSessionProperties,
              IN,
              _successfulWatchedTracks::contains)) {
        // Route could not be imported due to routing policy
        _prefixTracer.filtered(
            remoteRoute.getNetwork(),
            remoteConfigId.getHostname(),
            ourSessionProperties.getRemoteIp(),
            remoteConfigId.getVrfName(),
            importPolicyName,
            IN);
        continue;
      }
      Bgpv4Route transformedIncomingRoute = transformedIncomingRouteBuilder.build();
      if (!remoteRouteAdvert.isWithdrawn()) {
        _prefixTracer.installed(
            transformedIncomingRoute.getNetwork(),
            remoteConfigId.getHostname(),
            ourSessionProperties.getRemoteIp(),
            remoteConfigId.getVrfName(),
            importPolicyName);
      }
      routes.add(new ImportedRoute(transformedIncomingRoute, remoteRouteAdvert.isWithdrawn()));
    }
    return new PreparedEdge(ourSessionProperties, ourBgpConfig, routes);
  }

  /** Merges the routes of {@link #prepareV4UnicastMessages} into our RIBs and updates deltas. */
  private void applyV4UnicastMessages(Map<String, Node> nodes, PreparedEdge prepared) {
    BgpSessionProperties ourSessionProperties = prepared.ourSessionProperties();
    BgpPeerConfig ourBgpConfig = prepared.ourBgpConfig();
    boolean useRibGroups =
        ourBgpConfig.getAppliedRibGroup() != null
            && !ourBgpConfig.getAppliedRibGroup().getImportRibs().isEmpty();
    Builder<AnnotatedRoute<AbstractRoute>> perNeighborDeltaForRibGroups = RibDelta.builder();
    for (ImportedRoute imported : prepared.routes()) {
      Bgpv4Route transformedIncomingRoute = imported.transformed();
      if (imported.withdrawn()) {
        // Remove from target and overall RIBs and update deltas
        processRemoveInEbgpRib(transformedIncomingRoute, ourSessionProperties.isEbgp());
        processRemoveInBgpRib(transformedIncomingRoute);
        if (useRibGroups) {
          perNeighborDeltaForRibGroups.remove(
              annotateRoute(transformedIncomingRoute), Reason.WITHDRAW);
        }
      } else {
        // Merge into target and overall RIBs and update deltas
        processMergeInEbgpRib(transformedIncomingRoute, ourSessionProperties.isEbgp());
        processMergeInBgpRib(transformedIncomingRoute);
        if (useRibGroups) {
          // If new route gets leaked to other VRFs via RibGroup, this VRF should be its source VRF.
          perNeighborDeltaForRibGroups.add(annotateRoute(transformedIncomingRoute));
        }
      }
    }
    // Apply rib groups if any
    if (useRibGroups) {
      RibGroup rg = ourBgpConfig.getAppliedRibGroup();
      rg.getImportRibs()
          .forEach(rib ->
              nodes
                  .get(_hostname)
                  .getVirtualRouterOrThrow(rib.getVrfName())
                  .enqueueCrossVrfRoutes(
                      new CrossVrfEdgeId(_vrfName, rib.getRibName()),
                      perNeighborDeltaForRibGroups.build().stream(),
                      rg.getImportPolicy()));
    }
  }

  /**
   * Generates and returns all BGP advertisements this process should send over the given edge this
   * iteration. These advertisements come from BGP routes, non-BGP routes (if this process does not
   * {@link #_exportFromBgpRib}), and the exporting peer's {@link BgpPeerConfig#getGeneratedRoutes()
   * generated routes}.
   *
   * <p>The advertisements returned by this function have already been subjected to all export
   * transformations/policies and are ready to go on the wire.
   *
   * @param edge The {@link EdgeId} representing the session for which to generate advertisements.
   *     The {@link EdgeId#head() head} is the remote {@link BgpPeerConfigId} and the {@link
   *     EdgeId#tail() tail} is our {@link BgpPeerConfigId}.
   */
  @VisibleForTesting
  Stream<RouteAdvertisement<Bgpv4Route>> getOutgoingRoutesForEdge(
      EdgeId edge,
      Map<String, Node> allNodes,
      BgpTopology bgpTopology,
      NetworkConfigurations networkConfigurations,
      boolean isNewSession) {
    BgpPeerConfigId remoteConfigId = edge.head();
    BgpPeerConfigId ourConfigId = edge.tail();
    // Confirm edge directionality.
    assert ourConfigId.getHostname().equals(_hostname);
    BgpPeerConfig ourConfig = networkConfigurations.getBgpPeerConfig(edge.tail());
    assert ourConfig != null;
    BgpPeerConfig remoteConfig = networkConfigurations.getBgpPeerConfig(edge.head());
    assert remoteConfig != null;

    BgpSessionProperties ourSession = BgpRoutingProcess.getBgpSessionProperties(bgpTopology, edge);

    boolean sendFullAdvertisementSet = isNewSession || _successfulWatchedTracksChanged;

    // If exporting from main RIB, queue mainRib updates that were not introduced by BGP process
    // (i.e., IGP routes). Also, do not double-export main RIB routes: filter out bgp routes.
    Stream<RouteAdvertisement<Bgpv4Route>> mainRibExports = Stream.of();
    if (!_exportFromBgpRib) {
      mainRibExports =
          Stream.concat(
                  sendFullAdvertisementSet
                      // Start with the entire main RIB if this session is new.
                      ? _mainRibPrev.stream().map(RouteAdvertisement::adding)
                      : Stream.of(),
                  _mainRibDelta.stream())
              .filter(adv -> !(adv.getRoute().getRoute() instanceof BgpRoute))
              .map(adv -> {
                _prefixTracer.originated(adv.getRoute().getNetwork());
                Bgpv4Route bgpRoute =
                    exportNonBgpRouteToBgp(adv.getRoute(), remoteConfigId, ourConfig, ourSession);
                if (bgpRoute == null) {
                  return null;
                }
                return RouteAdvertisement.<Bgpv4Route>builder()
                    .setReason(adv.getReason())
                    .setRoute(bgpRoute)
                    .build();
              })
              .filter(Objects::nonNull);
    }

    // Needs to retain annotations since export policy will be run on routes from resulting delta.
    Builder<AnnotatedRoute<Bgpv4Route>> bgpRibExports = RibDelta.builder();
    /*
     * By default only best-path routes from the BGP RIB that are **also installed in the main RIB**
     * will be advertised to our neighbors.
     *
     * However, there are additional knobs that control re-advertisement behavior:
     *
     * 1. Advertise external: advertise best-path eBGP routes to iBGP peers regardless of whether
     *    they are global BGP best-paths.
     * 2. Advertise inactive: advertise best-path BGP routes to neighboring peers even if
     *    they are not active in the main RIB.
     * 3. Route reflection: routes reflected by a route reflector are advertised
     */
    Set<Bgpv4Route> bgpv4Prev;
    RibDelta<Bgpv4Route> bgpv4DeltaPrev;
    Set<Bgpv4Route> ebgpv4Prev;
    RibDelta<Bgpv4Route> ebgpv4DeltaPrev;
    if (ourSession.getAdditionalPaths()) {
      // Two assertions to catch asynchrony bugs.
      assert _anySessionHasAdditionalPaths;
      assert _anySessionHasAdditionalPaths == computeAnySessionHasAdditionalPaths();
      bgpv4Prev = _bgpv4Prev;
      bgpv4DeltaPrev = _bgpv4DeltaPrev;
      ebgpv4Prev = _ebgpv4Prev;
      ebgpv4DeltaPrev = _ebgpv4DeltaPrev;
    } else {
      bgpv4Prev = _bgpv4PrevBestPath;
      bgpv4DeltaPrev = _bgpv4DeltaPrevBestPath;
      ebgpv4Prev = _ebgpv4PrevBestPath;
      ebgpv4DeltaPrev = _ebgpv4DeltaPrevBestPath;
    }
    if (ourSession.getAdvertiseExternal()) {
      if (sendFullAdvertisementSet) {
        bgpRibExports.from(
            ebgpv4Prev.stream().map(this::annotateRoute).map(RouteAdvertisement::new));
      }
      importDeltaToBuilder(bgpRibExports, ebgpv4DeltaPrev, _vrfName);
    }
    // A route leaving the overall best paths is still advertised where advertise-external keeps
    // it: the best eBGP path, which the overall delta would otherwise withdraw.
    Set<Bgpv4Route> keptByAdvertiseExternal =
        ourSession.getAdvertiseExternal() ? ebgpv4Prev : ImmutableSet.of();
    RibDelta<Bgpv4Route> overallDelta =
        keptByAdvertiseExternal.isEmpty()
            ? bgpv4DeltaPrev
            : RibDelta.<Bgpv4Route>builder()
                .from(
                    bgpv4DeltaPrev.stream()
                        .filter(r ->
                            !(r.isWithdrawn() && keptByAdvertiseExternal.contains(r.getRoute()))))
                .build();

    if (ourSession.getAdvertiseInactive()) {
      if (sendFullAdvertisementSet) {
        bgpRibExports.from(
            bgpv4Prev.stream().map(this::annotateRoute).map(RouteAdvertisement::new));
      }
      importDeltaToBuilder(bgpRibExports, overallDelta, _vrfName);

    } else {
      // Default behavior
      bgpRibExports.from(
          Stream.concat(
                  sendFullAdvertisementSet
                      ? bgpv4Prev.stream().map(this::annotateRoute).map(RouteAdvertisement::new)
                      : Stream.of(),
                  overallDelta.stream()
                      .map(r ->
                          RouteAdvertisement.<AnnotatedRoute<Bgpv4Route>>builder()
                              .setReason(r.getReason())
                              .setRoute(annotateRoute(r.getRoute()))
                              .build()))
              .filter(r ->
                  // Withdrawals
                  r.isWithdrawn()
                      // Locally originated
                      || (_exportFromBgpRib
                          && r.getRoute()
                              .getRoute()
                              .getReceivedFrom()
                              .equals(ReceivedFromSelf.instance()))
                      // RIB-failure routes included
                      || BgpProtocolHelper.isReflectable(
                          r.getRoute().getRoute(),
                          _process.getClientToClientReflection(),
                          ourSession,
                          ourConfig.getAddressFamily(Type.IPV4_UNICAST))
                      // RIB-failure routes excluded
                      || _mainRib.containsRoute(r.getRoute())));
    }

    /*
     * Export neighbor-specific generated routes.
     * These skip peer export policy, so do not merge them into bgpRoutesToExport.
     *
     * The neighbor pulls from us every round, so send only what changed since the previous pull:
     * newly activated routes as advertisements and deactivated ones as withdrawals. On a new
     * session (or after the watched tracks changed, which re-sends everything) the neighbor holds
     * nothing from us, so everything active is new.
     */
    BgpRoutingProcess remoteBgpRoutingProcess = getNeighborBgpProcess(remoteConfigId, allNodes);
    Set<Bgpv4Route> activeGeneratedRoutes =
        ourConfig.getGeneratedRoutes().stream()
            .map(r -> {
              // Activate route and convert to BGP if activated
              Bgpv4Route bgpv4Route =
                  processNeighborSpecificGeneratedRoute(
                      r, ourSession.getLocalIp(), _successfulWatchedTracks::contains);
              if (bgpv4Route == null) {
                // Route was not activated
                return Optional.<Bgpv4Route>empty();
              }
              // Run pre-export transform, export policy, & post-export transform
              return transformBgpRouteOnExport(
                  bgpv4Route,
                  ourConfigId,
                  remoteConfigId,
                  ourConfig,
                  remoteConfig,
                  remoteBgpRoutingProcess,
                  ourSession,
                  Type.IPV4_UNICAST);
            })
            .filter(Optional::isPresent)
            .map(Optional::get)
            .collect(ImmutableSet.toImmutableSet());
    Set<Bgpv4Route> previouslySentGeneratedRoutes =
        sendFullAdvertisementSet
            ? ImmutableSet.of()
            : _generatedRoutesSentByEdge.getOrDefault(edge, ImmutableSet.of());
    _generatedRoutesSentByEdge.put(edge, activeGeneratedRoutes);
    Stream<RouteAdvertisement<Bgpv4Route>> neighborGeneratedRoutes =
        Stream.concat(
            Sets.difference(previouslySentGeneratedRoutes, activeGeneratedRoutes).stream()
                .map(RouteAdvertisement::withdrawing),
            Sets.difference(activeGeneratedRoutes, previouslySentGeneratedRoutes).stream()
                .map(RouteAdvertisement::adding));

    // Transform and apply export policy to exportable BGP RIB routes
    Stream<RouteAdvertisement<Bgpv4Route>> bgpRibRoutesToExport =
        bgpRibExports.build().stream()
            .map(adv -> {
              Optional<Bgpv4Route> transformedRoute =
                  transformBgpRouteOnExport(
                      adv.getRoute().getRoute(),
                      ourConfigId,
                      remoteConfigId,
                      ourConfig,
                      remoteConfig,
                      remoteBgpRoutingProcess,
                      ourSession,
                      Type.IPV4_UNICAST);
              // REPLACE does not make sense across routers, update with WITHDRAW
              return transformedRoute
                  .map(bgpv4Route ->
                      RouteAdvertisement.<Bgpv4Route>builder()
                          .setReason(
                              adv.getReason() == Reason.REPLACE ? Reason.WITHDRAW : adv.getReason())
                          .setRoute(bgpv4Route)
                          .build())
                  .orElse(null);
            })
            .filter(Objects::nonNull)
            .distinct();

    // The neighbor holds what it was sent under the previous track states, and the full set above
    // only adds: a route the export policy now rejects, or exports differently, would otherwise
    // stay there as it was.
    Stream<RouteAdvertisement<Bgpv4Route>> previousTrackWithdrawals =
        _successfulWatchedTracksChanged && !isNewSession
            ? withdrawalsUnderPreviousTracks(
                ourConfigId,
                remoteConfigId,
                ourConfig,
                remoteConfig,
                remoteBgpRoutingProcess,
                ourSession,
                Stream.concat(
                    Stream.concat(
                        bgpv4Prev.stream(),
                        ourSession.getAdvertiseExternal() ? ebgpv4Prev.stream() : Stream.of()),
                    // Without advertise-external the eBGP delta holds nothing this session sent,
                    // and is empty anyway unless some peer of this process has it.
                    Stream.concat(bgpv4DeltaPrev.stream(), ebgpv4DeltaPrev.stream())
                        .filter(RouteAdvertisement::isWithdrawn)
                        .map(RouteAdvertisement::getRoute)))
            : Stream.of();

    // Return all advertisements to queue on the remote VR's BGP process
    return Streams.concat(
        previousTrackWithdrawals, bgpRibRoutesToExport, mainRibExports, neighborGeneratedRoutes);
  }

  /**
   * Withdrawals of what this session carried before the watched tracks changed: {@code bgpRoutes},
   * this process's main RIB routes if it exports them, and the session's generated routes, each as
   * the export policy produced it under {@link #_successfulWatchedTracksPrev}.
   *
   * <p>Sent ahead of the full set re-exported under the current track states. The neighbor applies
   * withdrawals first, so a route exported the same either way is withdrawn and added back, and a
   * route the policy now rejects or rewrites does not stay as it was sent. A withdrawal of a route
   * the neighbor does not hold changes nothing.
   */
  private Stream<RouteAdvertisement<Bgpv4Route>> withdrawalsUnderPreviousTracks(
      BgpPeerConfigId ourConfigId,
      BgpPeerConfigId remoteConfigId,
      BgpPeerConfig ourConfig,
      BgpPeerConfig remoteConfig,
      BgpRoutingProcess remoteBgpRoutingProcess,
      BgpSessionProperties ourSession,
      Stream<Bgpv4Route> bgpRoutes) {
    Predicate<String> previousTracks = _successfulWatchedTracksPrev::contains;
    Stream<Bgpv4Route> fromBgpRib =
        bgpRoutes
            .distinct()
            .map(route ->
                transformBgpRouteOnExport(
                    route,
                    ourConfigId,
                    remoteConfigId,
                    ourConfig,
                    remoteConfig,
                    remoteBgpRoutingProcess,
                    ourSession,
                    Type.IPV4_UNICAST,
                    previousTracks,
                    false))
            .flatMap(Optional::stream);
    Stream<Bgpv4Route> fromMainRib =
        _exportFromBgpRib
            ? Stream.of()
            : Stream.concat(
                    _mainRibPrev.stream(),
                    _mainRibDelta.stream()
                        .filter(RouteAdvertisement::isWithdrawn)
                        .map(RouteAdvertisement::getRoute))
                .filter(route -> !(route.getRoute() instanceof BgpRoute))
                .distinct()
                .map(route ->
                    exportNonBgpRouteToBgp(
                        route, remoteConfigId, ourConfig, ourSession, previousTracks, false))
                .filter(Objects::nonNull);
    Stream<Bgpv4Route> generated =
        ourConfig.getGeneratedRoutes().stream()
            .map(r ->
                processNeighborSpecificGeneratedRoute(r, ourSession.getLocalIp(), previousTracks))
            .filter(Objects::nonNull)
            .map(route ->
                transformBgpRouteOnExport(
                    route,
                    ourConfigId,
                    remoteConfigId,
                    ourConfig,
                    remoteConfig,
                    remoteBgpRoutingProcess,
                    ourSession,
                    Type.IPV4_UNICAST,
                    previousTracks,
                    false))
            .flatMap(Optional::stream);
    return Streams.concat(fromBgpRib, fromMainRib, generated)
        .distinct()
        .map(route ->
            RouteAdvertisement.<Bgpv4Route>builder()
                .setRoute(route)
                .setReason(Reason.WITHDRAW)
                .build());
  }

  /**
   * Check whether given {@link GeneratedRoute} should be sent to a BGP neighbor. This checks
   * activation conditions for the generated route, and converts it to a {@link Bgpv4Route}. No
   * export policy computation is performed.
   *
   * @param generatedRoute route to process
   * @param successfulTracks the tracks that hold, for a generation policy that reads tracks
   * @return a new {@link Bgpv4Route} if the {@code generatedRoute} was activated.
   */
  private @Nullable Bgpv4Route processNeighborSpecificGeneratedRoute(
      @Nonnull GeneratedRoute generatedRoute, Ip nextHopIp, Predicate<String> successfulTracks) {
    String policyName = generatedRoute.getGenerationPolicy();
    RoutingPolicy policy = policyName != null ? _policies.get(policyName).orElse(null) : null;
    @Nullable
    RoutingPolicy attrPolicy =
        generatedRoute.getAttributePolicy() != null
            ? _policies.get(generatedRoute.getAttributePolicy()).orElse(null)
            : null;
    // This kind of generation policy should not need access to the main rib
    GeneratedRoute.Builder builder =
        GeneratedRouteHelper.activateGeneratedRoute(
            generatedRoute, policy, _mainRib.getRoutes(), successfulTracks);
    return builder != null
        ? BgpProtocolHelper.convertGeneratedRouteToBgp(
            builder.build(), attrPolicy, _process.getRouterId(), NextHopIp.of(nextHopIp), false)
        : null;
  }

  /**
   * This function creates BGP routes from generated routes that go into the BGP RIB, but cannot be
   * imported into the main RIB. The purpose of these routes is to prevent the local router from
   * accepting advertisements less desirable than the locally generated ones for a given network.
   *
   * <p>This function is deprecated, and only used by Cisco-style devices that have not been ported
   * over to initialize BGP aggregates with contributors from the BGP RIB. Once all Cisco-style
   * vendors have been ported, this function should be removed.
   */
  void initBgpAggregateRoutesLegacy(Collection<? extends AbstractRouteDecorator> generatedRoutes) {
    if (_exportFromBgpRib) {
      // Vendors for which this is true should not be using this legacy aggregates implementation.
      return;
    }
    // TODO: get rid of ConfigurationFormat switching. Source of known bugs.
    // first import aggregates
    switch (_c.getConfigurationFormat()) {
      case FLAT_JUNIPER:
      case JUNIPER:
      case JUNIPER_SWITCH:
        return;
      // $CASES-OMITTED$
      default:
        break;
    }
    for (AbstractRouteDecorator grAbstract : generatedRoutes) {
      GeneratedRoute gr = (GeneratedRoute) grAbstract.getAbstractRoute();

      Bgpv4Route br =
          BgpProtocolHelper.convertGeneratedRouteToBgp(
              gr,
              Optional.ofNullable(gr.getAttributePolicy()).flatMap(_policies::get).orElse(null),
              _process.getRouterId(),
              NextHopDiscard.instance(),
              // Prevent route from being merged into the main RIB by marking it non-routing
              true);
      /* TODO: tests for this */
      RibDelta<Bgpv4Route> d1 = processMergeInBgpRib(br);
      if (!d1.isEmpty()) {
        _bgpAggDeps.addRouteDependency(br, gr);
      }
    }
  }

  /**
   * Create BGP RIB entries from rules for generating aggregates, and update suppressed status of
   * routes contributing to said aggregates.
   *
   * @return the {@link RibDelta} of {@link Bgpv4Route}s that was applied to the BGP RIB and its
   *     delta builder.
   */
  @Nonnull
  RibDelta<Bgpv4Route> initBgpAggregateRoutes() {
    /*
     * Implementation overview:
     * 1. Start building a rib delta that has withdrawals for all old aggregates
     * 2. For each non-aggregate route in the BGP RIB, record the most specific aggregate to which
     *    it might contribute.
     * 3. Going from most specific to least specific aggregate:
     *    - Attempt to activate the aggregate via its recorded potential contributors
     *    - Find the most specific aggregate to which this aggregate might contribute if it were
     *      activated.
     *    - If such a more general aggregate exists:
     *      - Regardless of whether this aggregate is activated, record all potential contributors
     *        to this aggregate as potential contributors the the more general aggregate.
     *      - If this aggregate is activated, record it as a potential contributor to the more
     *        general aggregate.
     * 4. Add all activated aggregates to the rib delta we were building. At the fixed point, all
     *    withdrawals should be canceled out by these adds.
     * 5. Apply the finalized rib delta to the BGP RIB and to the BGP RIB delta builder.
     */
    if (_process.getAggregates().isEmpty()) {
      // Nothing to do, so don't bother with unnecessary prep.
      return RibDelta.empty();
    }
    Set<? extends AbstractRoute> currentRoutes =
        _generateAggregatesFromMainRib ? _mainRib.getUnannotatedRoutes() : _bgpv4Rib.getRoutes();
    RibDelta.Builder<Bgpv4Route> aggDeltaBuilder = RibDelta.builder();
    // Withdraw old aggregates. Withdrawals may be canceled out by activated aggregates below.
    _bgpv4Rib.getRoutes().stream()
        .filter(r -> r.getProtocol() == RoutingProtocol.AGGREGATE)
        .forEach(prevAggregate -> aggDeltaBuilder.remove(prevAggregate, Reason.WITHDRAW));
    Multimap<Prefix, AbstractRoute> potentialContributorsByAggregatePrefix =
        MultimapBuilder.hashKeys(_process.getAggregates().size()).linkedListValues().build();
    // Map each non-aggregate potential contributor to its most specific containing aggregate if it
    // exists.
    currentRoutes.stream()
        .filter(r -> r.getProtocol() != RoutingProtocol.AGGREGATE)
        .forEach(potentialContributor ->
            mapPotentialContributorToMostSpecificAggregate(
                potentialContributorsByAggregatePrefix, potentialContributor));
    int admin = _process.getLocalAdminCost();
    // Traverse aggregates from most specific to least specific
    _aggregates.traverseEntries((aggNet, aggregatesAtNode) -> {
      if (aggregatesAtNode.isEmpty()) {
        // intermediate node of the PrefixTrieMultimap
        return;
      }
      BgpAggregate aggregate = Iterables.getOnlyElement(aggregatesAtNode);
      Collection<AbstractRoute> potentialContributors =
          potentialContributorsByAggregatePrefix.get(aggNet);
      RoutingPolicy generationPolicy =
          Optional.ofNullable(aggregate.getGenerationPolicy())
              .map(_c.getRoutingPolicies()::get)
              .orElse(null);
      // Any contributor that passes the generation policy activates the aggregate. Only
      // contributors that carry an AS_PATH inform the aggregate's AS_PATH: routes without one
      // (e.g. connected routes that fall under a 0.0.0.0/0 aggregate) are not in the BGP table
      // and do not contribute an AS_PATH on the device. Locally-originated BGP contributors
      // (e.g. redistributed statics) carry an empty AS_PATH, which correctly collapses the
      // common sequence to empty.
      boolean activated = false;
      List<AsPath> contributorAsPaths = new ArrayList<>();
      for (AbstractRoute potentialContributor : potentialContributors) {
        // TODO: apply suppressionPolicy
        // TODO: apply and merge transformations of generationPolicy
        if (generationPolicy == null || generationPolicy.processReadOnly(potentialContributor)) {
          activated = true;
          if (potentialContributor instanceof HasReadableAsPath hasReadableAsPath) {
            contributorAsPaths.add(hasReadableAsPath.getAsPath());
          }
        }
      }
      Bgpv4Route activatedAggregate = null;
      if (activated) {
        AsPath asPath =
            aggregate.getAsPathMode() == BgpAggregate.AsPathMode.COMMON_SEQUENCE
                ? AsPath.aggregateContributors(contributorAsPaths)
                : AsPath.empty();
        activatedAggregate =
            toBgpv4Route(
                aggregate,
                Optional.ofNullable(aggregate.getAttributePolicy())
                    .map(_c.getRoutingPolicies()::get)
                    .orElse(null),
                admin,
                _process.getRouterId(),
                asPath);
      }

      // If generating aggregates from main RIB routes, the aggregate should only be generated
      // if there is not already a better route for its prefix in the main RIB.
      if (_generateAggregatesFromMainRib && activatedAggregate != null) {
        Set<AnnotatedRoute<AbstractRoute>> mainRibRoutesWithAggNetwork = _mainRib.getRoutes(aggNet);
        // TODO Will the aggregate activate if there's an equally-preferred route?
        // Note that the equally-preferred route case captures two scenarios:
        // 1. there is a separate but equally-preferred route in the main RIB
        // 2. this aggregate route has already been activated and we see it in the main RIB
        // Case 1 hasn't been tested, but in case 2 the route should be activated.
        if (!mainRibRoutesWithAggNetwork.isEmpty()
            && _mainRib.comparePreference(
                    annotateRoute(activatedAggregate),
                    mainRibRoutesWithAggNetwork.iterator().next())
                < 0) {
          activatedAggregate = null;
        }
      }

      if (activatedAggregate != null) {
        aggDeltaBuilder.add(activatedAggregate);
      }

      BgpAggregate moreGeneralAggregate = getMostSpecificAggregate(aggNet).orElse(null);
      if (moreGeneralAggregate != null) {
        Prefix moreGeneralAggregatePrefix = moreGeneralAggregate.getNetwork();
        // funnel all potential contributors down to more general aggregate
        potentialContributorsByAggregatePrefix.putAll(
            moreGeneralAggregatePrefix, potentialContributors);
        if (activatedAggregate != null) {
          // funnel this activated aggregate down to more general aggregate
          potentialContributorsByAggregatePrefix.put(
              moreGeneralAggregatePrefix, activatedAggregate);
        }
      }
    });
    RibDelta<Bgpv4Route> aggDelta = aggDeltaBuilder.build();
    for (RouteAdvertisement<Bgpv4Route> action : aggDelta.getActions()) {
      processMergeOrRemoveInBgpRib(action.getRoute(), !action.isWithdrawn());
    }
    return aggDelta;
  }

  private void mapPotentialContributorToMostSpecificAggregate(
      Multimap<Prefix, AbstractRoute> potentialContributorsByAggregatePrefix,
      AbstractRoute potentialContributor) {
    Optional<BgpAggregate> maybeAggregate =
        getMostSpecificAggregate(potentialContributor.getNetwork());
    if (!maybeAggregate.isPresent()) {
      return;
    }
    potentialContributorsByAggregatePrefix.put(
        maybeAggregate.get().getNetwork(), potentialContributor);
  }

  /**
   * Returns the most specific aggregate that could be activated by the given prefix, i.e. whose
   * network contains but does not equal the given prefix.
   */
  private @Nonnull Optional<BgpAggregate> getMostSpecificAggregate(
      Prefix potentialContributingPrefix) {
    if (potentialContributingPrefix.equals(Prefix.ZERO)) {
      return Optional.empty();
    }
    // There can only be zero or one aggregates at a node in the PrefixTrieMultimap because it is
    // populated from a Map<Prefix, BgpAggregate>.
    return _aggregates
        .longestPrefixMatch(
            potentialContributingPrefix.getStartIp(),
            potentialContributingPrefix.getPrefixLength() - 1)
        .stream()
        .findFirst();
  }

  private <R extends AbstractRoute> AnnotatedRoute<R> annotateRoute(@Nonnull R route) {
    return new AnnotatedRoute<>(route, _vrfName);
  }

  /** Process incoming EVPN type 3 messages, across all neighbors */
  private DeltaPair<EvpnType3Route> processEvpnType3Messages(NetworkConfigurations nc) {
    DeltaPair<EvpnType3Route> deltaPair = DeltaPair.empty();
    for (Entry<EdgeId, Queue<RouteAdvertisement<EvpnType3Route>>> entry :
        _evpnType3IncomingRoutes.entrySet()) {
      EdgeId edge = entry.getKey();
      Queue<RouteAdvertisement<EvpnType3Route>> queue = entry.getValue();
      deltaPair =
          deltaPair.union(processEvpnMessagesFromNeighbor(edge, queue, nc, EvpnType3Route.class));
    }
    return deltaPair;
  }

  /** Process incoming EVPN type 5 messages, across all neighbors */
  private @Nonnull DeltaPair<EvpnType5Route> processEvpnType5Messages(NetworkConfigurations nc) {
    DeltaPair<EvpnType5Route> deltaPair = DeltaPair.empty();
    for (Entry<EdgeId, Queue<RouteAdvertisement<EvpnType5Route>>> entry :
        _evpnType5IncomingRoutes.entrySet()) {
      EdgeId edge = entry.getKey();
      Queue<RouteAdvertisement<EvpnType5Route>> queue = entry.getValue();
      deltaPair =
          deltaPair.union(processEvpnMessagesFromNeighbor(edge, queue, nc, EvpnType5Route.class));
    }
    return deltaPair;
  }

  /** Process all incoming EVPN messages for a given session, identified by {@code edge} */
  private <B extends EvpnRoute.Builder<B, R>, R extends EvpnRoute<B, R>>
      DeltaPair<R> processEvpnMessagesFromNeighbor(
          EdgeId edge,
          Queue<RouteAdvertisement<R>> queue,
          NetworkConfigurations nc,
          Class<R> clazz) {
    BgpPeerConfigId ourConfigId = edge.head();
    BgpPeerConfig ourBgpConfig = nc.getBgpPeerConfig(ourConfigId);
    assert ourBgpConfig != null; // because the edge exists
    assert ourBgpConfig.getEvpnAddressFamily() != null;
    // Reverse the edge so that these are "our" session properties - tail is this node.
    BgpSessionProperties ourSessionProperties = getSessionProperties(_topology, edge.reverse());
    EvpnMasterRib<R> targetRib =
        getRib(clazz, ourSessionProperties.isEbgp() ? RibType.EBGP : RibType.IBGP);
    RibDelta.Builder<R> toAdvertise = RibDelta.builder();
    RibDelta.Builder<R> toMerge = RibDelta.builder();
    while (!queue.isEmpty()) {
      RouteAdvertisement<R> routeAdvertisement = queue.remove();
      R route = routeAdvertisement.getRoute();
      B transformedBuilder =
          transformBgpRouteOnImport(
              route,
              ourSessionProperties.getLocalAs(),
              ourBgpConfig
                  .getEvpnAddressFamily()
                  .getAddressFamilyCapabilities()
                  .getAllowLocalAsIn(),
              ourSessionProperties.isEbgp(),
              _process,
              ourSessionProperties.getRemoteIp(),
              ourConfigId.getPeerInterface());
      if (transformedBuilder == null) {
        continue;
      }

      // Process route through import policy, if one exists
      String importPolicyName = ourBgpConfig.getEvpnAddressFamily().getImportPolicy();
      boolean acceptIncoming = true;
      if (importPolicyName != null) {
        RoutingPolicy importPolicy = _policies.get(importPolicyName).orElse(null);
        if (importPolicy != null) {
          acceptIncoming =
              importPolicy.processBgpRoute(
                  route,
                  transformedBuilder,
                  ourSessionProperties,
                  IN,
                  _successfulWatchedTracks::contains);
        }
      }
      if (!acceptIncoming) {
        continue;
      }
      R transformedRoute = transformedBuilder.build();

      // Merge into our own RIBs, and put into re-advertisement delta
      RibDelta<R> d = targetRib.mergeRouteGetDelta(transformedRoute);
      toAdvertise.from(d);
      toMerge.from(d);
    }

    BgpDelta<R> advertiseDelta =
        ourSessionProperties.isEbgp()
            ? new BgpDelta<>(toAdvertise.build(), RibDelta.empty())
            : new BgpDelta<>(RibDelta.empty(), toAdvertise.build());
    BgpDelta<R> mergeDelta =
        ourSessionProperties.isEbgp()
            ? new BgpDelta<>(toMerge.build(), RibDelta.empty())
            : new BgpDelta<>(RibDelta.empty(), toMerge.build());
    return new DeltaPair<>(advertiseDelta, mergeDelta);
  }

  /** Send out EVPN type 3 routes to our neighbors */
  private void sendOutEvpnType3Routes(
      RibDelta<EvpnType3Route> evpnDelta, NetworkConfigurations nc, Map<String, Node> allNodes) {
    _evpnType3IncomingRoutes
        .keySet()
        .forEach(edge -> sendEvpnType3RoutesToEdge(edge.reverse(), evpnDelta, nc, allNodes));
  }

  /** Send out EVPN type 5 routes to our neighbors */
  private void sendOutEvpnType5Routes(
      RibDelta<EvpnType5Route> evpnDelta, NetworkConfigurations nc, Map<String, Node> allNodes) {
    _evpnType5Advertisements.from(evpnDelta);
    _evpnType5IncomingRoutes
        .keySet()
        .forEach(edge -> sendEvpnType5RoutesToEdge(edge.reverse(), evpnDelta, nc, allNodes));
  }

  private void sendEvpnType3RoutesToEdge(
      EdgeId outgoingEdge,
      RibDelta<EvpnType3Route> delta,
      NetworkConfigurations nc,
      Map<String, Node> allNodes) {
    // Confirm edge is outgoing.
    assert _hostname.equals(outgoingEdge.tail().getHostname());
    BgpSessionProperties ourSession = getSessionProperties(_topology, outgoingEdge);
    Stream<RouteAdvertisement<EvpnType3Route>> evpnAdvertisements =
        getEvpnTransformedRouteStream(outgoingEdge, delta, nc, allNodes, ourSession);
    getNeighborBgpProcess(outgoingEdge.head(), allNodes)
        .enqueueEvpnType3Routes(outgoingEdge, evpnAdvertisements);
  }

  private void sendEvpnType5RoutesToEdge(
      EdgeId outgoingEdge,
      RibDelta<EvpnType5Route> evpnDelta,
      NetworkConfigurations nc,
      Map<String, Node> allNodes) {
    // Confirm edge is outgoing.
    assert _hostname.equals(outgoingEdge.tail().getHostname());
    BgpSessionProperties ourSession = getSessionProperties(_topology, outgoingEdge);
    Stream<RouteAdvertisement<EvpnType5Route>> evpnAdvertisements =
        getEvpnTransformedRouteStream(outgoingEdge, evpnDelta, nc, allNodes, ourSession);
    getNeighborBgpProcess(outgoingEdge.head(), allNodes)
        .enqueueEvpnType5Routes(outgoingEdge, evpnAdvertisements);
  }

  private @Nonnull <B extends EvpnRoute.Builder<B, R>, R extends EvpnRoute<B, R>>
      Stream<RouteAdvertisement<R>> getEvpnTransformedRouteStream(
          EdgeId outgoingEdge,
          RibDelta<R> evpnDelta,
          NetworkConfigurations nc,
          Map<String, Node> allNodes,
          BgpSessionProperties ourSession) {
    BgpPeerConfigId ourConfigId = outgoingEdge.tail();
    BgpPeerConfigId remoteConfigId = outgoingEdge.head();
    // Verify ourConfig is for this process.
    assert _hostname.equals(ourConfigId.getHostname());

    BgpPeerConfig ourConfig = nc.getBgpPeerConfig(ourConfigId);
    BgpPeerConfig remoteConfig = nc.getBgpPeerConfig(remoteConfigId);
    assert ourConfig != null; // Invariant of the edge existing
    assert remoteConfig != null; // Invariant of the edge existing
    BgpRoutingProcess remoteBgpRoutingProcess = getNeighborBgpProcess(remoteConfigId, allNodes);
    return evpnDelta.stream()
        .map(
            // TODO: take into account address-family session settings, such as add-path or
            //   advertise-inactive
            adv ->
                transformBgpRouteOnExport(
                        adv.getRoute(),
                        ourConfigId,
                        remoteConfigId,
                        ourConfig,
                        remoteConfig,
                        remoteBgpRoutingProcess,
                        ourSession,
                        Type.EVPN)
                    .map(r ->
                        RouteAdvertisement.<R>builder()
                            .setReason(
                                adv.getReason() == Reason.REPLACE
                                    ? Reason.WITHDRAW
                                    : adv.getReason())
                            .setRoute(r)
                            .build()))
        .filter(Optional::isPresent)
        .map(Optional::get);
  }

  /**
   * Given a {@link BgpRoute}, run it through the BGP outbound transformations and export routing
   * policy.
   *
   * @param exportCandidate a route to try and export
   * @param ourConfig {@link BgpPeerConfig} that sends the route
   * @param remoteConfig {@link BgpPeerConfig} that will be receiving the route
   * @param remoteBgpRoutingProcess {@link BgpRoutingProcess} that will be recieving the route
   * @param ourSessionProperties {@link BgpSessionProperties} representing the <em>outgoing</em>
   *     edge: i.e. the edge from {@code ourConfig} to {@code remoteConfig}
   * @param afType {@link AddressFamily.Type} for which the transformation should occur
   * @return The transformed route as a {@link Bgpv4Route}, or {@code null} if the route should not
   *     be exported.
   */
  <B extends BgpRoute.Builder<B, R>, R extends BgpRoute<B, R>>
      Optional<R> transformBgpRouteOnExport(
          BgpRoute<B, R> exportCandidate,
          BgpPeerConfigId ourConfigId,
          BgpPeerConfigId remoteConfigId,
          BgpPeerConfig ourConfig,
          BgpPeerConfig remoteConfig,
          BgpRoutingProcess remoteBgpRoutingProcess,
          BgpSessionProperties ourSessionProperties,
          AddressFamily.Type afType) {
    return transformBgpRouteOnExport(
        exportCandidate,
        ourConfigId,
        remoteConfigId,
        ourConfig,
        remoteConfig,
        remoteBgpRoutingProcess,
        ourSessionProperties,
        afType,
        _successfulWatchedTracks::contains,
        true);
  }

  /**
   * As {@link #transformBgpRouteOnExport(BgpRoute, BgpPeerConfigId, BgpPeerConfigId, BgpPeerConfig,
   * BgpPeerConfig, BgpRoutingProcess, BgpSessionProperties, AddressFamily.Type)}, with the export
   * policy reading {@code successfulTracks}, and recording the outcome in the prefix tracer only
   * where {@code trace}.
   */
  private <B extends BgpRoute.Builder<B, R>, R extends BgpRoute<B, R>>
      Optional<R> transformBgpRouteOnExport(
          BgpRoute<B, R> exportCandidate,
          BgpPeerConfigId ourConfigId,
          BgpPeerConfigId remoteConfigId,
          BgpPeerConfig ourConfig,
          BgpPeerConfig remoteConfig,
          BgpRoutingProcess remoteBgpRoutingProcess,
          BgpSessionProperties ourSessionProperties,
          AddressFamily.Type afType,
          Predicate<String> successfulTracks,
          boolean trace) {
    // Verify that our means this routing process
    assert ourConfigId.getHostname().equals(_hostname);

    // Do some sanity checking first -- AF and policies should exist
    AddressFamily addressFamily = ourConfig.getAddressFamily(afType);
    checkArgument(
        addressFamily != null,
        "Missing address family %s for BGP peer %s",
        addressFamily,
        ourConfigId);
    String exportPolicyName = addressFamily.getExportPolicy();
    assert exportPolicyName != null; // Conversion guarantee
    RoutingPolicy exportPolicy = _policies.get(exportPolicyName).orElse(null);
    assert exportPolicy != null; // Conversion guarantee

    B transformedOutgoingRouteBuilder =
        BgpProtocolHelper.transformBgpRoutePreExport(
            ourConfig,
            remoteConfig,
            ourSessionProperties,
            _process,
            remoteBgpRoutingProcess._process,
            exportCandidate,
            addressFamily.getType());

    if (transformedOutgoingRouteBuilder == null) {
      // This route could not be exported for core bgp protocol reasons
      return Optional.empty();
    }

    // Process transformed outgoing route by the export policy
    boolean shouldExport =
        exportPolicy.processBgpRoute(
            exportCandidate,
            transformedOutgoingRouteBuilder,
            ourSessionProperties,
            Direction.OUT,
            successfulTracks);

    if (!shouldExport) {
      // This route could not be exported due to export policy
      if (trace) {
        _prefixTracer.filtered(
            exportCandidate.getNetwork(),
            remoteConfigId.getHostname(),
            ourSessionProperties.getRemoteIp(),
            remoteConfigId.getVrfName(),
            exportPolicyName,
            Direction.OUT);
      }
      return Optional.empty();
    }
    if (exportCandidate instanceof EvpnType5Route evpnType5Route) {
      // Need to specially set NH for EVPN type 5 routes.
      // invariants of export candidate being EVPN
      assert addressFamily instanceof EvpnAddressFamily;
      assert transformedOutgoingRouteBuilder instanceof EvpnType5Route.Builder;
      if (!BgpProtocolHelper.setEvpnType5NhPostExport(
          (EvpnType5Route.Builder) transformedOutgoingRouteBuilder,
          (EvpnAddressFamily) addressFamily,
          exportCandidate.getNextHop(),
          evpnType5Route.getVni())) {
        // do not export if next hop could not be set
        return Optional.empty();
      }
    }
    // Apply final post-policy transformations before sending advertisement to neighbor
    BgpProtocolHelper.transformBgpRoutePostExport(
        exportCandidate,
        transformedOutgoingRouteBuilder,
        ourSessionProperties,
        addressFamily,
        exportCandidate.getNextHopIp(),
        _pathIdGenerators,
        _routesToPathIds);
    // Successfully exported route
    R transformedOutgoingRoute = transformedOutgoingRouteBuilder.build();

    if (trace) {
      _prefixTracer.sentTo(
          transformedOutgoingRoute.getNetwork(),
          remoteConfigId.getHostname(),
          ourSessionProperties.getRemoteIp(),
          remoteConfigId.getVrfName(),
          exportPolicyName);
    }

    return Optional.of(transformedOutgoingRoute);
  }

  /**
   * Given an {@link AbstractRoute}, run it through the BGP outbound transformations and export
   * routing policy.
   *
   * @param exportCandidate a route to try and export
   * @param ourConfig {@link BgpPeerConfig} that sends the route
   * @param ourSessionProperties {@link BgpSessionProperties} representing the <em>outgoing</em>
   *     edge: i.e. the edge from {@code ourConfig} to {@code remoteConfig}
   * @return The transformed route as a {@link Bgpv4Route}, or {@code null} if the route should not
   *     be exported.
   */
  /*
   * Notes:
   *   our == edge.tail == sender == local          (this BgpRoutingProcess)
   *   remote == edge.head == receiver              (the neighbor's BgpRoutingProcess)
   */
  @Nullable
  Bgpv4Route exportNonBgpRouteToBgp(
      @Nonnull AnnotatedRoute<AbstractRoute> exportCandidate,
      @Nonnull BgpPeerConfigId remoteConfigId,
      @Nonnull BgpPeerConfig ourConfig,
      @Nonnull BgpSessionProperties ourSessionProperties) {
    return exportNonBgpRouteToBgp(
        exportCandidate,
        remoteConfigId,
        ourConfig,
        ourSessionProperties,
        _successfulWatchedTracks::contains,
        true);
  }

  /**
   * As {@link #exportNonBgpRouteToBgp(AnnotatedRoute, BgpPeerConfigId, BgpPeerConfig,
   * BgpSessionProperties)}, with the export policy reading {@code successfulTracks}, and recording
   * the outcome in the prefix tracer only where {@code trace}.
   */
  private @Nullable Bgpv4Route exportNonBgpRouteToBgp(
      @Nonnull AnnotatedRoute<AbstractRoute> exportCandidate,
      @Nonnull BgpPeerConfigId remoteConfigId,
      @Nonnull BgpPeerConfig ourConfig,
      @Nonnull BgpSessionProperties ourSessionProperties,
      Predicate<String> successfulTracks,
      boolean trace) {
    @Nullable AddressFamily v4Family = ourConfig.getIpv4UnicastAddressFamily();
    if (v4Family == null) {
      return null;
    }
    String exportPolicyName = v4Family.getExportPolicy();
    assert exportPolicyName != null; // Conversion guarantee
    RoutingPolicy exportPolicy = _policies.getOrThrow(exportPolicyName);
    RoutingProtocol protocol =
        ourSessionProperties.isEbgp() ? RoutingProtocol.BGP : RoutingProtocol.IBGP;

    Bgpv4Route.Builder transformedOutgoingRouteBuilder =
        exportCandidate.getRoute() instanceof GeneratedRoute generatedRoute
            ? BgpProtocolHelper.convertGeneratedRouteToBgp(
                generatedRoute,
                Optional.ofNullable(generatedRoute.getAttributePolicy())
                    .flatMap(_policies::get)
                    .orElse(null),
                _process.getRouterId(),
                NextHopIp.of(ourSessionProperties.getLocalIp()),
                false)
                .toBuilder()
            : convertNonBgpRouteToBgpRoute(
                exportCandidate,
                getRouterId(),
                ourSessionProperties.getLocalIp(),
                _process.getAdminCost(protocol),
                protocol,
                REDISTRIBUTE);

    // Process transformed outgoing route by the export policy
    boolean shouldExport =
        exportPolicy.processBgpRoute(
            exportCandidate,
            transformedOutgoingRouteBuilder,
            ourSessionProperties,
            Direction.OUT,
            successfulTracks);

    if (!shouldExport) {
      // This route could not be exported due to export policy
      if (trace) {
        _prefixTracer.filtered(
            exportCandidate.getNetwork(),
            remoteConfigId.getHostname(),
            ourSessionProperties.getRemoteIp(),
            remoteConfigId.getVrfName(),
            exportPolicyName,
            Direction.OUT);
      }
      return null;
    }

    // Apply final post-policy transformations before sending advertisement to neighbor
    BgpProtocolHelper.transformBgpRoutePostExport(
        exportCandidate,
        transformedOutgoingRouteBuilder,
        ourSessionProperties,
        v4Family,
        null,
        _pathIdGenerators,
        _routesToPathIds);

    // Successfully exported route
    Bgpv4Route transformedOutgoingRoute = transformedOutgoingRouteBuilder.build();
    if (trace) {
      _prefixTracer.sentTo(
          transformedOutgoingRoute.getNetwork(),
          remoteConfigId.getHostname(),
          ourSessionProperties.getRemoteIp(),
          remoteConfigId.getVrfName(),
          exportPolicyName);
    }

    return transformedOutgoingRoute;
  }

  @VisibleForTesting
  void processExternalBgpAdvertisement(BgpAdvertisement advert) {
    Ip srcIp = advert.getSrcIp();
    // TODO: support passive and unnumbered bgp connections
    BgpActivePeerConfig neighbor = _process.getActiveNeighbors().get(srcIp);
    assert neighbor != null; // invariant of being processed

    // Build a route based on the type of this advertisement
    BgpAdvertisementType type = advert.getType();
    boolean ebgp = type.isEbgp();
    RoutingProtocol targetProtocol = ebgp ? RoutingProtocol.BGP : RoutingProtocol.IBGP;
    // As for routes from a peer in the snapshot: an iBGP route from a neighbor configured as a
    // route reflector client is reflected to every other peer.
    boolean fromRouteReflectorClient =
        !ebgp && neighbor.getIpv4UnicastAddressFamily().getRouteReflectorClient();

    // Route advertisement does not contain its admin distance.
    int admin = _process.getAdminCost(targetProtocol);

    if (type.isReceived()) {
      // Since the route is received, it is from a post-import-chain view of the route.
      // Copy its attributes directly where possible then directly import it into the RIB.
      Bgpv4Route route =
          Bgpv4Route.builder()
              .setAdmin(admin)
              .setAsPath(advert.getAsPath())
              .setClusterList(advert.getClusterList())
              .setCommunities(advert.getCommunities())
              .setLocalPreference(advert.getLocalPreference())
              .setMetric(advert.getMed())
              .setNetwork(advert.getNetwork())
              .setNextHopIp(advert.getNextHopIp())
              .setOriginatorIp(firstNonNull(advert.getOriginatorIp(), advert.getSrcIp()))
              .setOriginMechanism(LEARNED)
              .setOriginType(advert.getOriginType())
              .setProtocol(targetProtocol)
              // TODO: support external unnumbered session, i.e. ReceivedFromInterface
              .setReceivedFrom(ReceivedFromIp.of(advert.getSrcIp()))
              .setReceivedFromRouteReflectorClient(fromRouteReflectorClient)
              .setSrcProtocol(advert.getSrcProtocol())
              // TODO: possibly support setting tag
              .setWeight(advert.getWeight())
              .build();
      processMergeInEbgpRib(route, ebgp);
      processMergeInBgpRib(route);
    } else {
      // Since the route was logged after sending, it is from a pre-import-chain view of the route.
      // Override some attributes with local ones, then send it through the import policy.
      long localPreference;
      if (ebgp) {
        localPreference = DEFAULT_LOCAL_PREFERENCE;
      } else {
        localPreference = advert.getLocalPreference();
      }
      Bgpv4Route transformedOutgoingRoute =
          Bgpv4Route.builder()
              .setAsPath(advert.getAsPath())
              .setClusterList(advert.getClusterList())
              .setCommunities(advert.getCommunities())
              .setLocalPreference(localPreference)
              .setMetric(advert.getMed())
              .setNetwork(advert.getNetwork())
              .setNextHopIp(advert.getNextHopIp())
              .setOriginatorIp(firstNonNull(advert.getOriginatorIp(), advert.getSrcIp()))
              // Don't know the origin mechanism on the sender, but for us it will be LEARNED
              .setOriginMechanism(LEARNED)
              .setOriginType(advert.getOriginType())
              .setProtocol(targetProtocol)
              // TODO: support external unnumbered session, i.e. ReceivedFromInterface
              .setReceivedFrom(ReceivedFromIp.of(advert.getSrcIp()))
              .setReceivedFromRouteReflectorClient(fromRouteReflectorClient)
              .setSrcProtocol(advert.getSrcProtocol())
              .build();
      Bgpv4Route.Builder transformedIncomingRouteBuilder =
          transformedOutgoingRoute.toBuilder()
              .setAdmin(admin)
              .setProtocol(targetProtocol)
              .setSrcProtocol(targetProtocol);
      String ipv4ImportPolicyName = neighbor.getIpv4UnicastAddressFamily().getImportPolicy();
      // TODO: ensure there is always an import policy

      /*
       * CREATE INCOMING ROUTE
       */
      boolean acceptIncoming = true;
      if (ipv4ImportPolicyName != null) {
        RoutingPolicy ipv4ImportPolicy = _policies.get(ipv4ImportPolicyName).orElse(null);
        if (ipv4ImportPolicy != null) {
          acceptIncoming =
              processExternalBgpAdvertisementImport(
                  transformedOutgoingRoute,
                  transformedIncomingRouteBuilder,
                  neighbor,
                  ipv4ImportPolicy,
                  _successfulWatchedTracks::contains);
        }
      }
      if (acceptIncoming) {
        Bgpv4Route transformedIncomingRoute = transformedIncomingRouteBuilder.build();
        processMergeInEbgpRib(transformedIncomingRoute, ebgp);
        processMergeInBgpRib(transformedIncomingRoute);
      }
    }
  }

  /**
   * Merges the given {@link Bgpv4Route} into {@link #_ebgpv4Rib} if {@code ebgp} and the RIB is
   * maintained, updating the eBGP multipath and best path delta builders. Returns the multipath
   * delta associated with the merge, empty if nothing was done.
   */
  private RibDelta<Bgpv4Route> processMergeInEbgpRib(Bgpv4Route route, boolean ebgp) {
    return processMergeOrRemoveInEbgpRib(route, ebgp, true);
  }

  /**
   * Removes the given {@link Bgpv4Route} from {@link #_ebgpv4Rib} if {@code ebgp} and the RIB is
   * maintained, updating the eBGP multipath and best path delta builders. Returns the multipath
   * delta associated with the removal, empty if nothing was done.
   */
  private RibDelta<Bgpv4Route> processRemoveInEbgpRib(Bgpv4Route route, boolean ebgp) {
    return processMergeOrRemoveInEbgpRib(route, ebgp, false);
  }

  /**
   * Merges or removes the given {@link Bgpv4Route} from {@link #_ebgpv4Rib}, updating the eBGP
   * multipath and best path delta builders. Does nothing for an iBGP route, or when the RIB is not
   * maintained. Returns the multipath delta associated with the change.
   *
   * @param ebgp Whether the route was learned over eBGP
   * @param merge Whether to merge the given route (if false, removes it)
   */
  private RibDelta<Bgpv4Route> processMergeOrRemoveInEbgpRib(
      Bgpv4Route route, boolean ebgp, boolean merge) {
    if (!ebgp || !_maintainEbgpRib) {
      return RibDelta.empty();
    }
    return processMergeOrRemove(
        _ebgpv4Rib, route, _ebgpv4DeltaBuilder, _ebgpv4DeltaBestPathBuilder, merge);
  }

  /**
   * Merges the given {@link Bgpv4Route} into {@link #_bgpv4Rib}, updating its multipath and best
   * path delta builders accordingly. Returns the multipath delta associated with the merge.
   */
  private RibDelta<Bgpv4Route> processMergeInBgpRib(Bgpv4Route route) {
    return processMergeOrRemoveInBgpRib(route, true);
  }

  /**
   * Removes the given {@link Bgpv4Route} from {@link #_bgpv4Rib}, updating its multipath and best
   * path delta builders accordingly. Returns the multipath delta associated with the removal.
   */
  private RibDelta<Bgpv4Route> processRemoveInBgpRib(Bgpv4Route route) {
    return processMergeOrRemoveInBgpRib(route, false);
  }

  /**
   * Merges or removes the given {@link Bgpv4Route} in {@link #_bgpv4Rib}, updating its multipath
   * and best path delta builders accordingly. Returns the multipath delta associated with the
   * change.
   *
   * @param merge Whether to merge the given route (if false, removes it)
   */
  private RibDelta<Bgpv4Route> processMergeOrRemoveInBgpRib(Bgpv4Route route, boolean merge) {
    return processMergeOrRemove(
        _bgpv4Rib, route, _bgpv4DeltaBuilder, _bgpv4DeltaBestPathBuilder, merge);
  }

  /**
   * Merges or removes the given {@link Bgpv4Route} from the given {@link Bgpv4Rib}, updating both
   * the multipath and best path delta builders accordingly. Returns the multipath delta associated
   * with the change.
   *
   * @param merge Whether to merge the given route (if false, removes it)
   */
  private RibDelta<Bgpv4Route> processMergeOrRemove(
      Bgpv4Rib bgpRib,
      Bgpv4Route route,
      RibDelta.Builder<Bgpv4Route> multipathDeltaBuilder,
      RibDelta.Builder<Bgpv4Route> bestPathDeltaBuilder,
      boolean merge) {
    BgpRib.MultipathRibDelta<Bgpv4Route> delta =
        merge
            ? bgpRib.multipathMergeRouteGetDelta(route)
            : bgpRib.multipathRemoveRouteGetDelta(route);
    multipathDeltaBuilder.from(delta.getMultipathDelta());
    bestPathDeltaBuilder.from(delta.getBestPathDelta());
    return delta.getMultipathDelta();
  }

  @VisibleForTesting
  static boolean processExternalBgpAdvertisementImport(
      Bgpv4Route inputRoute,
      Bgpv4Route.Builder outputRouteBuilder,
      BgpActivePeerConfig neighbor,
      RoutingPolicy ipv4ImportPolicy,
      Predicate<String> successfulTrack) {
    // concoct a minimal session properties object: helps with route map constructs like
    // next-hop peer-address. note that "tail" is "this node" for routing policy.
    BgpSessionProperties ourSessionProperties =
        (neighbor.getLocalAs() != null
                && !neighbor.getRemoteAsns().isEmpty()
                && neighbor.getLocalIp() != null
                && neighbor.getPeerAddress() != null)
            ? BgpSessionProperties.builder()
                .setLocalAs(neighbor.getLocalAs())
                .setRemoteAs(neighbor.getRemoteAsns().least())
                .setLocalIp(neighbor.getLocalIp())
                .setRemoteIp(neighbor.getPeerAddress())
                .setAddressFamilies(
                    ImmutableSet.of(Type.IPV4_UNICAST)) // the import policy is IPV4 itself
                .build()
            : null;

    // TODO Figure out whether transformedOutgoingRoute ought to have an annotation
    return ipv4ImportPolicy.processBgpRoute(
        inputRoute, outputRouteBuilder, ourSessionProperties, IN, successfulTrack);
  }

  /**
   * Identifies the given external advertisements for this node and saves them. They will be
   * processed at the start of the BGP computation.
   *
   * @param externalAdverts a set of external BGP advertisements
   * @param ipVrfOwners mapping of IPs to their owners in our network
   */
  void stageExternalAdvertisements(
      Set<BgpAdvertisement> externalAdverts, Map<Ip, Map<String, Set<String>>> ipVrfOwners) {
    // Retain only advertisements that are valid, and stage them for processing once we start up.
    _externalAdvertisements =
        externalAdverts.stream()
            .filter(advert -> {
              // If it is not for us, ignore it
              if (!advert.getDstNode().equals(_hostname)) {
                return false;
              }

              // If we don't own the IP for this advertisement, ignore it
              Ip dstIp = advert.getDstIp();
              Map<String, Set<String>> dstIpOwners = ipVrfOwners.get(dstIp);
              if (dstIpOwners == null || !dstIpOwners.containsKey(_hostname)) {
                return false;
              }

              Ip srcIp = advert.getSrcIp();
              // TODO: support passive and unnumbered bgp connections
              BgpPeerConfig neighbor = _process.getActiveNeighbors().get(srcIp);
              if (neighbor == null) {
                return false;
              }

              if (advert.getType().isEbgp()
                  && advert.getAsPath().containsAs(neighbor.getLocalAs())
                  && !neighbor
                      .getIpv4UnicastAddressFamily()
                      .getAddressFamilyCapabilities()
                      .getAllowLocalAsIn()) {
                // skip routes containing this peer's AS unless the session is configured to
                // allow loops.
                return false;
              }

              return true;
            })
            .collect(ImmutableSet.toImmutableSet());
    if (_externalAdvertisements.isEmpty()) {
      _externalAdvertisements = null;
    }
  }

  private static @Nonnull BgpSessionProperties getSessionProperties(
      BgpTopology bgpTopology, EdgeId edge) {
    Optional<BgpSessionProperties> session =
        bgpTopology.getGraph().edgeValue(edge.tail(), edge.head());
    // BGP topology edge guaranteed to exist since the session is established
    assert session.isPresent();
    return session.get();
  }

  int iterationHashCode() {
    // endOfRound gets called before computing iteration hashcode, so delta builders should be
    // empty. We will consider the finalized deltas from the previous round instead.
    assert _ebgpv4DeltaBuilder.isEmpty();
    assert _ebgpv4DeltaBestPathBuilder.isEmpty();
    assert _bgpv4DeltaBuilder.isEmpty();
    assert _bgpv4DeltaBestPathBuilder.isEmpty();
    return Streams.concat(
            Stream.of(
                // RIBs
                _bgpv4Rib.getRoutes(),
                _evpnType3Rib.getRoutes(),
                _evpnType5Rib.getRoutes(),
                // Outgoing RIB deltas
                _ebgpv4DeltaPrev,
                _ebgpv4DeltaPrevBestPath,
                _bgpv4DeltaPrev,
                _bgpv4DeltaPrevBestPath,
                _allPathsToLeakPrev),
            // Message queues
            messageQueueStream(_evpnType3IncomingRoutes),
            messageQueueStream(_evpnType5IncomingRoutes))
        .collect(toOrderedHashCode());
  }

  public void importCrossVrfV4Routes(
      Stream<RouteAdvertisement<Bgpv4Route>> routesToLeak, BgpVrfLeakConfig bgpConfig) {
    @Nullable RoutingPolicy policy = leakImportPolicy(bgpConfig);
    Map<Bgpv4Route, Bgpv4Route> leaked =
        _leakedByConfig.computeIfAbsent(bgpConfig, k -> new LinkedHashMap<>());
    Set<Bgpv4Route> trackDependent =
        _trackDependentByConfig.computeIfAbsent(bgpConfig, k -> new LinkedHashSet<>());
    routesToLeak.forEach(ra -> {
      Bgpv4Route route = ra.getRoute();
      LOGGER.trace("Node {}, VRF {}, Leaking bgpv4 route {}", _hostname, _vrfName, route);
      if (ra.isWithdrawn()) {
        // Withdraw what this leak imported for the route, which is not the route itself: the
        // leak rewrote its next hop and the import policy may have changed it. Not decided by
        // re-running the policy either, which may now read different tracks.
        trackDependent.remove(route);
        Bgpv4Route previous = leaked.remove(route);
        if (previous != null) {
          removeLeakedV4Route(previous);
        }
        return;
      }
      leakV4Route(route, bgpConfig, policy, leaked, trackDependent);
    });
  }

  /**
   * Re-evaluates one leak's routes whose import policy read a watched track, for when the tracks
   * changed: what the policy rejected may now be accepted, and the reverse, and the source's deltas
   * would offer neither again. A route the policy treats as before keeps its RIB entry, and a leak
   * whose policy read no track does nothing.
   */
  public void reevaluateCrossVrfV4Routes(BgpVrfLeakConfig bgpConfig) {
    Set<Bgpv4Route> trackDependent = _trackDependentByConfig.get(bgpConfig);
    if (trackDependent == null || trackDependent.isEmpty()) {
      return;
    }
    @Nullable RoutingPolicy policy = leakImportPolicy(bgpConfig);
    Map<Bgpv4Route, Bgpv4Route> leaked =
        _leakedByConfig.computeIfAbsent(bgpConfig, k -> new LinkedHashMap<>());
    for (Bgpv4Route route : ImmutableList.copyOf(trackDependent)) {
      leakV4Route(route, bgpConfig, policy, leaked, trackDependent);
    }
  }

  private @Nullable RoutingPolicy leakImportPolicy(BgpVrfLeakConfig bgpConfig) {
    return Optional.ofNullable(bgpConfig.getImportPolicy()).flatMap(_policies::get).orElse(null);
  }

  /**
   * Evaluates {@code route} under one leak and brings what it imported for the route up to date,
   * recording whether the evaluation read a watched track.
   */
  private void leakV4Route(
      Bgpv4Route route,
      BgpVrfLeakConfig bgpConfig,
      @Nullable RoutingPolicy policy,
      Map<Bgpv4Route, Bgpv4Route> leaked,
      Set<Bgpv4Route> trackDependent) {
    /*
     Once the route is leaked to a new VRF it can become routing again (it could have been
     non-routing after redistribution). Also, update the next hop to be next-vrf
    */
    Bgpv4Route.Builder builder =
        route.toBuilder()
            .setNonRouting(false)
            .setNextHop(NextHopVrf.of(bgpConfig.getImportFromVrf()))
            .addCommunities(bgpConfig.getAttachRouteTargets());
    switch (route.getSrcProtocol()) {
      case AGGREGATE: // local BGP route
      case BGP:
      case IBGP:
        break;
      default:
        builder.setAdmin(bgpConfig.getAdmin()).setWeight(bgpConfig.getWeight());
        break;
    }

    // Process route through import policy, if one exists
    boolean accept = true;
    boolean[] readTrack = {false};
    if (policy != null) {
      accept =
          policy.processBgpRoute(
              route,
              builder,
              null,
              IN,
              track -> {
                readTrack[0] = true;
                return _successfulWatchedTracks.contains(track);
              });
    }
    if (readTrack[0]) {
      trackDependent.add(route);
    } else {
      trackDependent.remove(route);
    }
    @Nullable Bgpv4Route transformedRoute = accept ? builder.build() : null;
    @Nullable Bgpv4Route previous = leaked.get(route);
    if (Objects.equals(previous, transformedRoute)) {
      return;
    }
    if (previous != null) {
      leaked.remove(route);
      removeLeakedV4Route(previous);
    }
    if (transformedRoute != null) {
      LOGGER.debug("Node {}, VRF {}, route {} leaked", _hostname, _vrfName, transformedRoute);
      addLeakedV4Route(transformedRoute);
      leaked.put(route, transformedRoute);
    } else {
      LOGGER.trace(
          "Node {}, VRF {}, route {} not leaked because policy denied", _hostname, _vrfName, route);
    }
  }

  /**
   * Adds a route a leak imported. Two leaks may import the same route, so it enters the RIBs with
   * the first and leaves them with the last.
   */
  private void addLeakedV4Route(Bgpv4Route route) {
    if (_importedFromOtherVrfs.add(route, 1) == 0) {
      processMergeInEbgpRib(route, route.getProtocol() != RoutingProtocol.IBGP);
      processMergeInBgpRib(route);
    }
  }

  /** Removes a route a leak imported; see {@link #addLeakedV4Route}. */
  private void removeLeakedV4Route(Bgpv4Route route) {
    if (_importedFromOtherVrfs.remove(route, 1) == 1) {
      processRemoveInEbgpRib(route, route.getProtocol() != RoutingProtocol.IBGP);
      processRemoveInBgpRib(route);
    }
  }

  /**
   * Stages for the main RIB what this round's cross-VRF imports, with everything else this round
   * changed in the BGP RIB, leave there. Called once after all of a VRF's leaks rather than after
   * each.
   */
  void stageCrossVrfImports() {
    unstage();
  }

  /**
   * Whether this process's BGP leaks must be re-run in full, clearing the request. True once per
   * change of the watched tracks.
   */
  boolean consumeLeakReevaluation() {
    boolean pending = _leakReevaluationPending;
    _leakReevaluationPending = false;
    return pending;
  }

  /**
   * Imports the provided BGPv4 route advertisements to our EVPN RIB.
   *
   * @param routesToLeak BGPv4 delta from exporting VRF
   * @param vni VNI of exporting VRF
   */
  public void importCrossVrfV4RoutesToEvpn(
      Stream<RouteAdvertisement<Bgpv4Route>> routesToLeak,
      Bgpv4ToEvpnVrfLeakConfig leakConfig,
      int vni,
      NetworkConfigurations nc,
      Map<String, Node> allNodes) {
    RibDelta.Builder<EvpnType5Route> type5Delta = RibDelta.builder();
    @Nullable
    RoutingPolicy exportPolicy =
        Optional.ofNullable(leakConfig.getExportPolicy()).flatMap(_policies::get).orElse(null);
    routesToLeak.forEach(adv -> {
      EvpnType5Route evpnRoute =
          toEvpnType5Route(
              adv.getRoute(),
              leakConfig.getSrcVrfRouteDistinguisher(),
              leakConfig.getAttachRouteTargets(),
              vni);
      if (exportPolicy != null) {
        // Runs after the route-targets are attached, so the policy may rewrite them.
        EvpnType5Route.Builder builder = evpnRoute.toBuilder();
        if (!exportPolicy.processBgpRoute(
            evpnRoute, builder, null, OUT, _successfulWatchedTracks::contains)) {
          return;
        }
        evpnRoute = builder.build();
      }
      if (adv.isWithdrawn()) {
        type5Delta.remove(evpnRoute, adv.getReason());
      } else {
        type5Delta.add(evpnRoute);
      }
    });

    // Merge resulting EVPN routes, and advertise the best one per prefix. No point queueing them
    // for main RIB because they're nonrouting.
    _evpnType5DeltaBuilder.from(importRibDelta(_evpnType5Rib, type5Delta.build()));
    sendOutEvpnType5Routes(importRibDelta(_localType5EvpnRib, type5Delta.build()), nc, allNodes);
  }

  /** Convert a BGP v4 route to a EVPN type 5 route. */
  @VisibleForTesting
  static @Nonnull EvpnType5Route toEvpnType5Route(
      Bgpv4Route route, RouteDistinguisher rd, Set<ExtendedCommunity> rt, int vni) {
    return EvpnType5Route.builder()
        .setNetwork(route.getNetwork())
        .setAsPath(route.getAsPath())
        .setCommunities(route.getCommunities())
        .addCommunities(rt) // add route targets
        .setLocalPreference(route.getLocalPreference())
        .setMetric(route.getMetric())
        .setNextHop(NextHopDiscard.instance())
        .setOriginatorIp(route.getOriginatorIp())
        .setOriginMechanism(route.getOriginMechanism())
        .setOriginType(route.getOriginType())
        .setPathId(route.getPathId())
        .setProtocol(route.getProtocol())
        .setReceivedFrom(route.getReceivedFrom())
        .setReceivedFromRouteReflectorClient(route.getReceivedFromRouteReflectorClient())
        .setRouteDistinguisher(rd)
        .setSrcProtocol(route.getSrcProtocol())
        .setTag(route.getTag())
        .setVni(vni)
        .setWeight(route.getWeight())
        .build();
  }

  public void importCrossVrfEvpnRoutesToV4(
      Stream<RouteAdvertisement<EvpnType5Route>> routesToLeak,
      EvpnToBgpv4VrfLeakConfig leakConfig,
      @Nullable RouteDistinguisher selfRd) {
    // TODO: Should type 3 routes leak?
    @Nullable
    RoutingPolicy policy =
        Optional.ofNullable(leakConfig.getImportPolicy()).flatMap(_policies::get).orElse(null);
    Stream<RouteAdvertisement<EvpnType5Route>> filteredRoutes =
        routesToLeak.filter(ra -> {
          // Import loop prevention heuristic: exclude route if originated from this VRF
          return selfRd == null || !selfRd.equals(ra.getRoute().getRouteDistinguisher());
        });
    filteredRoutes.forEach(ra -> {
      EvpnType5Route route = ra.getRoute();
      LOGGER.trace("Node {}, VRF {}, Leaking EVPN route {}", _hostname, _vrfName, route);

      Bgpv4Route.Builder builder = evpnRouteToBgpv4Route(route);

      // Process route through import policy, if one exists
      boolean accept = true;
      if (policy != null) {
        accept =
            policy.processBgpRoute(route, builder, null, IN, _successfulWatchedTracks::contains);
      }
      if (accept) {
        Bgpv4Route transformedRoute = builder.build();
        if (ra.isWithdrawn()) {
          processRemoveInEbgpRib(transformedRoute, route.getProtocol() != RoutingProtocol.IBGP);
          processRemoveInBgpRib(transformedRoute);
          _importedFromOtherVrfs.remove(transformedRoute);
        } else {
          RibDelta<Bgpv4Route> d =
              processMergeInEbgpRib(transformedRoute, route.getProtocol() != RoutingProtocol.IBGP);
          LOGGER.debug("Node {}, VRF {}, route {} leaked from EVPN", _hostname, _vrfName, d);
          processMergeInBgpRib(transformedRoute);
          _importedFromOtherVrfs.add(transformedRoute);
        }
      } else {
        LOGGER.trace(
            "Node {}, VRF {}, route {} not leaked because policy denied",
            _hostname,
            _vrfName,
            route);
      }
    });
  }

  /** Convert an EVPN route to a BGPv4 route. */
  private @Nonnull Bgpv4Route.Builder evpnRouteToBgpv4Route(EvpnType5Route route) {
    assert !(route.getNextHop() instanceof NextHopVrf);
    // TODO Can customized admin on a BGP route be preserved when it's leaked to EVPN?
    //  Or, can EVPN routes be assigned custom admin values? If so, EvpnRoute admin needs to be
    //  settable (but possibly not affect EVPN route comparison).
    int admin;
    switch (route.getProtocol()) {
      case AGGREGATE:
        admin = _process.getLocalAdminCost();
        break;
      case BGP:
        admin = _process.getEbgpAdminCost();
        break;
      case IBGP:
      default:
        // No other protocols should be possible for any BGP route (including EVPN routes)
        assert route.getProtocol() == RoutingProtocol.IBGP;
        admin = _process.getIbgpAdminCost();
    }
    return evpnRouteToBgpv4Route(route, admin);
  }

  @VisibleForTesting
  static @Nonnull Bgpv4Route.Builder evpnRouteToBgpv4Route(EvpnType5Route route, int admin) {
    return Bgpv4Route.builder()
        .setNetwork(route.getNetwork())
        .setAdmin(admin)
        .setAsPath(route.getAsPath())
        .setCommunities(route.getCommunities())
        .setLocalPreference(route.getLocalPreference())
        .setMetric(route.getMetric())
        .setNextHop(route.getNextHop())
        .setOriginatorIp(route.getOriginatorIp())
        .setOriginMechanism(route.getOriginMechanism())
        .setOriginType(route.getOriginType())
        .setProtocol(route.getProtocol())
        .setReceivedFrom(route.getReceivedFrom())
        .setReceivedFromRouteReflectorClient(route.getReceivedFromRouteReflectorClient())
        .setSrcProtocol(route.getSrcProtocol())
        .setTag(route.getTag())
        .setWeight(route.getWeight());
  }

  public void endOfRound() {
    // Delete all the state from the start of a topology round.
    _evpnEdgesWentUp = ImmutableSet.of();
    _unicastEdgesWentUp = ImmutableSet.of();
    // Delete the external state, now that it is no longer needed
    _mainRibPrev = ImmutableSet.of();
    // Main RIB delta for exporting directly from main RIB
    _mainRibDelta = RibDelta.empty();
    // No longer need to send full advertisement set until after we recompute tracks.
    _successfulWatchedTracksChanged = false;
  }

  /**
   * Returns true iff any active session requires sending all routes, not just best-paths. When
   * false, this enables a compute and storage savings as we do not need to materialize all routes.
   */
  private boolean computeAnySessionHasAdditionalPaths() {
    for (EdgeId edge : _bgpv4Edges) {
      // Edges are receiver-oriented, so need to reverse for the sender-side configuration.
      if (getBgpSessionProperties(_topology, edge.reverse()).getAdditionalPaths()) {
        return true;
      }
    }
    return false;
  }

  @VisibleForTesting
  static void preallocatePathIds(
      Stream<? extends AbstractRouteDecorator> routes,
      Map<Prefix, Integer> pathIdGenerators,
      Map<AbstractRouteDecorator, Integer> routesToPathIds) {
    routes
        .filter(route -> !routesToPathIds.containsKey(route))
        .sorted(PATH_ID_ROUTE_COMPARATOR)
        .forEach(route ->
            routesToPathIds.computeIfAbsent(
                route,
                k ->
                    pathIdGenerators.compute(
                        k.getNetwork(), (prefix, lastId) -> lastId == null ? 1 : lastId + 1)));
  }

  private void preallocatePathIdsForCurrentRoutes() {
    Stream<? extends AbstractRouteDecorator> candidates = _bgpv4Rib.getRoutes().stream();
    if (!_exportFromBgpRib) {
      candidates =
          Stream.concat(
              candidates,
              _mainRib.getRoutes().stream()
                  .filter(route -> !(route.getRoute() instanceof BgpRoute)));
    }
    preallocatePathIds(candidates, _pathIdGenerators, _routesToPathIds);
  }

  private void updateAdditionalPathsPathIdState() {
    if (computeAnySessionHasAdditionalPaths()) {
      if (!_pathIdsInitializedForAdditionalPaths) {
        preallocatePathIdsForCurrentRoutes();
        _pathIdsInitializedForAdditionalPaths = true;
      }
    } else {
      _pathIdsInitializedForAdditionalPaths = false;
    }
  }

  /** Record state at beginning of round prior to pulling from neighbors. */
  public void startOfInnerRound() {
    // Take a snapshot of current RIBs so we know to to send to new add-path sessions.
    _anySessionHasAdditionalPaths = computeAnySessionHasAdditionalPaths();
    if (_anySessionHasAdditionalPaths) {
      _bgpv4Prev = _bgpv4Rib.getRoutes();
      _ebgpv4Prev = _ebgpv4Rib.getRoutes();
    } else {
      _bgpv4Prev = ImmutableSet.of();
      _ebgpv4Prev = ImmutableSet.of();
    }
    // Take a snapshot of best-paths from current RIBs so we know what to send to new non-add-path
    // sessions, and also so we can tell what ADDs can be sent to neighbors: those that correspond
    // to current valid best paths.
    _bgpv4PrevBestPath = _bgpv4Rib.getBestPathRoutes();
    _ebgpv4PrevBestPath = _ebgpv4Rib.getBestPathRoutes();
  }

  /**
   * Update the current BGP track method states with their values from the provider.
   *
   * <p>If track states have changed, also updates previous main RIB pointer for vendors that do not
   * export from BGP RIB. This is done so that main RIB routes can be re-evaluated given the track
   * state changes. Since the updated fields may be used prior to this node's own execution
   * schedule, this method must be called prior to any new main RIB updates for this iteration.
   */
  void updateWatchedTrackStates(TrackMethodEvaluatorProvider trackMethodEvaluatorProvider) {
    // Record the previous track states so we can tell if any track state changed
    _successfulWatchedTracksPrev = _successfulWatchedTracks;
    _successfulWatchedTracks = computeSuccessfulWatchedTracks(trackMethodEvaluatorProvider);
    _successfulWatchedTracksChanged =
        !_successfulWatchedTracks.equals(_successfulWatchedTracksPrev);
    // A leak's import policy may read a watched track, and leaks are otherwise driven only by the
    // source VRF's deltas, so a route rejected while a track failed would never be offered again.
    _leakReevaluationPending |= _successfulWatchedTracksChanged;
    if (_successfulWatchedTracksChanged && !_exportFromBgpRib) {
      // Sanity check that we are calling this method prior to its own execution schedule in the
      // iteration, and prior to any other node's execution schedule that touches this node.
      assert _bgpv4DeltaBuilder.isEmpty();
      assert _ebgpv4DeltaBuilder.isEmpty();
      assert _bgpv4DeltaBestPathBuilder.isEmpty();
      assert _ebgpv4DeltaBestPathBuilder.isEmpty();
      if (_mainRibPrev.isEmpty()) {
        // Save previous main RIB routes if they were not already saved during topology update.
        _mainRibPrev = _mainRib.getRoutes();
      }
    }
  }

  private @Nonnull Set<String> computeSuccessfulWatchedTracks(
      TrackMethodEvaluatorProvider trackMethodEvaluatorProvider) {
    TrackMethodEvaluator evaluator = trackMethodEvaluatorProvider.forConfiguration(_c);
    return _process.getTracks().stream()
        .filter(trackName -> evaluator.visit(TrackMethods.reference(trackName)))
        .collect(ImmutableSet.toImmutableSet());
  }

  /**
   * Determine what to advertise to neighbors based on previous and current state, and update
   * previous to curruent.
   */
  public void endOfInnerRound() {
    // Take a snapshot of this round's deltas to [additionally] send to add-path sessions.
    _bgpv4DeltaPrev = _bgpv4DeltaBuilder.build();
    // And of what other VRFs leaking from this one read.
    if (_isBgpLeakSource) {
      _routesToLeakPrev = withoutImported(_bgpv4DeltaPrev);
      _allPathsToLeakPrev = RibDelta.of(withoutImported(_bgpv4Rib.takeAllPathsDelta()));
    }
    _ebgpv4DeltaPrev = _ebgpv4DeltaBuilder.build();
    _evpnType3DeltaPrev = _evpnType3DeltaBuilder.build();
    _evpnType5DeltaPrev = _evpnType5DeltaBuilder.build();
    if (_anySessionHasAdditionalPaths) {
      preallocatePathIds(
          _bgpv4DeltaPrev.stream()
              .filter(advertisement -> !advertisement.isWithdrawn())
              .map(RouteAdvertisement::getRoute),
          _pathIdGenerators,
          _routesToPathIds);
    }
    // Take a snapshot of this round's best path deltas to send to non-add-path sessions.
    _bgpv4DeltaPrevBestPath = _bgpv4DeltaBestPathBuilder.build();
    _ebgpv4DeltaPrevBestPath = _ebgpv4DeltaBestPathBuilder.build();

    // Delete all the internal state for this round that is no longer needed
    _bgpv4DeltaBuilder = RibDelta.builder();
    _ebgpv4DeltaBuilder = RibDelta.builder();
    _bgpv4DeltaBestPathBuilder = RibDelta.builder();
    _ebgpv4DeltaBestPathBuilder = RibDelta.builder();
    _evpnType3DeltaBuilder = RibDelta.builder();
    _evpnType5DeltaBuilder = RibDelta.builder();
  }

  /** The actions of {@code delta} on routes this VRF did not import from other VRFs. */
  private @Nonnull List<RouteAdvertisement<Bgpv4Route>> withoutImported(
      RibDelta<Bgpv4Route> delta) {
    return delta.stream()
        .filter(r -> !_importedFromOtherVrfs.contains(r.getRoute()))
        .collect(ImmutableList.toImmutableList());
  }

  /**
   * Return the stream of all {@link BgpPeerConfig peer configurations} that are part of this
   * process
   */
  private static Stream<BgpPeerConfig> getAllPeerConfigs(BgpProcess process) {
    return Streams.concat(
        process.getActiveNeighbors().values().stream(),
        process.getPassiveNeighbors().values().stream(),
        process.getInterfaceNeighbors().values().stream());
  }

  static BgpSessionProperties getBgpSessionProperties(BgpTopology bgpTopology, EdgeId edge) {
    // BGP topology edge guaranteed to exist since the session is established
    Optional<BgpSessionProperties> session =
        bgpTopology.getGraph().edgeValue(edge.tail(), edge.head());
    return session.orElseThrow(
        () -> new IllegalArgumentException(String.format("No BGP edge %s in BGP topology", edge)));
  }

  public @Nonnull Ip getRouterId() {
    return _process.getRouterId();
  }

  /** Return all type 3 EVPN routes */
  public Set<EvpnType3Route> getEvpnType3Routes() {
    return _evpnType3Rib.getRoutes();
  }

  /**
   * Message passing method between BGP processes. Take a collection of EVPN type 3 {@link
   * RouteAdvertisement}s and puts them onto a local queue corresponding to the session between
   * given neighbors.
   */
  private void enqueueEvpnType3Routes(
      @Nonnull EdgeId edgeId, @Nonnull Stream<RouteAdvertisement<EvpnType3Route>> routes) {
    Queue<RouteAdvertisement<EvpnType3Route>> q = _evpnType3IncomingRoutes.get(edgeId);
    assert q != null; // Invariant of the session being up
    routes.forEach(q::add);
  }

  /**
   * Message passing method between BGP processes. Takes a collection of EVPN type 5 {@link
   * RouteAdvertisement}s and puts them onto a local queue corresponding to the session between
   * given neighbors.
   */
  private void enqueueEvpnType5Routes(
      @Nonnull EdgeId edgeId, @Nonnull Stream<RouteAdvertisement<EvpnType5Route>> routes) {
    Queue<RouteAdvertisement<EvpnType5Route>> q = _evpnType5IncomingRoutes.get(edgeId);
    assert q != null; // Invariant of the session being up
    routes.forEach(q::add);
  }

  /** Return a BGP routing process for a given {@link BgpPeerConfigId} */
  private static @Nonnull BgpRoutingProcess getNeighborBgpProcess(
      BgpPeerConfigId id, Map<String, Node> allNodes) {
    BgpRoutingProcess proc =
        allNodes
            .get(id.getHostname())
            .getVirtualRouterOrThrow(id.getVrfName())
            .getBgpRoutingProcess();
    assert proc != null; // Otherwise our computation is really wrong
    return proc;
  }

  /** Return a BGP routing process for a sibling VRF on our node */
  private @Nonnull BgpRoutingProcess getVrfProcess(String vrf, Map<String, Node> allNodes) {
    BgpRoutingProcess proc =
        allNodes.get(_hostname).getVirtualRouterOrThrow(vrf).getBgpRoutingProcess();
    assert proc != null;
    return proc;
  }

  /** Notifies the process an aggregate has been removed */
  void removeAggregate(AbstractRoute route) {
    // TODO: this is probably busted because it doesn't check e/iBGP ribs.
    BgpRib.MultipathRibDelta<Bgpv4Route> removeDelta = _bgpAggDeps.deleteRoute(route, _bgpv4Rib);
    _bgpv4DeltaBuilder.from(removeDelta.getMultipathDelta());
    _bgpv4DeltaBestPathBuilder.from(removeDelta.getBestPathDelta());
  }

  /**
   * Return a stream of route advertisements we can leak to other VRFs. This includes
   * locally-generated and received routes.
   */
  Stream<RouteAdvertisement<Bgpv4Route>> getRoutesToLeak() {
    return _routesToLeakPrev.stream();
  }

  /** As {@link #getRoutesToLeak}, but including paths this VRF does not select. */
  Stream<RouteAdvertisement<Bgpv4Route>> getAllPathsToLeak() {
    return _allPathsToLeakPrev.stream();
  }

  /** Return a stream of EVPN route advertisements to leak to other VRFs. */
  Stream<RouteAdvertisement<EvpnType5Route>> getEvpnRoutesToLeak() {
    return _evpnType5DeltaPrev.stream();
  }

  /**
   * Return a set of all bgpv4 routes. Excludes locally-generated (redistributed) routes for now.
   */
  public @Nonnull Set<Bgpv4Route> getV4Routes() {
    return _bgpv4Rib.getRoutes();
  }

  /** Return a set of all bgpv4 backup routes */
  public @Nonnull Set<Bgpv4Route> getV4BackupRoutes() {
    return _bgpv4Rib.getBackupRoutes();
  }

  /** Return a set of all multipath-best evpn routes. */
  public @Nonnull Set<EvpnRoute<?, ?>> getEvpnRoutes() {
    return ImmutableSet.<EvpnRoute<?, ?>>builder()
        .addAll(_evpnType3Rib.getRoutes())
        .addAll(_evpnType5Rib.getRoutes())
        .build();
  }

  /** Return a set of all evpn backup routes. */
  public @Nonnull Set<EvpnRoute<?, ?>> getEvpnBackupRoutes() {
    return ImmutableSet.<EvpnRoute<?, ?>>builder()
        .addAll(_evpnType3Rib.getTypedBackupRoutes())
        .addAll(_evpnType5Rib.getTypedBackupRoutes())
        .build();
  }

  /** Return the number of bgpv4 bestpath routes. */
  public int getNumBgpv4BestPaths() {
    return _bgpv4Rib.getNumBestPathRoutes();
  }

  @VisibleForTesting
  @Nonnull
  Builder<Bgpv4Route> getBgpv4DeltaBuilder() {
    return _bgpv4DeltaBuilder;
  }

  /** Container for eBGP+iBGP RIB deltas */
  private static final class BgpDelta<R extends BgpRoute<?, ?>> {

    private static final BgpDelta<?> EMPTY = new BgpDelta<>(RibDelta.empty(), RibDelta.empty());
    private final @Nonnull RibDelta<R> _ebgpDelta;
    private final @Nonnull RibDelta<R> _ibgpDelta;

    private BgpDelta(@Nonnull RibDelta<R> ebgpDelta, @Nonnull RibDelta<R> ibgpDelta) {
      _ebgpDelta = ebgpDelta;
      _ibgpDelta = ibgpDelta;
    }

    public @Nonnull RibDelta<R> getEbgpDelta() {
      return _ebgpDelta;
    }

    public @Nonnull RibDelta<R> getIbgpDelta() {
      return _ibgpDelta;
    }

    public boolean isEmpty() {
      return _ebgpDelta.isEmpty() && _ibgpDelta.isEmpty();
    }

    private BgpDelta<R> union(BgpDelta<R> other) {
      return new BgpDelta<>(
          RibDelta.<R>builder().from(_ebgpDelta).from(other._ebgpDelta).build(),
          RibDelta.<R>builder().from(_ibgpDelta).from(other._ibgpDelta).build());
    }

    @SuppressWarnings("unchecked") // fully variant, will never store any Ts
    public static @Nonnull <B extends BgpRoute.Builder<B, R>, R extends BgpRoute<B, R>>
        BgpDelta<R> empty() {
      return (BgpDelta<R>) EMPTY;
    }
  }

  /**
   * Container for a pair for {@link BgpDelta deltas}: one delta for re-advertisement to neighbors,
   * another for merging into local RIBs.
   */
  private static final class DeltaPair<R extends BgpRoute<?, ?>> {
    private static final DeltaPair<?> EMPTY =
        new DeltaPair<Bgpv4Route>(BgpDelta.empty(), BgpDelta.empty());
    private final @Nonnull BgpDelta<R> _toAdvertise;
    private final @Nonnull BgpDelta<R> _toMerge;

    private DeltaPair(BgpDelta<R> toAdvertise, BgpDelta<R> toMerge) {
      _toAdvertise = toAdvertise;
      _toMerge = toMerge;
    }

    /** Returns all advertisements in {@link #_toAdvertise} in a single {@link RibDelta} */
    private @Nonnull RibDelta<R> getAllToAdvertise() {
      return RibDelta.<R>builder()
          .from(_toAdvertise.getEbgpDelta())
          .from(_toAdvertise.getIbgpDelta())
          .build();
    }

    private @Nonnull DeltaPair<R> union(DeltaPair<R> other) {
      return new DeltaPair<>(
          _toAdvertise.union(other._toAdvertise), _toMerge.union(other._toMerge));
    }

    @SuppressWarnings("unchecked") // fully variant, will never store any Ts
    private static @Nonnull <B extends BgpRoute.Builder<B, R>, R extends BgpRoute<B, R>>
        DeltaPair<R> empty() {
      return (DeltaPair<R>) EMPTY;
    }
  }

  /** Type of BGP RIB. Solely for use in {@link BgpRoutingProcess#getRib} */
  private enum RibType {
    /** For eBGP routes only */
    EBGP,
    /** For iBGP routes only */
    IBGP,
    /** Combined RIB, for both eBGP and iBGP routes */
    COMBINED
  }

  /** Return a RIB based on route type and {@link RibType} */
  @SuppressWarnings("unchecked")
  private <B extends BgpRoute.Builder<B, R>, R extends EvpnRoute<B, R>, T extends EvpnMasterRib<R>>
      T getRib(Class<R> clazz, RibType type) {
    if (clazz.equals(EvpnType3Route.class)) {
      return switch (type) {
        case EBGP -> (T) _ebgpType3EvpnRib;
        case IBGP -> (T) _ibgpType3EvpnRib;
        case COMBINED -> (T) _evpnType3Rib;
      };
    } else if (clazz.equals(EvpnType5Route.class)) {
      return switch (type) {
        case EBGP -> (T) _ebgpType5EvpnRib;
        case IBGP -> (T) _ibgpType5EvpnRib;
        case COMBINED -> (T) _evpnType5Rib;
      };
    } else {
      throw new IllegalArgumentException("Unsupported BGP route type: " + clazz.getCanonicalName());
    }
  }
}
