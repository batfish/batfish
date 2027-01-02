package org.batfish.vendor.sonic.representation;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.Prefix6;

/**
 * Represents the settings of an ACL_RULE:
 * https://github.com/Azure/SONiC/wiki/Configuration#acl-and-mirroring
 */
public class AclRule implements Serializable {

  public enum PacketAction {
    DROP,
    ACCEPT,
    FORWARD
  }

  public @Nonnull Optional<Integer> getIpProtocol() {
    return Optional.ofNullable(_ipProtocol);
  }

  public @Nonnull Optional<Prefix> getDstIp() {
    return Optional.ofNullable(_dstIp);
  }

  public @Nonnull Optional<Prefix> getSrcIp() {
    return Optional.ofNullable(_srcIp);
  }

  public @Nonnull Optional<Prefix6> getDstIpv6() {
    return Optional.ofNullable(_dstIpv6);
  }

  public @Nonnull Optional<Prefix6> getSrcIpv6() {
    return Optional.ofNullable(_srcIpv6);
  }

  public @Nonnull Optional<Integer> getNextHeader() {
    return Optional.ofNullable(_nextHeader);
  }

  /** Whether the rule matches on a field of the IPv6 header. */
  public boolean hasIpv6Match() {
    return _srcIpv6 != null || _dstIpv6 != null || _nextHeader != null;
  }

  public @Nonnull Optional<Integer> getL4DstPort() {
    return Optional.ofNullable(_l4DstPort);
  }

  public @Nonnull Optional<Integer> getL4SrcPort() {
    return Optional.ofNullable(_l4SrcPort);
  }

  public @Nonnull Optional<Integer> getPriority() {
    return Optional.ofNullable(_priority);
  }

  public @Nonnull Optional<PacketAction> getPacketAction() {
    return Optional.ofNullable(_packetAction);
  }

  public @Nullable Integer getEtherType() {
    return _etherType;
  }

  private static final String PROP_IP_PROTOCOL = "IP_PROTOCOL";
  private static final String PROP_DST_IP = "DST_IP";
  private static final String PROP_SRC_IP = "SRC_IP";
  private static final String PROP_DST_IPV6 = "DST_IPV6";
  private static final String PROP_SRC_IPV6 = "SRC_IPV6";
  private static final String PROP_NEXT_HEADER = "NEXT_HEADER";
  private static final String PROP_L4_DST_PORT = "L4_DST_PORT";
  private static final String PROP_L4_SRC_PORT = "L4_SRC_PORT";
  private static final String PROP_PACKET_ACTION = "PACKET_ACTION";
  private static final String PROP_PRIORITY = "PRIORITY";
  private static final String PROP_ETHER_TYPE = "ETHER_TYPE";

  private final @Nullable Integer _ipProtocol;
  private final @Nullable Prefix _dstIp;
  private final @Nullable Prefix _srcIp;
  private final @Nullable Prefix6 _dstIpv6;
  private final @Nullable Prefix6 _srcIpv6;
  private final @Nullable Integer _nextHeader;
  private final @Nullable Integer _l4DstPort;
  private final @Nullable Integer _l4SrcPort;
  private final @Nullable Integer _priority;
  private final @Nullable PacketAction _packetAction;

  private final @Nullable Integer _etherType;

  @JsonCreator
  private static @Nonnull AclRule create(
      @JsonProperty(PROP_IP_PROTOCOL) @Nullable Integer ipProtocol,
      @JsonProperty(PROP_DST_IP) @Nullable Prefix dstIp,
      @JsonProperty(PROP_SRC_IP) @Nullable Prefix srcIp,
      @JsonProperty(PROP_DST_IPV6) @Nullable String dstIpv6,
      @JsonProperty(PROP_SRC_IPV6) @Nullable String srcIpv6,
      @JsonProperty(PROP_NEXT_HEADER) @Nullable Integer nextHeader,
      @JsonProperty(PROP_L4_DST_PORT) @Nullable Integer l4DstPort,
      @JsonProperty(PROP_L4_SRC_PORT) @Nullable Integer l4SrcPort,
      @JsonProperty(PROP_PRIORITY) @Nullable Integer priority,
      @JsonProperty(PROP_PACKET_ACTION) @Nullable PacketAction packetAction,
      @JsonProperty(PROP_ETHER_TYPE) @Nullable Integer etherType) {
    return AclRule.builder()
        .setIpProtocol(ipProtocol)
        .setDstIp(dstIp)
        .setSrcIp(srcIp)
        .setDstIpv6(dstIpv6 == null ? null : parseIpv6Match(dstIpv6))
        .setSrcIpv6(srcIpv6 == null ? null : parseIpv6Match(srcIpv6))
        .setNextHeader(nextHeader)
        .setL4DstPort(l4DstPort)
        .setL4SrcPort(l4SrcPort)
        .setPriority(priority)
        .setPacketAction(packetAction)
        .setEtherType(etherType)
        .build();
  }

