package org.batfish.vendor.cisco_nxos.representation;

import static com.google.common.base.Preconditions.checkArgument;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.LineAction;

/** An {@link Ipv6AccessListLine} that matches a header and either permits or denies. */
public final class ActionIpv6AccessListLine extends Ipv6AccessListLine {

  public static final class Builder {

    private @Nullable LineAction _action;
    private @Nullable Integer _dscp;
    private @Nullable Ipv6AddressSpec _dstAddressSpec;
    private @Nullable Integer _flowLabel;
    private boolean _fragments;
    private @Nullable Layer4Options _l4Options;
    private boolean _log;
    private @Nullable IpProtocol _protocol;
    private @Nullable Ipv6AddressSpec _srcAddressSpec;
    private final long _line;
    private final @Nonnull String _text;

    private Builder(long line, String text) {
      _line = line;
      _text = text;
    }

    public @Nonnull ActionIpv6AccessListLine build() {
      checkArgument(_action != null, "Missing action");
      checkArgument(_dstAddressSpec != null, "Missing dstAddressSpec");
      checkArgument(_srcAddressSpec != null, "Missing srcAddressSpec");
      return new ActionIpv6AccessListLine(this);
    }

    public @Nonnull Builder setAction(@Nonnull LineAction action) {
      _action = action;
      return this;
    }

    public @Nonnull Builder setDscp(@Nullable Integer dscp) {
      _dscp = dscp;
      return this;
    }

    public @Nonnull Builder setDstAddressSpec(@Nonnull Ipv6AddressSpec dstAddressSpec) {
      _dstAddressSpec = dstAddressSpec;
      return this;
    }

    public @Nonnull Builder setFlowLabel(@Nullable Integer flowLabel) {
      _flowLabel = flowLabel;
      return this;
    }

    public @Nonnull Builder setFragments(boolean fragments) {
      _fragments = fragments;
      return this;
    }

    public @Nonnull Builder setL4Options(@Nullable Layer4Options l4Options) {
      _l4Options = l4Options;
      return this;
    }

    public @Nonnull Builder setLog(boolean log) {
      _log = log;
      return this;
    }

    public @Nonnull Builder setProtocol(@Nullable IpProtocol protocol) {
      _protocol = protocol;
      return this;
    }

    public @Nonnull Builder setSrcAddressSpec(@Nonnull Ipv6AddressSpec srcAddressSpec) {
      _srcAddressSpec = srcAddressSpec;
      return this;
    }
  }

  public static @Nonnull Builder builder(long line, String text) {
    return new Builder(line, text);
  }

  private ActionIpv6AccessListLine(Builder builder) {
    super(builder._line, builder._text);
    _action = builder._action;
    _dscp = builder._dscp;
    _dstAddressSpec = builder._dstAddressSpec;
    _flowLabel = builder._flowLabel;
    _fragments = builder._fragments;
    _l4Options = builder._l4Options;
    _log = builder._log;
    _protocol = builder._protocol;
    _srcAddressSpec = builder._srcAddressSpec;
  }

  public @Nonnull LineAction getAction() {
    return _action;
  }

  public @Nullable Integer getDscp() {
    return _dscp;
  }

  public @Nonnull Ipv6AddressSpec getDstAddressSpec() {
    return _dstAddressSpec;
  }

  public @Nullable Integer getFlowLabel() {
    return _flowLabel;
  }

  public boolean getFragments() {
    return _fragments;
  }

  public @Nullable Layer4Options getL4Options() {
    return _l4Options;
  }

  public boolean getLog() {
    return _log;
  }

  /** The protocol matched by this line, or {@code null} if it matches any protocol. */
  public @Nullable IpProtocol getProtocol() {
    return _protocol;
  }

  public @Nonnull Ipv6AddressSpec getSrcAddressSpec() {
    return _srcAddressSpec;
  }

  private final @Nonnull LineAction _action;
  private final @Nullable Integer _dscp;
  private final @Nonnull Ipv6AddressSpec _dstAddressSpec;
  private final @Nullable Integer _flowLabel;
  private final boolean _fragments;
  private final @Nullable Layer4Options _l4Options;
  private final boolean _log;
  private final @Nullable IpProtocol _protocol;
  private final @Nonnull Ipv6AddressSpec _srcAddressSpec;
}
