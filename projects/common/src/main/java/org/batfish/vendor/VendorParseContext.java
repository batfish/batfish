package org.batfish.vendor;

import java.util.Map;
import org.antlr.v4.runtime.ParserRuleContext;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.grammar.BatfishCombinedParser;
import org.batfish.grammar.ControlPlaneExtractor;
import org.batfish.grammar.FileParseResult;
import org.batfish.grammar.GrammarSettings;

/** What a {@link VendorParser} is given to parse the files of one configuration. */
public interface VendorParseContext {

  /** The format of the files, one of the parser's {@link VendorParser#getFormats() formats}. */
  ConfigurationFormat getFormat();

  /** The text of each file by name. Most formats have one file per configuration. */
  Map<String, String> getFileTexts();

  GrammarSettings getSettings();

  /** For each file by name, where its warnings, silent syntax, and parse tree are collected. */
  Map<String, FileParseResult> getFileResults();

  /** Runs {@code parser} and returns its parse tree. Throws if the text does not parse. */
  ParserRuleContext parse(BatfishCombinedParser<?, ?> parser);

  /**
   * Parses file {@code filename} with {@code parser}, records its parse tree if requested, and has
   * {@code extractor} process the tree. Throws if the text does not parse or cannot be processed.
   */
  void parseFile(
      String filename, BatfishCombinedParser<?, ?> parser, ControlPlaneExtractor extractor);
}
