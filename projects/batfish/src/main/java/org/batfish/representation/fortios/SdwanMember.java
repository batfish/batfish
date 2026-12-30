package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;

/** FortiOS datamodel component containing an SD-WAN member */
public final class SdwanMember implements Serializable {

  public static final boolean DEFAULT_STATUS = true;

  public SdwanMember(String seqNum) {
    _seqNum = seqNum;
  }

  public @Nullable Ip getGateway() {
    return _gateway;
  }

  public @Nullable String getInterface() {
    return _interface;
  }

  public @Nonnull String getSeqNum() {
    return _seqNum;
  }

  /** Effective status: {@code true} if the member is enabled. */
  public boolean getStatusEffective() {
    return firstNonNull(_status, DEFAULT_STATUS);
  }

  public @Nullable String getZone() {
    return _zone;
  }

  public @Nonnull String getZoneEffective() {
    return firstNonNull(_zone, Sdwan.DEFAULT_ZONE);
  }

  public void setGateway(Ip gateway) {
    _gateway = gateway;
  }

  public void setInterface(String iface) {
    _interface = iface;
  }

  public void setStatus(boolean status) {
    _status = status;
  }

  public void setZone(String zone) {
    _zone = zone;
  }

  private @Nullable Ip _gateway;
  private @Nullable String _interface;
  private final @Nonnull String _seqNum;
  private @Nullable Boolean _status;
  private @Nullable String _zone;
}
