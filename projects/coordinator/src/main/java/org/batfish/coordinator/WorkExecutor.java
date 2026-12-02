package org.batfish.coordinator;

import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.NetworkSnapshot;
import org.batfish.identifiers.NetworkId;

/** Entity that executes work items to be performed work to some abstract batfish worker. */
@ParametersAreNonnullByDefault
public interface WorkExecutor {

  /** Attempt to assign work and return the result of the attempt. */
  SubmissionResult submit(QueuedWork work);

  /**
   * Tells the worker to drop everything it holds in memory for the given network, which has been
   * deleted. Called once no work against the network is in flight.
   *
   * <p>Does nothing by default, which suits a worker that keeps nothing between work items.
   */
  default void forgetNetwork(NetworkId network) {}

  /**
   * Tells the worker to drop everything it holds in memory for the given snapshot, under the same
   * terms as {@link #forgetNetwork}.
   */
  default void forgetSnapshot(NetworkSnapshot snapshot) {}
}
