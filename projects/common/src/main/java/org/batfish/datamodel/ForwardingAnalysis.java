package org.batfish.datamodel;

import java.io.Serializable;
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
   * The spaces that the spaces above refer to by name, with an {@link IpSpaceReference}. Pass them
   * wherever one of those spaces is evaluated, such as to {@link IpSpace#containsIp}.
   *
   * <p>A space of the whole snapshot, such as the IPs that some device owns, is here once rather
   * than in every space computed from it.
   */
  @Nonnull
  Map<String, IpSpace> getNamedIpSpaces();
}
