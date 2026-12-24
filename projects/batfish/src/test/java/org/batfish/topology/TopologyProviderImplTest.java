package org.batfish.topology;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSortedMap;
import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.batfish.common.NetworkSnapshot;
import org.batfish.common.plugin.IBatfishTestAdapter;
import org.batfish.common.topology.Layer1Topology;
import org.batfish.datamodel.Configuration;
import org.batfish.identifiers.NetworkId;
import org.batfish.identifiers.SnapshotId;
import org.batfish.storage.TestStorageProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Test of {@link TopologyProviderImpl}. */
final class TopologyProviderImplTest {

  /** The number of times the provider has read a snapshot's configurations or stored topology. */
  private final AtomicInteger _loads = new AtomicInteger();

  private final TopologyProviderImpl _provider =
      new TopologyProviderImpl(
          new IBatfishTestAdapter() {
            @Override
            public Optional<SortedMap<String, Configuration>> getProcessedConfigurations(
                NetworkSnapshot snapshot) {
              _loads.incrementAndGet();
              return Optional.of(ImmutableSortedMap.of());
            }
          },
          new TestStorageProvider() {
            @Override
            public Layer1Topology loadLayer1Topology(NetworkId network, SnapshotId snapshot) {
              _loads.incrementAndGet();
              return null;
            }

            @Override
            public Optional<Layer1Topology> loadSynthesizedLayer1Topology(
                NetworkSnapshot snapshot) {
              _loads.incrementAndGet();
              return Optional.empty();
            }
          });

  /** Every getter whose result the provider caches. */
  private final List<Consumer<NetworkSnapshot>> _cachedGetters =
      ImmutableList.of(
          _provider::getInitialIpOwners,
          _provider::getInitialIpsecTopology,
          _provider::getInitialL3Adjacencies,
          _provider::getInitialLayer3Topology,
          _provider::getInitialOspfTopology,
          _provider::getInitialTunnelTopology,
          _provider::getInitialVxlanTopology,
          _provider::getLayer1Topologies,
          _provider::getRawLayer1PhysicalTopology,
          _provider::getRawLayer3Topology);

  /**
   * Empties the process-wide caches, which every other test in this JVM that builds a snapshot also
   * fills. A cache at capacity evicts by size, and can pick an entry that a test here expects to
   * still be cached.
   */
  @BeforeEach
  @AfterEach
  void evictAll() {
    TopologyProviderImpl.evict(snapshot -> true);
  }

  private static NetworkSnapshot snapshot(String network, String snapshot) {
    return new NetworkSnapshot(
        new NetworkId("TopologyProviderImplTest-" + network), new SnapshotId(snapshot));
  }

  @Test
  void testEvict() {
    NetworkSnapshot snapshot = snapshot("network", "snapshot");
    for (Consumer<NetworkSnapshot> getter : _cachedGetters) {
      getter.accept(snapshot);
      int loads = _loads.get();
      getter.accept(snapshot);
      assertThat(_loads.get(), equalTo(loads));

      TopologyProviderImpl.evict(snapshot::equals);

      getter.accept(snapshot);
      assertThat(_loads.get(), greaterThan(loads));
    }
  }

  @Test
  void testEvictKeepsOtherSnapshots() {
    NetworkSnapshot deleted = snapshot("network", "deleted");
    NetworkSnapshot kept = snapshot("network", "kept");
    for (Consumer<NetworkSnapshot> getter : _cachedGetters) {
      getter.accept(deleted);
      getter.accept(kept);
    }
    int loads = _loads.get();

    TopologyProviderImpl.evict(deleted::equals);

    for (Consumer<NetworkSnapshot> getter : _cachedGetters) {
      getter.accept(kept);
    }
    assertThat(_loads.get(), equalTo(loads));
  }
}
