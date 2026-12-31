package org.batfish.grammar.cisco;

import com.google.auto.service.AutoService;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Iterables;
import java.util.Map.Entry;
import java.util.Set;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.grammar.ControlPlaneExtractor;
import org.batfish.grammar.FileParseResult;
import org.batfish.vendor.VendorConfiguration;
import org.batfish.vendor.VendorParseContext;
import org.batfish.vendor.VendorParser;

/**
 * Registers the parser for {@link ConfigurationFormat#ARUBAOS}, {@link ConfigurationFormat#CADANT},
 * {@link ConfigurationFormat#CISCO_IOS}, {@link ConfigurationFormat#FORCE10}, {@link
 * ConfigurationFormat#FOUNDRY} configurations.
 */
@AutoService(VendorParser.class)
public final class CiscoVendorParser implements VendorParser {

  @Override
  public Set<ConfigurationFormat> getFormats() {
    return ImmutableSet.of(
        ConfigurationFormat.ARUBAOS,
        ConfigurationFormat.CADANT,
        ConfigurationFormat.CISCO_IOS,
        ConfigurationFormat.FORCE10,
        ConfigurationFormat.FOUNDRY);
  }

  @Override
  public VendorConfiguration parse(VendorParseContext context) {
    Entry<String, String> file = Iterables.getOnlyElement(context.getFileTexts().entrySet());
    String filename = file.getKey();
    String text = file.getValue();
    FileParseResult result = context.getFileResults().get(filename);
    CiscoCombinedParser parser = new CiscoCombinedParser(text, context.getSettings());
    ControlPlaneExtractor extractor =
        new CiscoControlPlaneExtractor(
            text, parser, context.getFormat(), result.getWarnings(), result.getSilentSyntax());
    context.parseFile(filename, parser, extractor);
    VendorConfiguration vc = extractor.getVendorConfiguration();
    vc.setFilename(filename);
    return vc;
  }
}
