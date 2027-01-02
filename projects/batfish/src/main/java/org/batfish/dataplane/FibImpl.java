package org.batfish.dataplane;

import static com.google.common.base.Preconditions.checkState;
import static org.batfish.datamodel.Names.generatedTenantVniInterfaceName;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Suppliers;
import com.google.common.collect.ImmutableCollection;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSet.Builder;
import java.io.IOException;
import java.io.Serial;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.BatfishException;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AbstractRouteDecorator;
import org.batfish.datamodel.Fib;
import org.batfish.datamodel.FibAction;
import org.batfish.datamodel.FibEntry;
import org.batfish.datamodel.FibForward;
import org.batfish.datamodel.FibNextVrf;
import org.batfish.datamodel.FibNullRoute;
import org.batfish.datamodel.GenericRib;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.IpWildcardSetIpSpace;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.PrefixTrieMultiMap;
import org.batfish.datamodel.ResolutionRestriction;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.StaticRoute;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopInterface;
import org.batfish.datamodel.route.nh.NextHopIp;
import org.batfish.datamodel.route.nh.NextHopVisitor;
import org.batfish.datamodel.route.nh.NextHopVrf;
import org.batfish.datamodel.route.nh.NextHopVtep;

@ParametersAreNonnullByDefault
public final class FibImpl implements Fib {

  /** Helps perform recursive route resolution and maintain the route chain */
  private static final class ResolutionTreeNode {
    private final @Nonnull AbstractRoute _route;
    private final @Nullable Ip _finalNextHopIp;

    private final @Nonnull List<ResolutionTreeNode> _children;
    private boolean _unresolvable;

    /** Use static factories for sanity */
    private ResolutionTreeNode(
        AbstractRoute route, @Nullable Ip finalNextHopIp, List<ResolutionTreeNode> children) {
      _route = route;
      _children = children;
      _finalNextHopIp = finalNextHopIp;
    }

    static ResolutionTreeNode withParent(
        AbstractRoute route, ResolutionTreeNode parent, @Nullable Ip finalNextHopIp) {
      ResolutionTreeNode child = new ResolutionTreeNode(route, finalNextHopIp, new LinkedList<>());
      parent.addChild(child);
      return child;
    }

    static ResolutionTreeNode root(@Nonnull AbstractRoute route) {
      return new ResolutionTreeNode(route, null, new LinkedList<>());
    }

    public @Nonnull AbstractRoute getRoute() {
      return _route;
    }

    public @Nullable Ip getFinalNextHopIp() {
      return _finalNextHopIp;
    }

    public @Nonnull List<ResolutionTreeNode> getChildren() {
      return _children;
    }

    private void addChild(ResolutionTreeNode child) {
      _children.add(child);
    }

    public void markUnresolvable() {
      _unresolvable = true;
    }

    public boolean getUnresolvable() {
      return _unresolvable;
    }
  }

  private static final int MAX_DEPTH = 10;

  /** This trie is the source of truth for all resolved FIB routes */
  private final @Nonnull PrefixTrieMultiMap<FibEntry> _root;

  private transient Supplier<Set<FibEntry>> _entries;

  /**
   * Matching IPs for the forwarding prefixes that have a more specific forwarding prefix beneath
   * them. See {@link #matchingIps}.
   */
  private transient Supplier<Map<Prefix, IpSpace>> _nonTrivialMatchingIps;

  public <R extends AbstractRouteDecorator> FibImpl(
      GenericRib<R> rib, ResolutionRestriction<R> restriction) {
    this(rib, restriction, r -> true);
  }

