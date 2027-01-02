package org.batfish.grammar.palo_alto;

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
import org.batfish.grammar.palo_alto_nested.PaloAltoNestedCombinedParser;
import org.batfish.grammar.palo_alto_nested.PaloAltoNestedFlattener;
import org.batfish.vendor.VendorConfiguration;
import org.batfish.vendor.VendorParseContext;
import org.batfish.vendor.VendorParser;
import org.batfish.vendor.VendorPreprocess;

/**
 * Registers the parser for {@link ConfigurationFormat#PALO_ALTO} and {@link
 * ConfigurationFormat#PALO_ALTO_NESTED} configurations.
 */
@AutoService(VendorParser.class)
public final class PaloAltoVendorParser implements VendorParser {

  @Override
  public Set<ConfigurationFormat> getFormats() {
    return ImmutableSet.of(ConfigurationFormat.PALO_ALTO, ConfigurationFormat.PALO_ALTO_NESTED);
  }

  @Override
  public VendorConfiguration parse(VendorParseContext context) {
    Entry<String, String> file = Iterables.getOnlyElement(context.getFileTexts().entrySet());
    String filename = file.getKey();
    String text = file.getValue();
    FileParseResult result = context.getFileResults().get(filename);
    FlattenerLineMap lineMap = null;
    if (context.getFormat() == ConfigurationFormat.PALO_ALTO_NESTED) {
      try {
        Flattener flattener =
            flatten(
                ConfigurationFormat.PALO_ALTO_NESTED,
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
    PaloAltoCombinedParser parser =
        new PaloAltoCombinedParser(text, context.getSettings(), lineMap);
    ControlPlaneExtractor extractor =
        new PaloAltoControlPlaneExtractor(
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
    if (format != ConfigurationFormat.PALO_ALTO_NESTED) {
      return null;
    }
    PaloAltoNestedCombinedParser parser = new PaloAltoNestedCombinedParser(text, settings);
    ParserRuleContext tree = parse.apply(parser);
    PaloAltoNestedFlattener flattener =
        new PaloAltoNestedFlattener(
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_PALO_ALTO_HEADER);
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
    PaloAltoCombinedParser parser = new PaloAltoCombinedParser(flatText, settings, lineMap);
    return new VendorPreprocess(parser, new PreprocessPaloAltoExtractor(parser, warnings));
  }
}
