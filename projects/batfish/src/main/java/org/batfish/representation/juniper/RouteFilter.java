package org.batfish.representation.juniper;

import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RouteFilter implements Serializable {

  private boolean _ipv4;

  private boolean _ipv6;

  private final Map<RouteFilterLine, RouteFilterLine> _lines;

  public RouteFilter() {
    _lines = new LinkedHashMap<>();
  }

  public boolean getIpv4() {
    return _ipv4;
  }

  public boolean getIpv6() {
    return _ipv6;
  }

  public Set<RouteFilterLine> getLines() {
    return _lines.keySet();
  }

  /** The IPv4 lines' entries in a term's longest-match lookup. */
  List<LongestMatchFilter.Entry> toEntries() {
    return _lines.keySet().stream()
        .filter(Route4FilterLine.class::isInstance)
        .map(Route4FilterLine.class::cast)
        .map(line ->
            new LongestMatchFilter.Entry(
                line.getLookupPrefix(),
                // A match type that no length satisfies has no lines.
                line.toRouteFilterLines().stream()
                    .filter(converted -> !converted.getLengthRange().isEmpty())
                    .collect(ImmutableList.toImmutableList()),
                line.getThens()))
        .collect(ImmutableList.toImmutableList());
  }

  /** The routes that the longest-match lookup over the IPv4 lines matches, whatever the action. */
  public List<org.batfish.datamodel.RouteFilterLine> toRouteFilterLines() {
    return LongestMatchFilter.toRouteFilterLines(toEntries(), entry -> true);
  }

  public <T extends RouteFilterLine> T insertLine(T line, Class<T> lineClass) {
    RouteFilterLine existingLine = _lines.get(line);
    if (existingLine == null) {
      _lines.put(line, line);
      return line;
    } else {
      return lineClass.cast(existingLine);
    }
  }

  public void setIpv4(boolean ipv4) {
    _ipv4 = ipv4;
  }

  public void setIpv6(boolean ipv6) {
    _ipv6 = ipv6;
  }
}
