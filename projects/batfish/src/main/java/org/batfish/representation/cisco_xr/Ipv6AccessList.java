package org.batfish.representation.cisco_xr;

import java.io.Serializable;
import java.util.SortedMap;
import java.util.TreeMap;
import javax.annotation.Nonnull;

public class Ipv6AccessList implements Serializable {

  private final @Nonnull SortedMap<Long, Ipv6AccessListLine> _lines;

  private final String _name;

  public Ipv6AccessList(String id) {
    _name = id;
    _lines = new TreeMap<>();
  }

  /** Adds the line, replacing any line with the same sequence number. */
  public void addLine(Ipv6AccessListLine line) {
    _lines.put(line.getSeq(), line);
  }

  public @Nonnull SortedMap<Long, Ipv6AccessListLine> getLines() {
    return _lines;
  }

  public String getName() {
    return _name;
  }

  /** The sequence number of a line that is configured without one. */
  public long getNextSeq() {
    if (_lines.isEmpty()) {
      return 10L;
    }
    return _lines.lastKey() + 10L;
  }

  @Override
  public String toString() {
    StringBuilder output = new StringBuilder(super.toString() + "\n" + "Identifier: " + _name);
    for (Ipv6AccessListLine line : _lines.values()) {
      output.append("\n").append(line);
    }
    return output.toString();
  }
}
