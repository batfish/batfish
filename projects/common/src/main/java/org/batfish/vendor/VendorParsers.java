package org.batfish.vendor;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.Maps;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import org.batfish.datamodel.ConfigurationFormat;

/** The {@link VendorParser vendor parsers} on the classpath. */
public final class VendorParsers {

  /** Returns the parser for {@code format}, if a library that provides one is on the classpath. */
  public static Optional<VendorParser> forFormat(ConfigurationFormat format) {
    return Optional.ofNullable(Holder.BY_FORMAT.get(format));
  }

  /** Loads the parsers on first use. */
  private static final class Holder {
    static final Map<ConfigurationFormat, VendorParser> BY_FORMAT =
        byFormat(ServiceLoader.load(VendorParser.class, ClassLoader.getSystemClassLoader()));
  }

  /**
   * Returns {@code parsers} by the formats they handle.
   *
   * @throws IllegalStateException if two parsers handle the same format
   */
  @VisibleForTesting
  static Map<ConfigurationFormat, VendorParser> byFormat(Iterable<VendorParser> parsers) {
    Map<ConfigurationFormat, VendorParser> byFormat = new EnumMap<>(ConfigurationFormat.class);
    for (VendorParser parser : parsers) {
      for (ConfigurationFormat format : parser.getFormats()) {
        VendorParser other = byFormat.put(format, parser);
        if (other != null) {
          throw new IllegalStateException(
              String.format(
                  "Both %s and %s parse format %s",
                  other.getClass().getName(), parser.getClass().getName(), format));
        }
      }
    }
    return Maps.immutableEnumMap(byFormat);
  }

  private VendorParsers() {}
}
