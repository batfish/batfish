package org.batfish.grammar.f5_bigip_structured;

import com.google.auto.service.AutoService;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Iterables;
import java.util.Map.Entry;
import java.util.Set;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.grammar.ControlPlaneExtractor;
import org.batfish.grammar.FileParseResult;
import org.batfish.grammar.GrammarSettings;
import org.batfish.vendor.VendorConfiguration;
import org.batfish.vendor.VendorParseContext;
import org.batfish.vendor.VendorParser;

/** Registers the parser for {@link ConfigurationFormat#F5_BIGIP_STRUCTURED} configurations. */
@AutoService(VendorParser.class)
public final class F5BigipStructuredVendorParser implements VendorParser {

  @Override
  public Set<ConfigurationFormat> getFormats() {
    return ImmutableSet.of(ConfigurationFormat.F5_BIGIP_STRUCTURED);
  }

  @Override
  public VendorConfiguration parse(VendorParseContext context) {
    Entry<String, String> file = Iterables.getOnlyElement(context.getFileTexts().entrySet());
    String filename = file.getKey();
    String text = file.getValue();
    FileParseResult result = context.getFileResults().get(filename);
    GrammarSettings settings = context.getSettings();
    F5BigipStructuredCombinedParser parser = new F5BigipStructuredCombinedParser(text, settings);
    ControlPlaneExtractor extractor =
        new F5BigipStructuredControlPlaneExtractor(
            text,
            parser,
            result.getWarnings(),
            filename,
            settings.getPrintParseTree() ? result::getParseTreeSentences : null,
            settings.getPrintParseTreeLineNums(),
            result.getSilentSyntax());
    context.parseFile(filename, parser, extractor);
    VendorConfiguration vc = extractor.getVendorConfiguration();
    vc.setFilename(filename);
    return vc;
  }
}