  /**
   * @param fibExportFilter additional predicate applied to routes before FIB installation. Routes
   *     for which this returns {@code false} are excluded from the FIB (equivalent to {@code
   *     nonForwarding}).
   */
  public <R extends AbstractRouteDecorator> FibImpl(
      GenericRib<R> rib,
      ResolutionRestriction<R> restriction,
      Predicate<AbstractRoute> fibExportFilter) {
    _root = new PrefixTrieMultiMap<>();
    Map<ResolutionKey, ResolvedNextHop> resolvedNextHops = new HashMap<>();
    /* Insert each network's entries in one call. Inserting into a network that already has
     * entries rebuilds its set, so going route by route would make a k-way ECMP network cost
     * O(k^2). RIBs return a network's routes together, so consecutive routes with the same
     * network are collected first. If a network's routes are not consecutive, it is inserted more
     * than once, which is still correct.
     */
    // Visited rather than read from rib.getRoutes(), which a RIB memoizes: the set would stay
    // behind as a second copy of the RIB's routes.
    PendingNetwork pending = new PendingNetwork();
    rib.forEachRoute(r -> {
      AbstractRoute route = r.getAbstractRoute();
      if (route.getNonForwarding() || !fibExportFilter.test(route)) {
        return;
      }
      Set<FibEntry> resolved = resolveRoute(rib, route, restriction, resolvedNextHops);
      if (route.getNetwork().equals(pending._network)) {
        if (pending._moreEntries == null) {
          pending._moreEntries = ImmutableSet.<FibEntry>builder().addAll(pending._entries);
        }
        pending._moreEntries.addAll(resolved);
        return;
      }
      insertEntries(pending._network, pending._entries, pending._moreEntries);
      pending._network = route.getNetwork();
      pending._entries = resolved;
      pending._moreEntries = null;
    });
    insertEntries(pending._network, pending._entries, pending._moreEntries);
    _root.trimToSize();
    initSuppliers();
  }

  /** The network whose entries the constructor is collecting, and those entries so far. */
  private static final class PendingNetwork {
    private @Nullable Prefix _network;
    private @Nullable Set<FibEntry> _entries;
    private @Nullable Builder<FibEntry> _moreEntries;
  }

  /**
   * Inserts the entries collected for {@code network}: {@code entries} from its first route, plus
   * {@code moreEntries} if it had more than one. Does nothing if {@code network} is null.
   */
  private void insertEntries(
      @Nullable Prefix network,
      @Nullable Set<FibEntry> entries,
      @Nullable Builder<FibEntry> moreEntries) {
    if (network == null) {
      return;
    }
    _root.putAll(network, moreEntries == null ? entries : moreEntries.build());
  }

  /**
   * What the resolution of a next hop IP depends on besides the RIB: the IP, and how the top-level
   * route's protocol restricts which routes may resolve it (see the filter in {@link
   * #buildResolutionTree}).
   */
  private record ResolutionKey(Ip nextHopIp, boolean isStatic, boolean recursive) {
    static ResolutionKey of(AbstractRoute route, NextHopIp nextHop) {
      boolean isStatic = route.getProtocol() == RoutingProtocol.STATIC;
      return new ResolutionKey(
          nextHop.getIp(), isStatic, isStatic && ((StaticRoute) route).getRecursive());
    }
  }

  /**
   * The outcome of resolving a next hop IP, shared by every route with the same {@link
   * ResolutionKey}: the actions it resolves to, and the networks of the routes traversed, since a
   * top-level route with one of those networks would have been declared a loop instead.
   */
  private record ResolvedNextHop(
      ImmutableList<FibAction> actions, ImmutableSet<Prefix> traversedNetworks, boolean reusable) {
    boolean appliesTo(AbstractRoute route) {
      return reusable && !traversedNetworks.contains(route.getNetwork());
    }
  }

  /**
   * Resolves {@code route}, reusing the resolution of its next hop IP from an earlier route with
   * the same {@link ResolutionKey} when that is exact. A VRF typically has orders of magnitude
   * fewer distinct next hops than routes, so nearly every route is a hit.
   */
  private <R extends AbstractRouteDecorator> Set<FibEntry> resolveRoute(
      GenericRib<R> rib,
      AbstractRoute route,
      ResolutionRestriction<R> restriction,
      Map<ResolutionKey, ResolvedNextHop> resolvedNextHops) {
    if (!(route.getNextHop() instanceof NextHopIp nextHopIp)) {
      return resolveRoute(rib, route, restriction);
    }
    ResolutionKey key = ResolutionKey.of(route, nextHopIp);
    ResolvedNextHop resolved = resolvedNextHops.get(key);
    if (resolved != null && resolved.appliesTo(route)) {
      ImmutableList<AbstractRoute> steps = ImmutableList.of(route);
      if (resolved.actions().size() == 1) {
        return ImmutableSet.of(new FibEntry(resolved.actions().get(0), steps));
      }
      Builder<FibEntry> entries = ImmutableSet.builderWithExpectedSize(resolved.actions().size());
      for (FibAction action : resolved.actions()) {
        entries.add(new FibEntry(action, steps));
      }
      return entries.build();
    }
    ResolutionTrace trace = new ResolutionTrace();
    Set<FibEntry> entries = resolveRoute(rib, route, restriction, trace);
    if (resolved == null) {
      trace._visitedNetworks.remove(route.getNetwork());
      resolvedNextHops.put(
          key,
          new ResolvedNextHop(
              entries.stream().map(FibEntry::getAction).collect(ImmutableList.toImmutableList()),
              ImmutableSet.copyOf(trace._visitedNetworks),
              !trace._loopDeclared));
    }
    return entries;
  }

