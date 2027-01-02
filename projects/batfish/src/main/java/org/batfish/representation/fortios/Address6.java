package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.Prefix6;

/** FortiOS datamodel component containing IPv6 address ({@code firewall address6}) configuration */
public class Address6 extends AddrgrpMember implements Serializable {
  public enum Type {
    IPPREFIX,
    IPRANGE,
    // Only the type is stored
    DYNAMIC,
    FQDN,
    GEOGRAPHY,
    MAC,
    ROUTE_TAG,
    TEMPLATE,
  }

  public static final Type DEFAULT_TYPE = Type.IPPREFIX;
  public static final Prefix6 DEFAULT_IP6 = Prefix6.parse("::/0");

  public Address6(String name, BatfishUUID uuid) {
    _name = name;
    _uuid = uuid;
  }

  @Override
  public @Nonnull String getName() {
    return _name;
  }

  @Override
  public BatfishUUID getBatfishUUID() {
    return _uuid;
  }

  @Override
  public void setName(String name) {
    _name = name;
  }

  public @Nullable Type getType() {
    return _type;
  }

  public @Nonnull Type getTypeEffective() {
    return firstNonNull(_type, DEFAULT_TYPE);
  }

  /** The prefix of an address of type {@link Type#IPPREFIX}. */
  public @Nullable Prefix6 getIp6() {
    return _ip6;
  }

  public @Nonnull Prefix6 getIp6Effective() {
    return firstNonNull(_ip6, DEFAULT_IP6);
  }

  /** The first address of an address of type {@link Type#IPRANGE}. */
  public @Nullable Ip6 getStartIp() {
    return _startIp;
  }

  /** The last address of an address of type {@link Type#IPRANGE}. */
  public @Nullable Ip6 getEndIp() {
    return _endIp;
  }

  public void setType(Type type) {
    _type = type;
  }

  public void setIp6(Prefix6 ip6) {
    _ip6 = ip6;
  }

  public void setStartIp(Ip6 startIp) {
    _startIp = startIp;
  }

  public void setEndIp(Ip6 endIp) {
    _endIp = endIp;
  }

  private @Nonnull String _name;
  private final @Nonnull BatfishUUID _uuid;
  private @Nullable Type _type;
  private @Nullable Prefix6 _ip6;
  private @Nullable Ip6 _startIp;
  private @Nullable Ip6 _endIp;
}
