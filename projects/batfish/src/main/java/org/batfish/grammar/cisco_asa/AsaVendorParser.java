package org.batfish.grammar.cisco_asa;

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

/** Registers the parser for {@link ConfigurationFormat#CISCO_ASA} configurations. */
@AutoService(VendorParser.class)
public final class AsaVendorParser implements VendorParser {

  @Override
  public Set<ConfigurationFormat> getFormats() {
    return ImmutableSet.of(ConfigurationFormat.CISCO_ASA);
  }

  @Override
  public VendorConfiguration parse(VendorParseContext context) {
    Entry<String, String> file = Iterables.getOnlyElement(context.getFileTexts().entrySet());
    String filename = file.getKey();
    String text = file.getValue();
    FileParseResult result = context.getFileResults().get(filename);
    AsaCombinedParser parser = new AsaCombinedParser(text, context.getSettings());
    ControlPlaneExtractor extractor =
        new AsaControlPlaneExtractor(text, parser, result.getWarnings(), result.getSilentSyntax());
    context.parseFile(filename, parser, extractor);
    VendorConfiguration vc = extractor.getVendorConfiguration();
    vc.setFilename(filename);
    return vc;
  }
}