  /** What a resolution visited, to decide whether other routes may share its result. */
  private static final class ResolutionTrace {
    private final Set<Prefix> _visitedNetworks = new HashSet<>();
    private boolean _loopDeclared;
  }

  private void initSuppliers() {
    _entries = Suppliers.memoize(this::computeEntries);
    _nonTrivialMatchingIps = Suppliers.memoize(this::computeNonTrivialMatchingIps);
  }

  private Set<FibEntry> computeEntries() {
    return _root.getAllElements();
  }

  @Override
  public @Nonnull Set<FibEntry> allEntries() {
    return _entries.get();
  }

  @Override
  public void forEachEntry(Consumer<FibEntry> consumer) {
    _root.forEachElement(consumer);
  }

  @Override
  public int numEntries() {
    return _root.getNumElements();
  }

  /**
   * Attempt to resolve a RIB route down to an interface route.
   *
   * @param rib {@link GenericRib} for which to do the resolution.
   * @param route {@link AbstractRoute} with a next hop IP to be resolved.
   * @param restriction A restriction on which routes may be used to recursively resolve next-hop
   *     IPs
   * @return A map (interface name -&gt; last hop IP -&gt; last taken route) for
   * @throws BatfishException if resolution depth is exceeded (high likelihood of a routing loop) OR
   *     an invalid route in the RIB has been encountered.
   */
  @VisibleForTesting
  <R extends AbstractRouteDecorator> Set<FibEntry> resolveRoute(
      GenericRib<R> rib, AbstractRoute route, ResolutionRestriction<R> restriction) {
    return resolveRoute(rib, route, restriction, new ResolutionTrace());
  }

  private <R extends AbstractRouteDecorator> Set<FibEntry> resolveRoute(
      GenericRib<R> rib,
      AbstractRoute route,
      ResolutionRestriction<R> restriction,
      ResolutionTrace trace) {
    ResolutionTreeNode resolutionRoot = ResolutionTreeNode.root(route);
    buildResolutionTree(rib, route, null, new HashSet<>(), 0, resolutionRoot, restriction, trace);
    Builder<FibEntry> collector = ImmutableSet.builder();
    collectEntries(resolutionRoot, new ArrayList<>(), collector);
    return collector.build();
  }

  private void collectEntries(
      ResolutionTreeNode node,
      List<AbstractRoute> stack,
      ImmutableCollection.Builder<FibEntry> entriesBuilder) {
    AbstractRoute route = node.getRoute();
    assert !route.getNonForwarding();
    if (node.getChildren().isEmpty()) {
      FibAction fibAction =
          new NextHopVisitor<FibAction>() {

            @Override
            public FibAction visitNextHopIp(NextHopIp nextHopIp) {
              checkState(
                  node.getUnresolvable(),
                  "FIB resolution failed to reach a terminal route for NHIP route not marked"
                      + " unresolvable: %s",
                  route);
              return FibNullRoute.INSTANCE;
            }

            @Override
            public FibAction visitNextHopInterface(NextHopInterface nextHopInterface) {
              return FibForward.of(node.getFinalNextHopIp(), nextHopInterface.getInterfaceName());
            }

            @Override
            public FibAction visitNextHopDiscard(NextHopDiscard nextHopDiscard) {
              return FibNullRoute.INSTANCE;
            }

            @Override
            public FibAction visitNextHopVrf(NextHopVrf nextHopVrf) {
              return FibNextVrf.of(nextHopVrf.getVrfName());
            }

            @Override
            public FibAction visitNextHopVtep(NextHopVtep nextHopVtep) {
              // Forward out the VXLAN "interface", which will send to the correct remote node by
              // "ARPing" for the VTEP IP.
              String forwardingIface = generatedTenantVniInterfaceName(nextHopVtep.getVni());
              return FibForward.of(nextHopVtep.getVtepIp(), forwardingIface);
            }
          }.visit(route.getNextHop());
      entriesBuilder.add(new FibEntry(fibAction, stack));
      return;
    }
    stack.add(route);
    for (ResolutionTreeNode child : node.getChildren()) {
      collectEntries(child, stack, entriesBuilder);
    }
    stack.remove(stack.size() - 1);
  }

