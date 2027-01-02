package org.batfish.representation.juniper;

import java.io.Serializable;

/**
 * A match of a term of a {@code family inet6} firewall filter or of a security policy that only has
 * an IPv6 form. These are not converted.
 */
public interface Fw6From extends Serializable {}
