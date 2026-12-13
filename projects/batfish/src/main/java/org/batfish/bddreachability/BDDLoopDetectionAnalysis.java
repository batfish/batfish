package org.batfish.bddreachability;

import static org.batfish.bddreachability.BDDReachabilityUtils.backwardFixpoint;
import static org.batfish.bddreachability.BDDReachabilityUtils.forwardFixpoint;
import static org.batfish.bddreachability.BDDReachabilityUtils.toIngressLocation;
import static org.batfish.common.util.CollectionUtil.toImmutableMap;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableTable;
import com.google.common.collect.Table;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.sf.javabdd.BDD;
import net.sf.javabdd.BDDFactory;
import org.batfish.bddreachability.transition.Transition;
import org.batfish.common.bdd.BDDPacket;
import org.batfish.symbolic.IngressLocation;
import org.batfish.symbolic.state.StateExpr;

/** A reachability analysis that detects loops. */
public class BDDLoopDetectionAnalysis {
  private final BDDPacket _bddPacket;
  private final Table<StateExpr, StateExpr, Transition> _forwardEdgeTable;
  private final Map<StateExpr, BDD> _ingressLocationStateBDDs;

  /**
   * Constructs a {@link BDDLoopDetectionAnalysis} that searches for loops reachable from the sets
   * of flows per ingress location state specified in {@code ingressLocationStateBDDs}.
   */
  public BDDLoopDetectionAnalysis(
      BDDPacket bddPacket,
      Table<StateExpr, StateExpr, Transition> forwardEdgeTable,
      Map<StateExpr, BDD> ingressLocationStateBDDs) {
    _bddPacket = bddPacket;
    _ingressLocationStateBDDs = ImmutableMap.copyOf(ingressLocationStateBDDs);
    _forwardEdgeTable = ImmutableTable.copyOf(forwardEdgeTable);
  }

  /**
   * Constructs a {@link BDDLoopDetectionAnalysis} that searches for loops reachable from the
   * specified {@code ingressLocationStates}.
   */
  public BDDLoopDetectionAnalysis(
      BDDPacket bddPacket, Stream<Edge> edges, Set<StateExpr> ingressLocationStates) {
    this(
        bddPacket,
        BDDReachabilityUtils.computeForwardEdgeTable(getLoopEdges(edges, ingressLocationStates)),
        buildIngressLocationStateBDDs(ingressLocationStates, bddPacket.getFactory().one()));
  }

  private static Collection<Edge> getLoopEdges(
      Stream<Edge> inEdges, Set<StateExpr> ingressLocationStates) {
    List<Edge> edges = inEdges.collect(Collectors.toList());
    return BDDReachabilityGraphOptimizer.optimize(edges, ingressLocationStates, true);
  }

  /**
   * Build a mapping from each input ingress location {@link StateExpr} to the input {@link BDD}.
   */
  private static Map<StateExpr, BDD> buildIngressLocationStateBDDs(
      Set<StateExpr> ingressLocationStates, BDD bdd) {
    return ingressLocationStates.stream()
        .collect(ImmutableMap.toImmutableMap(Function.identity(), k -> bdd));
  }

  public Map<IngressLocation, BDD> detectLoops() {
    return detectLoopsStateExpr().entrySet().stream()
        .collect(
            ImmutableMap.toImmutableMap(
                entry -> toIngressLocation(entry.getKey()), Entry::getValue));
  }

  /*
   * Detect infinite routing loops in the network.
   */
  public Map<StateExpr, BDD> detectLoopsStateExpr() {
    BDDFactory factory = _bddPacket.getFactory();
    long before = factory.numOutstandingBDDs();

    /*
     * Run enough rounds to exceed the max TTL (255). It takes at most 6 iterations to go between
     * hops:
     * PreInInterface -> PostInInterface -> PostInVrf -> PreOutVrf -> PreOutEdge ->
     * PreOutEdgePostNat -> PreInInterface
     *
     * Since we don't model TTL, all packets on loops will loop forever. But most paths will stop
     * long before numRounds. What's left will be a few candidate location/headerspace pairs that
     * may be on loops. In practice this is most likely way more iterations than necessary.
     */
    int numRounds = 256 * 6;
    Map<StateExpr, BDD> reachableInNRounds = reachableInNRounds(numRounds);

    /*
     * Identify which of the candidates are actually on loops. First add everything reachable from
     * them: the flows reachable in exactly numRounds rounds need not be closed under steps (on a
     * cycle of two states, each has the flows every other round). The fixpoint replaces the map's
     * values without freeing them. Then keep only the flows that go on forever. A state can have
     * both: flows on a cycle through it, and flows that left a cycle elsewhere and pass through it
     * to a disposition. Only the former may seed the backward pass, or it blames every ingress
     * location that reaches the state.
     */
    Map<StateExpr, BDD> loopBDDs = new HashMap<>(reachableInNRounds);
    forwardFixpoint(_forwardEdgeTable, loopBDDs);
    reachableInNRounds.values().forEach(BDD::free);
    confirmLoops(loopBDDs);

    /*
     * Run backward to find the ingress locations/headerspaces that lead to loops. The fixpoint
     * replaces the map's values without freeing them.
     */
    List<BDD> candidates = ImmutableList.copyOf(loopBDDs.values());
    backwardFixpoint(_forwardEdgeTable, loopBDDs);
    candidates.forEach(BDD::free);

    /*
     * Extract the ingress location BDDs.
     */
    Map<StateExpr, BDD> result =
        getIngressStateExprBdds(loopBDDs, _ingressLocationStateBDDs, factory);
    loopBDDs.values().forEach(BDD::free);
    assert factory.numOutstandingBDDs() == before + result.size()
        : "detectLoopsStateExpr leaked BDDs";
    return result;
  }

