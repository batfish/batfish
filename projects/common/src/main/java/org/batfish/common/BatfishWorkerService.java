package org.batfish.common;

import javax.annotation.Nullable;
import org.batfish.identifiers.NetworkId;

/**
 * Service that can run Batfish workitems composed of a taskId and arguments, and provide status of
 * running work items.
 */
public interface BatfishWorkerService {

  /** Get task status for taskId, or {@code null} if there is no task with given ID. */
  @Nullable
  Task getTaskStatus(String taskId);

  /** Launch the task defined by args that has the given taskId. */
  LaunchResult runTask(String taskId, String[] args);

  /**
   * Drops everything held in memory for the given network, which has been deleted. Called once no
   * task is running against the network.
   *
   * <p>Does nothing by default, which suits a service that keeps nothing between tasks.
   */
  default void forgetNetwork(NetworkId network) {}

  /**
   * Drops everything held in memory for the given snapshot, under the same terms as {@link
   * #forgetNetwork}.
   */
  default void forgetSnapshot(NetworkSnapshot snapshot) {}
}
