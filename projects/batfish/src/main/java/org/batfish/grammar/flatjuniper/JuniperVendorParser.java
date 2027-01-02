package org.batfish.grammar.flatjuniper;

import com.google.auto.service.AutoService;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Iterables;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.Function;
import javax.annotation.Nullable;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.tree.ParseTreeWalker;
import org.batfish.common.BatfishException;
import org.batfish.common.Warnings;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.grammar.BatfishCombinedParser;
import org.batfish.grammar.BatfishParseException;
import org.batfish.grammar.BatfishParseTreeWalker;
import org.batfish.grammar.ControlPlaneExtractor;
import org.batfish.grammar.FileParseResult;
import org.batfish.grammar.GrammarSettings;
import org.batfish.grammar.VendorConfigurationFormatDetector;
import org.batfish.grammar.flattener.Flattener;
import org.batfish.grammar.flattener.FlattenerLineMap;
import org.batfish.grammar.juniper.JuniperCombinedParser;
import org.batfish.grammar.juniper.JuniperFlattener;
import org.batfish.vendor.VendorConfiguration;
import org.batfish.vendor.VendorParseContext;
import org.batfish.vendor.VendorParser;
import org.batfish.vendor.VendorPreprocess;

/**
 * Registers the parser for {@link ConfigurationFormat#JUNIPER} and {@link
 * ConfigurationFormat#FLAT_JUNIPER} configurations.
 */
@AutoService(VendorParser.class)
public final class JuniperVendorParser implements VendorParser {

  @Override
  public Set<ConfigurationFormat> getFormats() {
    return ImmutableSet.of(ConfigurationFormat.JUNIPER, ConfigurationFormat.FLAT_JUNIPER);
  }

  @Override
  public VendorConfiguration parse(VendorParseContext context) {
    Entry<String, String> file = Iterables.getOnlyElement(context.getFileTexts().entrySet());
    String filename = file.getKey();
    String text = file.getValue();
    FileParseResult result = context.getFileResults().get(filename);
    FlattenerLineMap lineMap = null;
    if (context.getFormat() == ConfigurationFormat.JUNIPER) {
      try {
        Flattener flattener =
            flatten(
                ConfigurationFormat.JUNIPER,
                text,
                context.getSettings(),
                result.getWarnings(),
                context::parse);
        text = flattener.getFlattenedConfigurationText();
        lineMap = flattener.getOriginalLineMap();
      } catch (BatfishException e) {
        throw new BatfishException(
            String.format("Error flattening configuration file: '%s'", filename), e);
      }
    }
    FlatJuniperCombinedParser parser =
        new FlatJuniperCombinedParser(text, context.getSettings(), lineMap);
    ControlPlaneExtractor extractor =
        new FlatJuniperControlPlaneExtractor(
            text, parser, result.getWarnings(), result.getSilentSyntax());
    context.parseFile(filename, parser, extractor);
    VendorConfiguration vc = extractor.getVendorConfiguration();
    vc.setFilename(filename);
    return vc;
  }

  @Override
  public @Nullable Flattener flatten(
      ConfigurationFormat format,
      String text,
      GrammarSettings settings,
      Warnings warnings,
      Function<BatfishCombinedParser<?, ?>, ParserRuleContext> parse) {
    if (format != ConfigurationFormat.JUNIPER) {
      return null;
    }
    JuniperCombinedParser parser = new JuniperCombinedParser(text, settings);
    ParserRuleContext tree = parse.apply(parser);
    JuniperFlattener flattener =
        new JuniperFlattener(
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER, text);
    ParseTreeWalker walker = new BatfishParseTreeWalker(parser);
    try {
      walker.walk(flattener, tree);
    } catch (BatfishParseException e) {
      warnings.setErrorDetails(e.getErrorDetails());
      throw new BatfishException(
          String.format("Error flattening %s config", format.getVendorString()), e);
    }
    return flattener;
  }

  @Override
  public VendorPreprocess preprocess(
      ConfigurationFormat format,
      String flatText,
      GrammarSettings settings,
      @Nullable FlattenerLineMap lineMap,
      Warnings warnings) {
    FlatJuniperCombinedParser parser = new FlatJuniperCombinedParser(flatText, settings, lineMap);
    return new VendorPreprocess(parser, new PreprocessJuniperExtractor(parser, warnings));
  }
}
