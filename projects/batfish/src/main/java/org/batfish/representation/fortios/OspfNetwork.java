package org.batfish.representation.fortios;

import java.io.Serializable;
import javax.annotation.Nullable;
import org.batfish.datamodel.Prefix;

/** FortiOS datamodel component containing an OSPF network statement. */
public final class OspfNetwork implements Serializable {
  public static final long DEFAULT_AREA = 0L;

  public OspfNetwork(long id) {
    _id = id;
  }

  /** ID of this network as defined in its edit block. */
  public long getId() {
    return _id;
  }

  public @Nullable Long getArea() {
    return _area;
  }

  public long getAreaEffective() {
    return _area == null ? DEFAULT_AREA : _area;
  }

  public @Nullable Prefix getPrefix() {
    return _prefix;
  }

  public void setArea(long area) {
    _area = area;
  }

  public void setPrefix(Prefix prefix) {
    _prefix = prefix;
  }

  private final long _id;
  private @Nullable Long _area;
  private @Nullable Prefix _prefix;
}
