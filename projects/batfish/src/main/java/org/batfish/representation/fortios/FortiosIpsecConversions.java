package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.apache.commons.lang3.StringUtils;
import org.batfish.common.BatfishException;
import org.batfish.common.Warnings;
import org.batfish.datamodel.AclLine;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.DiffieHellmanGroup;
import org.batfish.datamodel.EncryptionAlgorithm;
import org.batfish.datamodel.ExprAclLine;
import org.batfish.datamodel.HeaderSpace;
import org.batfish.datamodel.IkeAuthenticationMethod;
import org.batfish.datamodel.IkeHashingAlgorithm;
import org.batfish.datamodel.IkeKeyType;
import org.batfish.datamodel.IkePhase1Key;
import org.batfish.datamodel.IkePhase1Policy;
import org.batfish.datamodel.IkePhase1Proposal;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.IpsecAuthenticationAlgorithm;
import org.batfish.datamodel.IpsecEncapsulationMode;
import org.batfish.datamodel.IpsecPhase2Policy;
import org.batfish.datamodel.IpsecPhase2Proposal;
import org.batfish.datamodel.IpsecProtocol;
import org.batfish.datamodel.IpsecStaticPeerConfig;
import org.batfish.datamodel.LinkLocalAddress;
import org.batfish.datamodel.acl.MatchHeaderSpace;

/** Converts {@code config vpn ipsec} to the VI IKE and IPsec model. */
final class FortiosIpsecConversions {

  private static final Ip LINK_LOCAL_IP = Ip.parse("169.254.0.1");

  private static final Map<String, EncryptionAlgorithm> ENCRYPTION =
      ImmutableMap.<String, EncryptionAlgorithm>builder()
          .put("des", EncryptionAlgorithm.DES_CBC)
          .put("3des", EncryptionAlgorithm.THREEDES_CBC)
          .put("aes128", EncryptionAlgorithm.AES_128_CBC)
          .put("aes192", EncryptionAlgorithm.AES_192_CBC)
          .put("aes256", EncryptionAlgorithm.AES_256_CBC)
          .put("aes128gcm", EncryptionAlgorithm.AES_128_GCM)
          .put("aes256gcm", EncryptionAlgorithm.AES_256_GCM)
          .build();

  private static final Map<String, IkeHashingAlgorithm> IKE_HASHES =
      ImmutableMap.of(
          "md5", IkeHashingAlgorithm.MD5,
          "sha1", IkeHashingAlgorithm.SHA1,
          "sha256", IkeHashingAlgorithm.SHA_256,
          "sha384", IkeHashingAlgorithm.SHA_384,
          "sha512", IkeHashingAlgorithm.SHA_512);

  private static final Map<String, IpsecAuthenticationAlgorithm> ESP_HASHES =
      ImmutableMap.of(
          "md5", IpsecAuthenticationAlgorithm.HMAC_MD5_96,
          "sha1", IpsecAuthenticationAlgorithm.HMAC_SHA1_96,
          "sha256", IpsecAuthenticationAlgorithm.HMAC_SHA_256_128,
          "sha384", IpsecAuthenticationAlgorithm.HMAC_SHA_384,
          "sha512", IpsecAuthenticationAlgorithm.HMAC_SHA_512);

  static void convertIpsec(FortiosConfiguration vc, Configuration c, Warnings w) {
    vc.getIpsecPhase1Interfaces().values().forEach(phase1 -> convertTunnel(phase1, vc, c, w));
  }