  /**
   * Tail-recursive method to build a route resolution tree. Each top-level route is mapped to a
   * number of leaf {@link ResolutionTreeNode}. Only leaf nodes of {@link NextHopInterface} routes
   * may contain non-null {@link ResolutionTreeNode#_finalNextHopIp}. Each {@link NextHopIp} route
   * node must have one or more children, or be an unresolvable leaf node.
   */
  private <R extends AbstractRouteDecorator> void buildResolutionTree(
      GenericRib<R> rib,
      AbstractRoute route,
      @Nullable Ip mostRecentNextHopIp,
      Set<Prefix> seenNetworks,
      int depth,
      ResolutionTreeNode treeNode,
      ResolutionRestriction<R> restriction,
      ResolutionTrace trace) {
    assert !route.getNonForwarding();
    Prefix network = route.getNetwork();
    checkState(!seenNetworks.contains(network), "Unexpected resolution loop resolving %s", route);
    trace._visitedNetworks.add(network);
    Set<Prefix> newSeenNetworks = new HashSet<>(seenNetworks);
    newSeenNetworks.add(network);
    if (depth > MAX_DEPTH) {
      // TODO: Declare this a loop using some warning mechanism
      // https://github.com/batfish/batfish/issues/1469
      return;
    }

    new NextHopVisitor<Void>() {

      @Override
      public Void visitNextHopIp(NextHopIp nextHopIp) {
        Set<R> lpmRoutes =
            rib.longestPrefixMatch(
                nextHopIp.getIp(),
                r -> {
                  if (route.getProtocol() == RoutingProtocol.STATIC) {
                    // TODO: factor out common code with
                    // StaticRouteHelper.shouldActivateNextHopIpRoute
                    if (r.getAbstractRoute().getProtocol() == RoutingProtocol.CONNECTED) {
                      // All static routes can be activated by a connected route.
                      return true;
                    }
                    if (!((StaticRoute) route).getRecursive()) {
                      // Non-recursive static routes cannot be activated by non-connected
                      // routes.
                      return false;
                    }
                  }
                  // Recursive routes must pass restriction if present.
                  return restriction.test(r);
                });

        if (lpmRoutes.isEmpty()
            || newSeenNetworks.contains(lpmRoutes.iterator().next().getNetwork())) {
          if (!lpmRoutes.isEmpty()) {
            // Declared a loop against a route on the path, so this outcome is specific to it.
            trace._loopDeclared = true;
          }
          // The next hop IP does not resolve or resolves in a loop, so this route becomes a
          // discard entry. Note that such entries may only exist on some vendors (e.g. IOS), and
          // will only survive in the final FIB if they do not cause an oscillation during data
          // plane computation. On other vendors, the main RIB does not activate such routes, so we
          // will not encounter them here.
          ResolutionTreeNode.withParent(route, treeNode, null).markUnresolvable();
          return null;
        }
        // We have at least one longest-prefix match, and have not looped yet.
        for (R nextHopLongestPrefixMatchRoute : lpmRoutes) {
          AbstractRoute genericRoute = nextHopLongestPrefixMatchRoute.getAbstractRoute();
          buildResolutionTree(
              rib,
              genericRoute,
              nextHopIp.getIp(),
              newSeenNetworks,
              depth + 1,
              ResolutionTreeNode.withParent(genericRoute, treeNode, null),
              restriction,
              trace);
        }
        return null;
      }

      @Override
      public Void visitNextHopInterface(NextHopInterface nextHopInterface) {
        Ip nhintIp = nextHopInterface.getIp();
        Ip finalNextHopIp = nhintIp != null ? nhintIp : mostRecentNextHopIp;
        ResolutionTreeNode.withParent(route, treeNode, finalNextHopIp);
        return null;
      }

      @Override
      public Void visitNextHopDiscard(NextHopDiscard nextHopDiscard) {
        ResolutionTreeNode.withParent(route, treeNode, null);
        return null;
      }

      @Override
      public Void visitNextHopVrf(NextHopVrf nextHopVrf) {
        ResolutionTreeNode.withParent(route, treeNode, null);
        return null;
      }

      @Override
      public Void visitNextHopVtep(NextHopVtep nextHopVtep) {
        ResolutionTreeNode.withParent(route, treeNode, null);
        return null;
      }
    }.visit(route.getNextHop());
  }