  /** Parses an IPv6 prefix, or an address, which matches only itself. */
  private static @Nonnull Prefix6 parseIpv6Match(String text) {
    return text.contains("/") ? Prefix6.parse(text) : Prefix6.create(Ip6.parse(text), 128);
  }

  private AclRule(
      @Nullable Integer ipProtocol,
      @Nullable Prefix dstIp,
      @Nullable Prefix srcIp,
      @Nullable Prefix6 dstIpv6,
      @Nullable Prefix6 srcIpv6,
      @Nullable Integer nextHeader,
      @Nullable Integer l4DstPort,
      @Nullable Integer l4SrcPort,
      @Nullable Integer priority,
      @Nullable PacketAction packetAction,
      @Nullable Integer etherType) {
    _ipProtocol = ipProtocol;
    _dstIp = dstIp;
    _srcIp = srcIp;
    _dstIpv6 = dstIpv6;
    _srcIpv6 = srcIpv6;
    _nextHeader = nextHeader;
    _l4DstPort = l4DstPort;
    _l4SrcPort = l4SrcPort;
    _priority = priority;
    _packetAction = packetAction;
    _etherType = etherType;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof AclRule aclRule)) {
      return false;
    }
    return Objects.equals(_ipProtocol, aclRule._ipProtocol)
        && Objects.equals(_dstIp, aclRule._dstIp)
        && Objects.equals(_srcIp, aclRule._srcIp)
        && Objects.equals(_dstIpv6, aclRule._dstIpv6)
        && Objects.equals(_srcIpv6, aclRule._srcIpv6)
        && Objects.equals(_nextHeader, aclRule._nextHeader)
        && Objects.equals(_l4DstPort, aclRule._l4DstPort)
        && Objects.equals(_l4SrcPort, aclRule._l4SrcPort)
        && Objects.equals(_priority, aclRule._priority)
        && _packetAction == aclRule._packetAction
        && Objects.equals(_etherType, aclRule._etherType);
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        _ipProtocol,
        _dstIp,
        _srcIp,
        _dstIpv6,
        _srcIpv6,
        _nextHeader,
        _l4DstPort,
        _l4SrcPort,
        _priority,
        _packetAction == null ? null : _packetAction.ordinal(),
        _etherType);
  }

  public static @Nonnull Builder builder() {
    return new Builder();
  }

  public static final class Builder {
    private Integer _ipProtocol;
    private Prefix _dstIp;
    private Prefix _srcIp;
    private Prefix6 _dstIpv6;
    private Prefix6 _srcIpv6;
    private Integer _nextHeader;
    private Integer _l4DstPort;
    private Integer _l4SrcPort;
    private Integer _priority;
    private PacketAction _packetAction;
    private Integer _etherType;

    public @Nonnull Builder setIpProtocol(@Nullable Integer ipProtocol) {
      this._ipProtocol = ipProtocol;
      return this;
    }

    public @Nonnull Builder setDstIp(@Nullable Prefix dstIp) {
      this._dstIp = dstIp;
      return this;
    }

    public @Nonnull Builder setSrcIp(@Nullable Prefix srcIp) {
      this._srcIp = srcIp;
      return this;
    }

    public @Nonnull Builder setDstIpv6(@Nullable Prefix6 dstIpv6) {
      this._dstIpv6 = dstIpv6;
      return this;
    }

    public @Nonnull Builder setSrcIpv6(@Nullable Prefix6 srcIpv6) {
      this._srcIpv6 = srcIpv6;
      return this;
    }

    public @Nonnull Builder setNextHeader(@Nullable Integer nextHeader) {
      this._nextHeader = nextHeader;
      return this;
    }

    public @Nonnull Builder setL4DstPort(@Nullable Integer l4DstPort) {
      this._l4DstPort = l4DstPort;
      return this;
    }

    public @Nonnull Builder setL4SrcPort(@Nullable Integer l4SrcPort) {
      this._l4SrcPort = l4SrcPort;
      return this;
    }

    public @Nonnull Builder setPriority(@Nullable Integer priority) {
      this._priority = priority;
      return this;
    }

    public @Nonnull Builder setPacketAction(@Nullable PacketAction packetAction) {
      this._packetAction = packetAction;
      return this;
    }

    public @Nonnull Builder setEtherType(@Nullable Integer etherType) {
      this._etherType = etherType;
      return this;
    }

    public @Nonnull AclRule build() {
      return new AclRule(
          _ipProtocol,
          _dstIp,
          _srcIp,
          _dstIpv6,
          _srcIpv6,
          _nextHeader,
          _l4DstPort,
          _l4SrcPort,
          _priority,
          _packetAction,
          _etherType);
    }
  }
}
