package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import com.google.common.collect.ImmutableSet;
import java.io.Serializable;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Prefix;

public class StaticRoute implements Serializable {
  public enum Status {
    ENABLE,
    DISABLE
  }

  private @Nullable Boolean _blackhole;
  private @Nullable String _device;
  private @Nullable Integer _distance;
  private @Nullable Prefix _dst;
  private @Nullable Ip _gateway;
  private @Nullable Boolean _sdwanEnabled;
  private @Nonnull Set<String> _sdwanZones = ImmutableSet.of();
  private final @Nonnull String _seqNum;
  private @Nullable Status _status;
  private @Nullable Integer _vrf;

  public static final boolean DEFAULT_BLACKHOLE = false;
  public static final int DEFAULT_DISTANCE = 10; // for non-SD-WAN routes only
  public static final int DEFAULT_DISTANCE_SDWAN = 1;
  public static final Prefix DEFAULT_DST = Prefix.ZERO;
  public static final boolean DEFAULT_SDWAN_ENABLED = false;
  public static final Status DEFAULT_STATUS = Status.ENABLE;
  public static final int DEFAULT_VRF = 0;

  public StaticRoute(String seqNum) {
    _seqNum = seqNum;
  }

  public @Nullable Boolean getBlackhole() {
    return _blackhole;
  }

  public boolean getBlackholeEffective() {
    return firstNonNull(_blackhole, DEFAULT_BLACKHOLE);
  }

  public @Nullable String getDevice() {
    return _device;
  }

  public @Nullable Integer getDistance() {
    return _distance;
  }

  /** Effective administrative distance, even if not explicitly configured. */
  public int getDistanceEffective() {
    return firstNonNull(
        _distance,
        getSdwanEnabledEffective() || !_sdwanZones.isEmpty()
            ? DEFAULT_DISTANCE_SDWAN
            : DEFAULT_DISTANCE);
  }

  public @Nullable Prefix getDst() {
    return _dst;
  }

  public @Nonnull Prefix getDstEffective() {
    return firstNonNull(_dst, DEFAULT_DST);
  }

  public @Nullable Ip getGateway() {
    return _gateway;
  }

  public Boolean getSdwanEnabled() {
    return _sdwanEnabled;
  }

  public boolean getSdwanEnabledEffective() {
    return firstNonNull(_sdwanEnabled, DEFAULT_SDWAN_ENABLED);
  }

  /** SD-WAN zones whose members the route is through ({@code set sdwan-zone}). */
  public @Nonnull Set<String> getSdwanZones() {
    return _sdwanZones;
  }

  public @Nonnull String getSeqNum() {
    return _seqNum;
  }

  public @Nullable Status getStatus() {
    return _status;
  }

  /** Effective status: {@code true} if route is enabled. */
  public boolean getStatusEffective() {
    return firstNonNull(_status, DEFAULT_STATUS) == Status.ENABLE;
  }

  public @Nullable Integer getVrf() {
    return _vrf;
  }

  /**
   * Effective VRF of a blackhole route. A route through a device is in the VRF of the device
   * instead.
   */
  public int getVrfEffective() {
    return firstNonNull(_vrf, DEFAULT_VRF);
  }

  public void setBlackhole(Boolean blackhole) {
    _blackhole = blackhole;
  }

  public void setDevice(String device) {
    _device = device;
  }

  public void setDistance(Integer distance) {
    _distance = distance;
  }

  public void setDst(Prefix dst) {
    _dst = dst;
  }

  public void setGateway(Ip gateway) {
    _gateway = gateway;
  }

  public void setSdwanEnabled(Boolean sdwanEnabled) {
    _sdwanEnabled = sdwanEnabled;
  }

  public void setSdwanZones(Set<String> sdwanZones) {
    _sdwanZones = ImmutableSet.copyOf(sdwanZones);
  }

  public void setStatus(Status status) {
    _status = status;
  }

  public void setVrf(int vrf) {
    _vrf = vrf;
  }
}