  @Override
  public @Nonnull Set<FibEntry> get(Ip ip) {
    return _root.longestPrefixMatch(ip);
  }

  @Override
  public @Nonnull IpSpace matchingIps(Prefix prefix) {
    assert !_root.get(prefix).isEmpty() : prefix + " is not a forwarding prefix in this FIB";
    IpSpace nonTrivial = _nonTrivialMatchingIps.get().get(prefix);
    // With nothing more specific beneath it, a prefix is the longest match for exactly the IPs it
    // contains, so the answer is recoverable from the key and is not stored.
    return nonTrivial != null ? nonTrivial : prefix.toIpSpace();
  }

  private @Nonnull Map<Prefix, IpSpace> computeNonTrivialMatchingIps() {
    ImmutableMap.Builder<Prefix, IpSpace> builder = ImmutableMap.builder();

    /* A forwarding prefix P is the longest match for the IPs in P, except those in the next-longer
     * forwarding prefixes inside P. Only the nearest ones matter: anything deeper is already
     * inside one of them. This finds those exclusions for every P in one pass:
     *
     * - Entries are visited in post-order, so P comes after every forwarding prefix inside it.
     * - "unclaimed" is a stack of the prefixes visited so far that no shorter prefix has excluded
     *   yet.
     * - When P is visited, the unclaimed prefixes inside P are exactly its next-longer ones. They
     *   are the top of the stack: everything pushed since the walk entered P's subtree is inside
     *   P, and everything pushed before is outside it.
     * - P pops them as its exclusions, then pushes itself, for a shorter prefix to exclude later.
     *
     * Each prefix is pushed once and popped at most once, so this is linear in the number of
     * forwarding prefixes.
     */
    List<Prefix> unclaimed = new ArrayList<>();
    List<IpWildcard> unclaimedWildcards = new ArrayList<>();
    _root.traverseEntries((prefix, elems) -> {
      // Find where the run of unclaimed prefixes inside this one starts, by walking down from the
      // top of the stack until reaching one outside it. Every prefix the walk passes is popped
      // below, so the walks cost O(1) per prefix overall.
      int first = unclaimed.size();
      while (first > 0 && prefix.containsPrefix(unclaimed.get(first - 1))) {
        first--;
      }
      IpWildcard wc = IpWildcard.create(prefix);
      // Only prefixes with something inside them are stored. Any other prefix matches exactly the
      // IPs it contains, which matchingIps recovers from the prefix itself.
      if (first < unclaimed.size()) {
        List<IpWildcard> beneath = unclaimedWildcards.subList(first, unclaimed.size());
        builder.put(
            prefix, IpWildcardSetIpSpace.create(ImmutableSet.copyOf(beneath), ImmutableSet.of(wc)));
        beneath.clear();
        unclaimed.subList(first, unclaimed.size()).clear();
      }
      unclaimed.add(prefix);
      unclaimedWildcards.add(wc);
    });

    return builder.build();
  }

  @Serial
  private void readObject(java.io.ObjectInputStream stream)
      throws IOException, ClassNotFoundException {
    stream.defaultReadObject();
    initSuppliers();
  }
}
