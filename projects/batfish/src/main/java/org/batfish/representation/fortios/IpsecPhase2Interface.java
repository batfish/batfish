package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.IpsecEncapsulationMode;
import org.batfish.datamodel.Prefix;

/** A {@code config vpn ipsec phase2-interface} entry. */
public class IpsecPhase2Interface implements Serializable {

  // Defaults of FortiOS 8.0.3, from show full-configuration.
  public static final List<Integer> DEFAULT_DH_GROUPS = ImmutableList.of(20, 21);
  public static final List<String> DEFAULT_PROPOSALS =
      ImmutableList.of(
          "aes128-sha256", "aes256-sha256", "aes128gcm", "aes256gcm", "chacha20poly1305");

  public IpsecPhase2Interface(String name) {
    _name = name;
  }

  public @Nonnull String getName() {
    return _name;
  }

  public @Nullable List<Integer> getDhGroups() {
    return _dhGroups;
  }

  /** The destination selector, or {@code null} if not configured. */
  public @Nullable Prefix getDstSubnet() {
    return _dstSubnet;
  }

  public @Nullable IpsecEncapsulationMode getEncapsulation() {
    return _encapsulation;
  }

  /** Whether perfect forward secrecy is enabled, or {@code null} if not configured. */
  public @Nullable Boolean getPfs() {
    return _pfs;
  }

  public @Nullable String getPhase1Name() {
    return _phase1Name;
  }

  public @Nullable List<String> getProposals() {
    return _proposals;
  }

  /** The source selector, or {@code null} if not configured. */
  public @Nullable Prefix getSrcSubnet() {
    return _srcSubnet;
  }

  public @Nonnull List<Integer> getDhGroupsEffective() {
    return firstNonNull(_dhGroups, DEFAULT_DH_GROUPS);
  }

  public @Nonnull Prefix getDstSubnetEffective() {
    return firstNonNull(_dstSubnet, Prefix.ZERO);
  }

  public @Nonnull List<String> getProposalsEffective() {
    return firstNonNull(_proposals, DEFAULT_PROPOSALS);
  }

  public void setDhGroups(List<Integer> dhGroups) {
    _dhGroups = dhGroups;
  }

  public @Nonnull Prefix getSrcSubnetEffective() {
    return firstNonNull(_srcSubnet, Prefix.ZERO);
  }

  public void setDstSubnet(Prefix dstSubnet) {
    _dstSubnet = dstSubnet;
  }

  public void setEncapsulation(IpsecEncapsulationMode encapsulation) {
    _encapsulation = encapsulation;
  }

  public void setPfs(boolean pfs) {
    _pfs = pfs;
  }

  public void setPhase1Name(String phase1Name) {
    _phase1Name = phase1Name;
  }

  public void setProposals(List<String> proposals) {
    _proposals = proposals;
  }

  public void setSrcSubnet(Prefix srcSubnet) {
    _srcSubnet = srcSubnet;
  }

  private final @Nonnull String _name;
  private @Nullable List<Integer> _dhGroups;
  private @Nullable Prefix _dstSubnet;
  private @Nullable IpsecEncapsulationMode _encapsulation;
  private @Nullable Boolean _pfs;
  private @Nullable String _phase1Name;
  private @Nullable List<String> _proposals;
  private @Nullable Prefix _srcSubnet;
}
