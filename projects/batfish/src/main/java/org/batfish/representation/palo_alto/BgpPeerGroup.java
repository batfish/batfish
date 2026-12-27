package org.batfish.representation.palo_alto;

import java.io.Serializable;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Configuration of a BGP Peer Group {@code network virtual-router NAME protocol bgp peer-group
 * NAME}.
 */
public class BgpPeerGroup implements Serializable {
  /** A peer group with no {@code enable} line is enabled. */
  private static final boolean DEFAULT_ENABLE = true;

  public BgpPeerGroup(String name) {
    this(name, DEFAULT_ENABLE);
  }

  public BgpPeerGroup(String name, boolean defaultEnable) {
    _enable = defaultEnable;
    _name = name;
    _peers = new HashMap<>();
  }

  public boolean getEnable() {
    return _enable;
  }

  public void setEnable(boolean enable) {
    _enable = enable;
  }

  public @Nullable String getIpv4AddressFamilyProfile() {
    return _ipv4AddressFamilyProfile;
  }

  public void setIpv4AddressFamilyProfile(@Nullable String ipv4AddressFamilyProfile) {
    _ipv4AddressFamilyProfile = ipv4AddressFamilyProfile;
  }

  public @Nullable String getIpv4FilteringProfile() {
    return _ipv4FilteringProfile;
  }

  public void setIpv4FilteringProfile(@Nullable String ipv4FilteringProfile) {
    _ipv4FilteringProfile = ipv4FilteringProfile;
  }

  public @Nonnull String getName() {
    return _name;
  }

  public @Nullable BgpPeerGroupTypeAndOptions getTypeAndOptions() {
    return _typeAndOptions;
  }

  public @Nonnull EbgpPeerGroupType updateAndGetEbgpType() {
    if (!(_typeAndOptions instanceof EbgpPeerGroupType)) {
      _typeAndOptions = new EbgpPeerGroupType();
    }
    return (EbgpPeerGroupType) _typeAndOptions;
  }

  public @Nonnull IbgpPeerGroupType updateAndGetIbgpType() {
    if (!(_typeAndOptions instanceof IbgpPeerGroupType)) {
      _typeAndOptions = new IbgpPeerGroupType();
    }
    return (IbgpPeerGroupType) _typeAndOptions;
  }

  public @Nonnull BgpPeer getOrCreatePeerGroup(String name) {
    return _peers.computeIfAbsent(name, BgpPeer::new);
  }

  public @Nonnull BgpPeer getOrCreatePeerGroup(String name, boolean defaultEnable) {
    return _peers.computeIfAbsent(name, n -> new BgpPeer(n, defaultEnable));
  }

  public @Nonnull Map<String, BgpPeer> getPeers() {
    return Collections.unmodifiableMap(_peers);
  }

  // private implementation details

  private boolean _enable;
  private @Nullable String _ipv4AddressFamilyProfile;
  private @Nullable String _ipv4FilteringProfile;
  private final @Nonnull String _name;
  private final @Nonnull Map<String, BgpPeer> _peers;
  private @Nullable BgpPeerGroupTypeAndOptions _typeAndOptions;
}