  /**
   * Returns the flows reaching each state in one step from {@code bdds}. The caller owns the
   * returned BDDs; {@code bdds} is not modified.
   */
  private Map<StateExpr, BDD> propagate(Map<StateExpr, BDD> bdds) {
    BDDFactory factory = _bddPacket.getFactory();
    Map<StateExpr, BDD> newReachableInNRounds = new HashMap<>();
    bdds.forEach((source, sourceBdd) ->
        _forwardEdgeTable
            .row(source)
            .forEach((target, transition) -> {
              long priorBDDs = factory.numOutstandingBDDs();
              BDD transited = transition.transitForward(sourceBdd);
              assert factory.numOutstandingBDDs() - priorBDDs == 1
                  : "Leak of size "
                      + (factory.numOutstandingBDDs() - priorBDDs - 1)
                      + " transiting "
                      + source
                      + " -> "
                      + target;
              if (transited.isZero()) {
                transited.free();
                return;
              }
              BDD targetBdd = newReachableInNRounds.get(target);
              if (targetBdd == null) {
                newReachableInNRounds.put(target, transited);
              } else {
                targetBdd.orWith(transited);
              }
            }));
    return newReachableInNRounds;
  }

  /**
   * Keeps, at each state of {@code flows}, only the flows that go on forever within {@code flows}:
   * those on a cycle, and those on a path into one. Flows that only pass through a state, to a
   * state where they stop, are removed, even where other flows at the same state loop; so is a
   * loop's tail. Formally, the greatest subset of {@code flows} in which every flow at a state is
   * taken by some edge to a flow of the subset. This is exact even when edges rewrite headers. A
   * state is re-evaluated only when the flows of one of its successors shrank. Frees the BDDs it
   * replaces or removes.
   */
  @VisibleForTesting
  void confirmLoops(Map<StateExpr, BDD> flows) {
    BDDFactory factory = _bddPacket.getFactory();
    long before = factory.numOutstandingBDDs();
    int statesBefore = flows.size();
    // The predecessors of each state among the states with flows.
    Map<StateExpr, List<StateExpr>> predecessors = new HashMap<>();
    for (StateExpr pre : flows.keySet()) {
      for (StateExpr post : _forwardEdgeTable.row(pre).keySet()) {
        if (flows.containsKey(post)) {
          predecessors.computeIfAbsent(post, k -> new ArrayList<>()).add(pre);
        }
      }
    }
    Deque<StateExpr> dirty = new ArrayDeque<>(flows.keySet());
    Set<StateExpr> queued = new HashSet<>(flows.keySet());
    while (!dirty.isEmpty()) {
      StateExpr state = dirty.remove();
      queued.remove(state);
      BDD current = flows.get(state);
      if (current == null) {
        continue;
      }
      BDD continuing = factory.zero();
      for (Entry<StateExpr, Transition> edge : _forwardEdgeTable.row(state).entrySet()) {
        BDD postFlows = flows.get(edge.getKey());
        if (postFlows != null) {
          long priorBDDs = factory.numOutstandingBDDs();
          BDD continuingOnEdge = edge.getValue().transitBackward(postFlows);
          assert factory.numOutstandingBDDs() - priorBDDs == 1
              : "Leak of size "
                  + (factory.numOutstandingBDDs() - priorBDDs - 1)
                  + " transiting "
                  + state
                  + " -> "
                  + edge.getKey();
          continuing.orWith(continuingOnEdge);
        }
      }
      BDD kept = continuing.andWith(current.id());
      if (kept.equals(current)) {
        kept.free();
        continue;
      }
      current.free();
      if (kept.isZero()) {
        kept.free();
        flows.remove(state);
      } else {
        flows.put(state, kept);
      }
      for (StateExpr pre : predecessors.getOrDefault(state, ImmutableList.of())) {
        if (flows.containsKey(pre) && queued.add(pre)) {
          dirty.add(pre);
        }
      }
    }
    // Every state that is left still owns one BDD; the BDD of each removed state was freed.
    assert factory.numOutstandingBDDs() == before - (statesBefore - flows.size())
        : "confirmLoops leaked BDDs";
  }

  /** Returns the flows reachable in exactly {@code numRounds} steps; the caller owns them. */
  private Map<StateExpr, BDD> reachableInNRounds(int numRounds) {
    // All ingress locations are reachable in 0 rounds. That map is ours, not the caller's.
    Map<StateExpr, BDD> reachableInNRounds = _ingressLocationStateBDDs;

    for (int round = 0; !reachableInNRounds.isEmpty() && round < numRounds; round++) {
      Map<StateExpr, BDD> next = propagate(reachableInNRounds);
      if (reachableInNRounds != _ingressLocationStateBDDs) {
        reachableInNRounds.values().forEach(BDD::free);
      }
      reachableInNRounds = next;
    }
    if (reachableInNRounds == _ingressLocationStateBDDs) {
      return reachableInNRounds.entrySet().stream()
          .collect(Collectors.toMap(Entry::getKey, e -> e.getValue().id()));
    }
    return reachableInNRounds;
  }

  private static Map<StateExpr, BDD> getIngressStateExprBdds(
      Map<StateExpr, BDD> stateReachableBdds,
      Map<StateExpr, BDD> ingressLocationStateBDDs,
      BDDFactory factory) {
    BDD zero = factory.zero();
    Map<StateExpr, BDD> result =
        toImmutableMap(
            ingressLocationStateBDDs,
            Map.Entry::getKey,
            entry -> stateReachableBdds.getOrDefault(entry.getKey(), zero).and(entry.getValue()));
    zero.free();
    return result;
  }
}
