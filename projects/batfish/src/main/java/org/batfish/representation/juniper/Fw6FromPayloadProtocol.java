package org.batfish.representation.juniper;

import javax.annotation.Nonnull;
import org.batfish.datamodel.IpProtocol;

/** {@code from payload-protocol} or {@code payload-protocol-except}. */
public record Fw6FromPayloadProtocol(@Nonnull IpProtocol protocol, boolean except)
    implements Fw6From {}
