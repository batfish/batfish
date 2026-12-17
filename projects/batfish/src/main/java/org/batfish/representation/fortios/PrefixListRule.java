package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Prefix;

/** FortiOS datamodel component containing prefix-list rule configuration */
public class PrefixListRule implements Serializable {
  public enum Action {
    DENY,
    PERMIT,
  }

  public static final Action DEFAULT_ACTION = Action.PERMIT;

  public @Nonnull String getNumber() {
    return _number;
  }

  public @Nullable Action getAction() {
    return _action;
  }

  public @Nonnull Action getActionEffective() {
    return firstNonNull(_action, DEFAULT_ACTION);
  }

  /** Minimum matched prefix length, or null if unset */
  public @Nullable Integer getGe() {
    return _ge;
  }

  /** Maximum matched prefix length, or null if unset */
  public @Nullable Integer getLe() {
    return _le;
  }

  /** Whether the rule is {@code set prefix any}, which matches every route */
  public boolean getAny() {
    return _any;
  }

  /** The prefix to match, or null if unset or {@link #getAny()} */
  public @Nullable Prefix getPrefix() {
    return _prefix;
  }

  public void setAction(Action action) {
    _action = action;
  }

  public void setGe(@Nullable Integer ge) {
    _ge = ge;
  }

  public void setLe(@Nullable Integer le) {
    _le = le;
  }

  public void setAny() {
    _any = true;
    _prefix = null;
  }

  public void setPrefix(Prefix prefix) {
    _any = false;
    _prefix = prefix;
  }

  public PrefixListRule(String number) {
    _number = number;
  }

  private final @Nonnull String _number;
  private @Nullable Action _action;
  private boolean _any;
  private @Nullable Integer _ge;
  private @Nullable Integer _le;
  private @Nullable Prefix _prefix;
}
