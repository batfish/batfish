package org.batfish.representation.cisco_asa;

import java.io.Serializable;
import java.util.Objects;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.IpProtocol;

/**
 * The port translation of a static object NAT: {@code service <protocol> <real port> <mapped
 * port>}. The NAT applies only to traffic of this protocol whose port on the translated host is the
 * real port (inside-to-outside) or the mapped port (outside-to-inside).
 */
@ParametersAreNonnullByDefault
public final class AsaNatService implements Serializable {

  private final IpProtocol _protocol;
  private final int _realPort;
  private final int _mappedPort;

  public AsaNatService(IpProtocol protocol, int realPort, int mappedPort) {
    _protocol = protocol;
    _realPort = realPort;
    _mappedPort = mappedPort;
  }

  public IpProtocol getProtocol() {
    return _protocol;
  }

  public int getRealPort() {
    return _realPort;
  }

  public int getMappedPort() {
    return _mappedPort;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof AsaNatService other)) {
      return false;
    }
    return _protocol == other._protocol
        && _realPort == other._realPort
        && _mappedPort == other._mappedPort;
  }

  @Override
  public int hashCode() {
    return Objects.hash(_protocol.ordinal(), _realPort, _mappedPort);
  }
}
