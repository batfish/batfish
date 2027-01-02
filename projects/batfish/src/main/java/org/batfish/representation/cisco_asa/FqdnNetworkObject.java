package org.batfish.representation.cisco_asa;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.EmptyIpSpace;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpSpace;

/** Represents a network object that contains an FQDN */
@ParametersAreNonnullByDefault
public final class FqdnNetworkObject implements Serializable, NetworkObject {

  /** The family of addresses that the domain name resolves to. */
  public enum AddressFamily {
    IPV4,
    IPV6
  }

  private final @Nonnull AddressFamily _addressFamily;
  private final @Nonnull String _domainName;
  private NetworkObjectInfo _info;

  public FqdnNetworkObject(String domainName, AddressFamily addressFamily) {
    _domainName = domainName;
    _addressFamily = addressFamily;
  }

  public @Nonnull AddressFamily getAddressFamily() {
    return _addressFamily;
  }

  public @Nonnull String getDomainName() {
    return _domainName;
  }

  @Override
  public String getDescription() {
    return _info.getDescription();
  }

  @Override
  public Ip getEnd() {
    return null;
  }

  @Override
  public String getName() {
    return _info.getName();
  }

  @Override
  public Ip getStart() {
    return null;
  }

  @Override
  public void setInfo(NetworkObjectInfo info) {
    _info = info;
  }

  @Override
  public IpSpace toIpSpace() {
    return EmptyIpSpace.INSTANCE;
  }
}
