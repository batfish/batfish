package org.batfish.vendor.arista.representation;

import java.io.Serializable;
import java.util.SortedMap;
import java.util.TreeMap;

public class Prefix6List implements Serializable {

  private final SortedMap<Long, Prefix6ListLine> _lines;

  private final String _name;

  public Prefix6List(String name) {
    _lines = new TreeMap<>();
    _name = name;
  }

  public void addLine(Prefix6ListLine r) {
    _lines.put(r.getSeq(), r);
  }

  /** The lines, keyed and ordered by sequence number. */
  public SortedMap<Long, Prefix6ListLine> getLines() {
    return _lines;
  }

  public String getName() {
    return _name;
  }

  public long getNextSeq() {
    if (_lines.isEmpty()) {
      return 10L;
    }
    return _lines.lastKey() + 10L;
  }
}