  private static void convertTunnel(
      IpsecPhase1Interface phase1, FortiosConfiguration vc, Configuration c, Warnings w) {
    String name = phase1.getName();
    if (phase1.getType() != null && phase1.getType() != IpsecPhase1Interface.Type.STATIC) {
      w.redFlagf("IPsec tunnel %s is not modeled: only type static is supported", name);
      return;
    }
    Interface source =
        phase1.getInterface() == null ? null : vc.getInterfaces().get(phase1.getInterface());
    if (!c.getAllInterfaces().containsKey(name)
        || source == null
        || !c.getAllInterfaces().containsKey(source.getName())
        || phase1.getRemoteGw() == null) {
      w.redFlagf(
          "IPsec tunnel %s is not modeled: it needs a tunnel interface, a bound interface, and a"
              + " remote-gw",
          name);
      return;
    }
    Ip localAddress = toLocalAddress(phase1, source);
    if (localAddress == null) {
      w.redFlagf(
          "IPsec tunnel %s is not modeled: interface %s has no IP address", name, source.getName());
      return;
    }
    Optional<IpsecPhase2Policy> phase2Policy = convertPhase2(name, vc, c, w);
    if (phase2Policy.isEmpty()) {
      return;
    }

    List<String> proposalNames = new ArrayList<>();
    for (String proposal : phase1.getProposalsEffective()) {
      String[] parts = proposal.split("-");
      EncryptionAlgorithm encryption = ENCRYPTION.get(parts[0]);
      // A GCM proposal names the hash of its pseudo-random function, as in prfsha256.
      IkeHashingAlgorithm hash =
          parts.length == 2 ? IKE_HASHES.get(StringUtils.removeStart(parts[1], "prf")) : null;
      if (encryption == null || hash == null) {
        w.redFlagf("IPsec tunnel %s: unsupported phase1 proposal %s", name, proposal);
        continue;
      }
      for (int group : phase1.getDhGroupsEffective()) {
        Optional<DiffieHellmanGroup> dhGroup = toDhGroup(group, w);
        if (dhGroup.isEmpty()) {
          continue;
        }
        String proposalName = String.format("%s~%s~%d", name, proposal, group);
        IkePhase1Proposal viProposal = new IkePhase1Proposal(proposalName);
        viProposal.setAuthenticationMethod(IkeAuthenticationMethod.PRE_SHARED_KEYS);
        viProposal.setEncryptionAlgorithm(encryption);
        viProposal.setHashingAlgorithm(hash);
        viProposal.setDiffieHellmanGroup(dhGroup.get());
        c.getIkePhase1Proposals().put(proposalName, viProposal);
        proposalNames.add(proposalName);
      }
    }

    IkePhase1Policy policy = new IkePhase1Policy(name);
    policy.setIkePhase1Proposals(proposalNames);
    policy.setIkePhase1Key(toKey(phase1.getPskSecret()));
    policy.setLocalInterface(source.getName());
    c.getIkePhase1Policies().put(name, policy);
    c.getIpsecPhase2Policies().put(name, phase2Policy.get());

    makePointToPoint(c.getAllInterfaces().get(name));

    c.getIpsecPeerConfigs()
        .put(
            name,
            IpsecStaticPeerConfig.builder()
                .setTunnelInterface(name)
                .setSourceInterface(source.getName())
                .setLocalAddress(localAddress)
                .setDestinationAddress(phase1.getRemoteGw())
                .setIkePhase1Policy(name)
                .setIpsecPolicy(name)
                .setPolicyAccessList(toPolicyAccessList(name, vc))
                .build());
  }

  /**
   * Returns the traffic matched by the phase2 selectors of a tunnel, in either direction: outbound
   * from source to destination subnet, and inbound the reverse.
   */
  private static @Nonnull IpAccessList toPolicyAccessList(String tunnel, FortiosConfiguration vc) {
    ImmutableList.Builder<AclLine> lines = ImmutableList.builder();
    for (IpsecPhase2Interface phase2 : vc.getIpsecPhase2Interfaces().values()) {
      if (!Objects.equals(phase2.getPhase1Name(), tunnel)) {
        continue;
      }
      IpSpace local = phase2.getSrcSubnetEffective().toIpSpace();
      IpSpace remote = phase2.getDstSubnetEffective().toIpSpace();
      lines.add(toPermitLine(local, remote), toPermitLine(remote, local));
    }
    return IpAccessList.builder()
        .setName(String.format("~IPSEC_SELECTORS~%s", tunnel))
        .setLines(lines.build())
        .build();
  }

  private static @Nonnull AclLine toPermitLine(IpSpace srcIps, IpSpace dstIps) {
    return ExprAclLine.accepting(
        new MatchHeaderSpace(HeaderSpace.builder().setSrcIps(srcIps).setDstIps(dstIps).build()));
  }

  /**
   * A tunnel is a point-to-point link, so its far end accepts whatever is sent into it. In Batfish
   * that takes proxy ARP, and an interface without any address sends no ARP replies.
   */
  private static void makePointToPoint(org.batfish.datamodel.Interface tunnel) {
    tunnel.setProxyArp(true);
    if (tunnel.getAllConcreteAddresses().isEmpty()) {
      tunnel.setAllAddresses(ImmutableList.of(LinkLocalAddress.of(LINK_LOCAL_IP)));
    }
  }

