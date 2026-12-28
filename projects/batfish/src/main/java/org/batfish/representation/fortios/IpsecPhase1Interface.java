package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;

/** A {@code config vpn ipsec phase1-interface} entry, named after its tunnel interface. */
public class IpsecPhase1Interface implements Serializable {
  public enum Type {
    DDNS,
    DYNAMIC,
    STATIC
  }

  // Defaults of FortiOS 8.0.3, from show full-configuration.
  public static final List<Integer> DEFAULT_DH_GROUPS = ImmutableList.of(20, 21);
  public static final List<String> DEFAULT_PROPOSALS =
      ImmutableList.of(
          "aes128-sha256",
          "aes256-sha256",
          "aes128gcm-prfsha256",
          "aes256gcm-prfsha384",
          "chacha20poly1305-prfsha256");

  public IpsecPhase1Interface(String name) {
    _name = name;
  }

  public @Nonnull String getName() {
    return _name;
  }

  /** Diffie-Hellman group numbers, or {@code null} if not configured. */
  public @Nullable List<Integer> getDhGroups() {
    return _dhGroups;
  }

  /** The interface the tunnel is bound to. */
  public @Nullable String getInterface() {
    return _interface;
  }

  public @Nullable Ip getLocalGw() {
    return _localGw;
  }

  /** Proposals such as {@code aes256-sha256}, or {@code null} if not configured. */
  public @Nullable List<String> getProposals() {
    return _proposals;
  }

  /** The pre-shared key as written: plaintext, {@code ENC <ciphertext>}, or {@code *}. */
  public @Nullable String getPskSecret() {
    return _pskSecret;
  }

  /** IP address of the remote gateway, or {@code null} if not configured. */
  public @Nullable Ip getRemoteGw() {
    return _remoteGw;
  }

  public @Nullable Type getType() {
    return _type;
  }

  public @Nonnull List<Integer> getDhGroupsEffective() {
    return firstNonNull(_dhGroups, DEFAULT_DH_GROUPS);
  }

  public @Nonnull List<String> getProposalsEffective() {
    return firstNonNull(_proposals, DEFAULT_PROPOSALS);
  }

  public void setDhGroups(List<Integer> dhGroups) {
    _dhGroups = dhGroups;
  }

  public void setInterface(String iface) {
    _interface = iface;
  }

  public void setLocalGw(Ip localGw) {
    _localGw = localGw;
  }

  public void setProposals(List<String> proposals) {
    _proposals = proposals;
  }

  public void setPskSecret(String pskSecret) {
    _pskSecret = pskSecret;
  }

  public void setRemoteGw(Ip remoteGw) {
    _remoteGw = remoteGw;
  }

  public void setType(Type type) {
    _type = type;
  }

  private final @Nonnull String _name;
  private @Nullable List<Integer> _dhGroups;
  private @Nullable String _interface;
  private @Nullable Ip _localGw;
  private @Nullable List<String> _proposals;
  private @Nullable String _pskSecret;
  private @Nullable Ip _remoteGw;
  private @Nullable Type _type;
}
