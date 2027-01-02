package org.batfish.vendor.cisco_nxos.representation;

import java.io.Serializable;
import javax.annotation.Nonnull;

/** A line of an {@link Ipv6AccessList}. */
public abstract class Ipv6AccessListLine implements Serializable {

  protected Ipv6AccessListLine(long line, String text) {
    _line = line;
    _text = text.trim();
  }

  public long getLine() {
    return _line;
  }

  public @Nonnull String getText() {
    return _text;
  }

  private final long _line;
  private final @Nonnull String _text;
}
