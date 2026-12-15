package org.batfish.datamodel;

import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import javax.annotation.Nonnull;

public interface ForwardingAnalysis extends Serializable {
  /** Mapping: hostname -&gt; inInterface -&gt; ipsToArpReplyTo */
  Map<String, Map<String, IpSpace>> getArpReplies();

  /**
   * Return the forwarding behavior for each VRF. Mapping: hostname -&gt; vrfName -&gt; {@link
   * VrfForwardingBehavior}.
   */
  @Nonnull
  Map<String, Map<String, VrfForwardingBehavior>> getVrfForwardingBehavior();

  /**
   * Spaces of the whole snapshot, such as the IPs that some device owns, that the spaces above may
   * hold. Each is one object however many hosts hold it, so storage that writes each host
   * separately can write these once.
   */
  default @Nonnull List<IpSpace> getSnapshotIpSpaces() {
    return ImmutableList.of();
  }
}
