package org.batfish.representation.palo_alto;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Configuration of a BGP Peer {@code network virtual-router NAME protocol bgp peer-group NAME peer
 * NAME}.
 */
public class BgpPeer implements Serializable {
  public enum ReflectorClient {
    CLIENT,
    MESHED_CLIENT,
    NON_CLIENT,
  }

  /** TODO From PAN admin UI - only shows in running config if checked (as yes). */
  private static final boolean DEFAULT_ENABLE = false;

  public BgpPeer(String name) {
    this(name, DEFAULT_ENABLE);
  }

  public BgpPeer(String name, boolean defaultEnable) {
    _enable = defaultEnable;
    _name = name;
  }

  public BgpConnectionOptions getConnectionOptions() {
    return _connectionOptions;
  }

  public boolean getEnable() {
    return _enable;
  }

  public void setEnable(boolean enable) {
    _enable = enable;
  }

  public @Nullable Boolean getEnableSenderSideLoopDetection() {
    return _enableSenderSideLoopDetection;
  }

  public void setEnableSenderSideLoopDetection(boolean enableSenderSideLoopDetection) {
    _enableSenderSideLoopDetection = enableSenderSideLoopDetection;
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

  public @Nullable InterfaceAddress getLocalAddress() {
    return _localAddress;
  }

  public void setLocalAddress(@Nullable InterfaceAddress localAddress) {
    _localAddress = localAddress;
  }

  public @Nullable String getLocalInterface() {
    return _localInterface;
  }

  public void setLocalInterface(@Nullable String localInterface) {
    _localInterface = localInterface;
  }

  public @Nullable Integer getMultihop() {
    return _multihop;
  }

  public void setMultihop(@Nullable Integer multihop) {
    _multihop = multihop;
  }

  public @Nonnull String getName() {
    return _name;
  }

  public @Nullable InterfaceAddress getPeerAddress() {
    return _peerAddress;
  }

  public void setPeerAddress(@Nullable InterfaceAddress peerAddress) {
    _peerAddress = peerAddress;
  }

  public @Nullable Long getPeerAs() {
    return _peerAs;
  }

  public void setPeerAs(@Nullable Long peerAs) {
    _peerAs = peerAs;
  }

  public @Nullable ReflectorClient getReflectorClient() {
    return _reflectorClient;
  }

  public void setReflectorClient(@Nullable ReflectorClient reflectorClient) {
    _reflectorClient = reflectorClient;
  }

  // private implementation details

  private BgpConnectionOptions _connectionOptions = new BgpConnectionOptions();
  private boolean _enable;
  private @Nullable Boolean _enableSenderSideLoopDetection;
  private @Nullable String _ipv4AddressFamilyProfile;
  private @Nullable String _ipv4FilteringProfile;
  private @Nullable InterfaceAddress _localAddress;
  private @Nullable String _localInterface;
  private final @Nonnull String _name;
  private @Nullable InterfaceAddress _peerAddress;
  private @Nullable Long _peerAs;
  private @Nullable ReflectorClient _reflectorClient;
  private @Nullable Integer _multihop;
}
