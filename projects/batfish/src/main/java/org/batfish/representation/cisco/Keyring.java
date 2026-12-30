package org.batfish.representation.cisco;

import static org.batfish.datamodel.Interface.UNSET_LOCAL_INTERFACE;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpWildcard;

public class Keyring implements Serializable {

  private @Nullable Ip _localAddress;

  private @Nonnull String _localInterfaceName;

  private final Map<IpWildcard, String> _preSharedKeys;

  private final String _name;
  private @Nullable String _vrf;

  public Keyring(String name) {
    _name = name;
    _localInterfaceName = UNSET_LOCAL_INTERFACE;
    _preSharedKeys = new LinkedHashMap<>();
  }

  /** Pre-shared key hashes, by the remote peers that each is for. */
  public @Nonnull Map<IpWildcard, String> getPreSharedKeys() {
    return _preSharedKeys;
  }

  public @Nullable Ip getLocalAddress() {
    return _localAddress;
  }

  public String getLocalInterfaceName() {
    return _localInterfaceName;
  }

  public String getName() {
    return _name;
  }

  public void addPreSharedKey(IpWildcard remoteIdentity, String keyHash) {
    _preSharedKeys.put(remoteIdentity, keyHash);
  }

  public void setLocalAddress(Ip address) {
    _localAddress = address;
  }

  public void setLocalInterfaceName(@Nonnull String localInterfaceName) {
    _localInterfaceName = localInterfaceName;
  }

  public @Nullable String getVrf() {
    return _vrf;
  }

  public void setVrf(@Nullable String vrf) {
    _vrf = vrf;
  }
}
