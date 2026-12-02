package org.batfish.main;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSortedMap;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.batfish.common.BatfishWorkerService;
import org.batfish.common.NetworkSnapshot;
import org.batfish.common.plugin.IBatfishTestAdapter;
import org.batfish.common.topology.TopologyProvider;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.DataPlane;
import org.batfish.datamodel.MockDataPlane;
import org.batfish.identifiers.NetworkId;
import org.batfish.identifiers.SnapshotId;
import org.batfish.storage.TestStorageProvider;
import org.batfish.topology.TopologyProviderImpl;
import org.hamcrest.Matcher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Test of {@link Driver}. */
final class DriverTest {

  private static final NetworkId NETWORK = new NetworkId("DriverTest-network");
  private static final NetworkId OTHER_NETWORK = new NetworkId("DriverTest-otherNetwork");
  private static final DataPlane DATA_PLANE = MockDataPlane.builder().build();

  private final BatfishWorkerService _service = Driver.getBatfishWorkerService();

  /** The number of times {@link #_topologies} has read a snapshot's configurations. */
  private final AtomicInteger _loads = new AtomicInteger();

  private final TopologyProvider _topologies =
      new TopologyProviderImpl(
          new IBatfishTestAdapter() {
            @Override
            public Optional<SortedMap<String, Configuration>> getProcessedConfigurations(
                NetworkSnapshot snapshot) {
              _loads.incrementAndGet();
              return Optional.of(ImmutableSortedMap.of());
            }
          },
          new TestStorageProvider());

  /** Empties the process-wide caches, so that no test sees what another one cached. */
  @BeforeEach
  @AfterEach
  void evictAll() {
    BfCache.evict(snapshot -> true);
    TopologyProviderImpl.evict(snapshot -> true);
  }

  /** Puts an entry for the given snapshot in each of {@link BfCache}'s caches. */
  private static void cache(NetworkSnapshot snapshot) {
    BfCache.CACHED_DATA_PLANES.put(snapshot, DATA_PLANE);
    BfCache.CACHED_ENVIRONMENT_BGP_TABLES.put(snapshot, ImmutableSortedMap.of());
    BfCache.CACHED_TESTRIGS.put(snapshot, ImmutableSortedMap.of());
    BfCache.CACHED_VENDOR_CONFIGURATIONS.put(snapshot, ImmutableMap.of());
  }

  private static void assertThatEachCache(Matcher<Map<? extends NetworkSnapshot, ?>> matcher) {
    assertThat(BfCache.CACHED_DATA_PLANES.asMap(), matcher);
    assertThat(BfCache.CACHED_ENVIRONMENT_BGP_TABLES.asMap(), matcher);
    assertThat(BfCache.CACHED_TESTRIGS.asMap(), matcher);
    assertThat(BfCache.CACHED_VENDOR_CONFIGURATIONS.asMap(), matcher);
  }

  @Test
  void testForgetSnapshot() {
    NetworkSnapshot deleted = new NetworkSnapshot(NETWORK, new SnapshotId("deleted"));
    NetworkSnapshot kept = new NetworkSnapshot(NETWORK, new SnapshotId("kept"));
    cache(deleted);
    cache(kept);

    _service.forgetSnapshot(deleted);

    assertThatEachCache(not(hasKey(deleted)));
    assertThatEachCache(hasKey(kept));
  }

  @Test
  void testForgetNetwork() {
    NetworkSnapshot deleted = new NetworkSnapshot(NETWORK, new SnapshotId("snapshot"));
    NetworkSnapshot kept = new NetworkSnapshot(OTHER_NETWORK, new SnapshotId("snapshot"));
    cache(deleted);
    cache(kept);

    _service.forgetNetwork(NETWORK);

    assertThatEachCache(not(hasKey(deleted)));
    assertThatEachCache(hasKey(kept));
  }

  /** The topologies derived from a snapshot are forgotten along with it. */
  @Test
  void testForgetSnapshotTopologies() {
    NetworkSnapshot snapshot = new NetworkSnapshot(NETWORK, new SnapshotId("snapshot"));
    _topologies.getInitialVxlanTopology(snapshot);
    _topologies.getInitialVxlanTopology(snapshot);
    assertThat(_loads.get(), equalTo(1));

    _service.forgetSnapshot(snapshot);

    _topologies.getInitialVxlanTopology(snapshot);
    assertThat(_loads.get(), equalTo(2));
  }

  /** The topologies derived from a network's snapshots are forgotten along with it. */
  @Test
  void testForgetNetworkTopologies() {
    NetworkSnapshot snapshot = new NetworkSnapshot(NETWORK, new SnapshotId("snapshot"));
    _topologies.getInitialVxlanTopology(snapshot);
    _topologies.getInitialVxlanTopology(snapshot);
    assertThat(_loads.get(), equalTo(1));

    _service.forgetNetwork(NETWORK);

    _topologies.getInitialVxlanTopology(snapshot);
    assertThat(_loads.get(), equalTo(2));
  }
}
