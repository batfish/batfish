package org.batfish.vendor.sonic.grammar;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.google.auto.service.AutoService;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import java.util.Map;
import java.util.Set;
import org.batfish.common.BatfishException;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.grammar.frr.FrrCombinedParser;
import org.batfish.vendor.VendorConfiguration;
import org.batfish.vendor.VendorParseContext;
import org.batfish.vendor.VendorParser;
import org.batfish.vendor.sonic.grammar.SonicControlPlaneExtractor.SonicFileType;

/** Registers the parser for {@link ConfigurationFormat#SONIC} configurations. */
@AutoService(VendorParser.class)
public final class SonicVendorParser implements VendorParser {

  @Override
  public Set<ConfigurationFormat> getFormats() {
    return ImmutableSet.of(ConfigurationFormat.SONIC);
  }

  @Override
  public VendorConfiguration parse(VendorParseContext context) {
    Map<String, String> fileTexts = context.getFileTexts();
    Map<SonicFileType, String> sonicFileTypes =
        SonicControlPlaneExtractor.getSonicFileMap(fileTexts);

    String frrFilename = sonicFileTypes.get(SonicFileType.FRR_CONF); // frr file must exist
    FrrCombinedParser frrParser =
        new FrrCombinedParser(fileTexts.get(frrFilename), context.getSettings(), 1, 0);

    SonicControlPlaneExtractor extractor =
        new SonicControlPlaneExtractor(
            sonicFileTypes, fileTexts, context.getFileResults(), frrParser);

    try {
      extractor.processNonFrrFiles();
    } catch (JsonProcessingException exception) {
      throw new BatfishException("Error deserializing non-FRR file(s)", exception);
    }
    context.parseFile(frrFilename, frrParser, extractor);
    VendorConfiguration vc = extractor.getVendorConfiguration();
    vc.setFilename(frrFilename);
    vc.setSecondaryFilenames(
        fileTexts.keySet().stream()
            .filter(filename -> !filename.equals(frrFilename))
            .collect(ImmutableList.toImmutableList()));
    return vc;
  }
}