  private static @Nullable Ip toLocalAddress(IpsecPhase1Interface phase1, Interface source) {
    if (phase1.getLocalGw() != null && !phase1.getLocalGw().equals(Ip.ZERO)) {
      return phase1.getLocalGw();
    }
    ConcreteInterfaceAddress address = source.getIp();
    return address == null ? null : address.getIp();
  }

  /** Returns the policy combining the phase2 entries of a tunnel, or empty if there is none. */
  private static @Nonnull Optional<IpsecPhase2Policy> convertPhase2(
      String tunnel, FortiosConfiguration vc, Configuration c, Warnings w) {
    List<String> proposalNames = new ArrayList<>();
    ImmutableSet.Builder<DiffieHellmanGroup> pfsGroups = ImmutableSet.builder();
    for (IpsecPhase2Interface phase2 : vc.getIpsecPhase2Interfaces().values()) {
      if (!Objects.equals(phase2.getPhase1Name(), tunnel)) {
        continue;
      }
      // PFS is enabled by default.
      boolean pfs = firstNonNull(phase2.getPfs(), true);
      if (pfs) {
        phase2
            .getDhGroupsEffective()
            .forEach(group -> toDhGroup(group, w).ifPresent(pfsGroups::add));
      }
      for (String proposal : phase2.getProposalsEffective()) {
        Optional<IpsecPhase2Proposal> viProposal = toPhase2Proposal(phase2, proposal);
        if (viProposal.isEmpty()) {
          w.redFlagf("IPsec phase2 %s: unsupported proposal %s", phase2.getName(), proposal);
          continue;
        }
        String proposalName = String.format("%s~%s", phase2.getName(), proposal);
        c.getIpsecPhase2Proposals().put(proposalName, viProposal.get());
        proposalNames.add(proposalName);
      }
    }
    if (proposalNames.isEmpty()) {
      w.redFlagf("IPsec tunnel %s is not modeled: it has no usable phase2-interface", tunnel);
      return Optional.empty();
    }
    IpsecPhase2Policy policy = new IpsecPhase2Policy();
    policy.setProposals(ImmutableList.copyOf(proposalNames));
    policy.setPfsKeyGroups(pfsGroups.build());
    return Optional.of(policy);
  }

  private static @Nonnull Optional<IpsecPhase2Proposal> toPhase2Proposal(
      IpsecPhase2Interface phase2, String proposal) {
    String[] parts = proposal.split("-");
    EncryptionAlgorithm encryption = ENCRYPTION.get(parts[0]);
    if (encryption == null) {
      return Optional.empty();
    }
    IpsecPhase2Proposal viProposal = new IpsecPhase2Proposal();
    // GCM proposals authenticate themselves and name no hash.
    if (parts.length == 2) {
      IpsecAuthenticationAlgorithm hash = ESP_HASHES.get(parts[1]);
      if (hash == null) {
        return Optional.empty();
      }
      viProposal.setAuthenticationAlgorithm(hash);
    }
    viProposal.setEncryptionAlgorithm(encryption);
    viProposal.setProtocols(ImmutableSortedSet.of(IpsecProtocol.ESP));
    viProposal.setIpsecEncapsulationMode(
        firstNonNull(phase2.getEncapsulation(), IpsecEncapsulationMode.TUNNEL));
    return Optional.of(viProposal);
  }

  private static @Nonnull Optional<DiffieHellmanGroup> toDhGroup(int group, Warnings w) {
    try {
      return Optional.of(DiffieHellmanGroup.fromGroupNumber(group));
    } catch (BatfishException e) {
      w.redFlagf("Unsupported Diffie-Hellman group %d", group);
      return Optional.empty();
    }
  }

  private static @Nullable IkePhase1Key toKey(@Nullable String secret) {
    if (secret == null) {
      return null;
    }
    IkePhase1Key key = new IkePhase1Key();
    key.setKeyHash(secret);
    // show output hides the key as "*" or encrypts it, so it cannot be compared.
    key.setKeyType(
        secret.equals("*") || secret.startsWith("ENC ")
            ? IkeKeyType.PRE_SHARED_KEY_ENCRYPTED
            : IkeKeyType.PRE_SHARED_KEY_UNENCRYPTED);
    return key;
  }

  private FortiosIpsecConversions() {}
}
