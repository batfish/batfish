package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import com.google.common.collect.Range;
import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Ip;

/**
 * FortiOS datamodel component containing a virtual IP ({@code config firewall vip}). A policy whose
 * {@code dstaddr} is a virtual IP matches traffic sent to its external address (and, with port
 * forwarding, its external protocol and port).
 */
public final class Vip implements FortiosRenameableObject, Serializable {

  public enum Type {
    ACCESS_PROXY,
    DNS_TRANSLATION,
    FQDN,
    LOAD_BALANCE,
    SERVER_LOAD_BALANCE,
    STATIC_NAT,
  }

  public enum Protocol {
    ICMP,
    SCTP,
    TCP,
    UDP,
  }

  public static final String ANY_INTERFACE = "any";
  public static final Protocol DEFAULT_PROTOCOL = Protocol.TCP;
  public static final Type DEFAULT_TYPE = Type.STATIC_NAT;

  public Vip(String name, BatfishUUID uuid) {
    _name = name;
    _uuid = uuid;
  }

  @Override
  public @Nonnull String getName() {
    return _name;
  }

  @Override
  public @Nonnull BatfishUUID getBatfishUUID() {
    return _uuid;
  }

  @Override
  public void setName(String name) {
    _name = name;
  }

  public @Nullable Range<Ip> getExtIp() {
    return _extIp;
  }

  public @Nullable String getExtIntf() {
    return _extIntf;
  }

  public @Nullable IntegerSpace getExtPort() {
    return _extPort;
  }

  public boolean getPortForwardEffective() {
    return firstNonNull(_portForward, false);
  }

  public @Nonnull Protocol getProtocolEffective() {
    return firstNonNull(_protocol, DEFAULT_PROTOCOL);
  }

  public @Nonnull Type getTypeEffective() {
    return firstNonNull(_type, DEFAULT_TYPE);
  }

  public boolean getStatusEffective() {
    return firstNonNull(_status, true);
  }

  /** Whether {@code src-filter}, {@code srcintf-filter}, or {@code service} is configured. */
  public boolean getHasUnsupportedFilter() {
    return _hasUnsupportedFilter;
  }

  public void setExtIp(Range<Ip> extIp) {
    _extIp = extIp;
  }

  public void setExtIntf(String extIntf) {
    _extIntf = extIntf;
  }

  public void setExtPort(IntegerSpace extPort) {
    _extPort = extPort;
  }

  public void setHasUnsupportedFilter() {
    _hasUnsupportedFilter = true;
  }

  public void setPortForward(boolean portForward) {
    _portForward = portForward;
  }

  public void setProtocol(Protocol protocol) {
    _protocol = protocol;
  }

  public void setStatus(boolean status) {
    _status = status;
  }

  public void setType(Type type) {
    _type = type;
  }

  private @Nonnull String _name;
  private final @Nonnull BatfishUUID _uuid;
  private @Nullable Range<Ip> _extIp;
  private @Nullable String _extIntf;
  private @Nullable IntegerSpace _extPort;
  private boolean _hasUnsupportedFilter;
  private @Nullable Boolean _portForward;
  private @Nullable Protocol _protocol;
  private @Nullable Boolean _status;
  private @Nullable Type _type;
}
