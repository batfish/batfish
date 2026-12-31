package org.batfish.vendor;

import org.batfish.grammar.BatfishCombinedParser;
import org.batfish.grammar.PreprocessExtractor;

/** The parser and extractor with which to preprocess one flat configuration. */
public final class VendorPreprocess {
  private final BatfishCombinedParser<?, ?> _parser;
  private final PreprocessExtractor _extractor;

  public VendorPreprocess(BatfishCombinedParser<?, ?> parser, PreprocessExtractor extractor) {
    _parser = parser;
    _extractor = extractor;
  }

  public BatfishCombinedParser<?, ?> getParser() {
    return _parser;
  }

  public PreprocessExtractor getExtractor() {
    return _extractor;
  }
}
