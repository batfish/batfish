package org.batfish.representation.juniper;

import javax.annotation.Nonnull;
import org.batfish.datamodel.IpProtocol;

/** {@code from next-header} or {@code next-header-except}: the first Next Header field. */
public record Fw6FromNextHeader(@Nonnull IpProtocol protocol, boolean except) implements Fw6From {}
