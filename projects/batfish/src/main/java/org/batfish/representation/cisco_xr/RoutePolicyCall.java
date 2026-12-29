package org.batfish.representation.cisco_xr;

import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;

/** A use of a route-policy by name, with the arguments passed for its parameters, if any. */
@ParametersAreNonnullByDefault
public final class RoutePolicyCall implements Serializable {

  public RoutePolicyCall(String name, List<String> arguments, int line) {
    _name = name;
    _arguments = ImmutableList.copyOf(arguments);
    _line = line;
  }

  public @Nonnull String getName() {
    return _name;
  }

  public @Nonnull List<String> getArguments() {
    return _arguments;
  }

  /** The configuration line of this call. */
  public int getLine() {
    return _line;
  }

  /**
   * The name of the called policy with {@code arguments} bound to its parameters, e.g. {@code
   * NAME(ARG1,ARG2)}.
   */
  static @Nonnull String instanceName(String name, List<String> arguments) {
    return arguments.isEmpty() ? name : String.format("%s(%s)", name, String.join(",", arguments));
  }

  public @Nonnull String getInstanceName() {
    return instanceName(_name, _arguments);
  }

  private final @Nonnull String _name;
  private final @Nonnull List<String> _arguments;
  private final int _line;
}
