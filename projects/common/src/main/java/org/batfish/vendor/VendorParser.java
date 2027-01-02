package org.batfish.vendor;

import java.util.Set;
import java.util.function.Function;
import javax.annotation.Nullable;
import org.antlr.v4.runtime.ParserRuleContext;
import org.batfish.common.Warnings;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.grammar.BatfishCombinedParser;
import org.batfish.grammar.GrammarSettings;
import org.batfish.grammar.flattener.Flattener;
import org.batfish.grammar.flattener.FlattenerLineMap;

/**
 * Parses configurations in the {@link ConfigurationFormat formats} of one vendor.
 *
 * <p>Batfish finds implementations with {@link java.util.ServiceLoader}, through {@link
 * VendorParsers}. Its core therefore does not depend on any vendor, and a vendor is available
 * exactly when the library holding its {@link VendorParser} is on the classpath. To register an
 * implementation, annotate it with {@code @AutoService(VendorParser.class)}.
 */
public interface VendorParser {

  /** The formats this parser handles. Each format has at most one parser on the classpath. */
  Set<ConfigurationFormat> getFormats();

  /**
   * Parses the files of {@code context}, which are in one of {@link #getFormats()}, and returns the
   * configuration they describe with its {@link VendorConfiguration#getFilename() filename} set.
   */
  VendorConfiguration parse(VendorParseContext context);

  /**
   * Flattens {@code text}, a configuration in hierarchical {@code format}. Returns {@code null} if
   * {@code format} is not hierarchical.
   *
   * @param parse runs a parser and returns its parse tree, throwing if the text does not parse
   */
  default @Nullable Flattener flatten(
      ConfigurationFormat format,
      String text,
      GrammarSettings settings,
      Warnings warnings,
      Function<BatfishCombinedParser<?, ?>, ParserRuleContext> parse) {
    return null;
  }

  /**
   * Returns what is needed to preprocess {@code flatText}, a flat configuration in {@code format},
   * or {@code null} if this vendor does not preprocess configurations.
   */
  default @Nullable VendorPreprocess preprocess(
      ConfigurationFormat format,
      String flatText,
      GrammarSettings settings,
      @Nullable FlattenerLineMap lineMap,
      Warnings warnings) {
    return null;
  }
}
