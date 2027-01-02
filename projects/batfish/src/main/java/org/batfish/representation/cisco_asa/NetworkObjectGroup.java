package org.batfish.representation.cisco_asa;

import java.util.LinkedList;
import java.util.List;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.Prefix6;

public class NetworkObjectGroup extends ObjectGroup {

  private List<IpSpace> _lines;

  private final List<Prefix6> _ipv6Lines;

  public NetworkObjectGroup(String name) {
    super(name);
    _lines = new LinkedList<>();
    _ipv6Lines = new LinkedList<>();
  }

  /** The IPv6 hosts and prefixes of this group. */
  public List<Prefix6> getIpv6Lines() {
    return _ipv6Lines;
  }

  /** The IPv4 members of this group, and its references to objects and groups. */
  public List<IpSpace> getLines() {
    return _lines;
  }
}
