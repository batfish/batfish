package org.batfish.job;

import static com.google.common.base.MoreObjects.firstNonNull;
import static com.google.common.base.Preconditions.checkArgument;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Strings;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedSet;
import com.google.common.collect.Iterables;
import com.google.common.collect.Multimap;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.Comparator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.antlr.v4.runtime.ParserRuleContext;
import org.batfish.common.BatfishException;
import org.batfish.common.NetworkSnapshot;
import org.batfish.common.ParseTreeSentences;
import org.batfish.common.Warnings;
import org.batfish.common.WillNotCommitException;
import org.batfish.config.Settings;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.Names;
import org.batfish.datamodel.answers.ParseStatus;
import org.batfish.grammar.BatfishCombinedParser;
import org.batfish.grammar.BatfishParseException;
import org.batfish.grammar.ControlPlaneExtractor;
import org.batfish.grammar.FileParseResult;
import org.batfish.grammar.GrammarSettings;
import org.batfish.grammar.ParseTreePrettyPrinter;
import org.batfish.grammar.VendorConfigurationFormatDetector;
import org.batfish.grammar.flatvyos.FlatVyosCombinedParser;
import org.batfish.grammar.flatvyos.FlatVyosControlPlaneExtractor;
import org.batfish.grammar.iptables.IptablesCombinedParser;
import org.batfish.grammar.iptables.IptablesControlPlaneExtractor;
import org.batfish.grammar.mrv.MrvCombinedParser;
import org.batfish.grammar.mrv.MrvControlPlaneExtractor;
import org.batfish.grammar.silent_syntax.SilentSyntaxCollection;
import org.batfish.main.Batfish;
import org.batfish.representation.host.HostConfiguration;
import org.batfish.vendor.VendorConfiguration;
import org.batfish.vendor.VendorParseContext;
import org.batfish.vendor.VendorParser;
import org.batfish.vendor.VendorParsers;

@ParametersAreNonnullByDefault
public class ParseVendorConfigurationJob extends BatfishJob<ParseVendorConfigurationResult> {

  private static final Set<ConfigurationFormat> UNIMPLEMENTED_FORMATS =
      ImmutableSet.of(
          ConfigurationFormat.ALCATEL_AOS,
          ConfigurationFormat.BLADENETWORK,
          ConfigurationFormat.F5,
          ConfigurationFormat.IBM_BNT,
          ConfigurationFormat.JUNIPER_SWITCH,
          ConfigurationFormat.METAMAKO,
          ConfigurationFormat.MRV_COMMANDS,
          ConfigurationFormat.MSS,
          ConfigurationFormat.RUCKUS_ICX,
          ConfigurationFormat.UNSUPPORTED,
          ConfigurationFormat.VXWORKS);

  /** Information about duplicate hostnames is collected here */
  private final Multimap<String, String> _duplicateHostnames;

  private final @Nonnull Map<String, String> _fileTexts;

  /**
   * What type of files are expected, or {@link ConfigurationFormat#UNKNOWN} to detect dynamically.
   */
  private final ConfigurationFormat _expectedFormat;

  /**
   * Map from fileName (relative to the snapshot base) to its {@link FileParseResult} object, which
   * is populated as part of parsing.
   */
  private final @Nonnull Map<String, FileParseResult> _fileResults;

  final NetworkSnapshot _snapshot;

  /** Job-level (non-file-specific) warnings */
  private final @Nonnull Warnings _warnings;

  public ParseVendorConfigurationJob(
      Settings settings,
      NetworkSnapshot snapshot,
      Map<String, String> fileTexts,
      Warnings.Settings logSettings,
      ConfigurationFormat expectedFormat,
      Multimap<String, String> duplicateHostnames) {
    super(settings);
    checkArgument(!fileTexts.isEmpty(), "Set of file texts cannot be empty");
    _fileTexts = ImmutableMap.copyOf(fileTexts);
    _fileResults =
        _fileTexts.keySet().stream()
            .collect(
                ImmutableMap.toImmutableMap(
                    Function.identity(),
                    f ->
                        new FileParseResult(
                            new ParseTreeSentences(),
                            new SilentSyntaxCollection(),
                            new Warnings(logSettings))));
    _expectedFormat = expectedFormat;
    _duplicateHostnames = duplicateHostnames;
    _snapshot = snapshot;
    _warnings = new Warnings(logSettings);
  }

  private static final Pattern WHITESPACE_ONLY = Pattern.compile("^\\s*$");

  /**
   * Detects and returns the {@link ConfigurationFormat format} of the given text using the given
   * default format.
   */
  @VisibleForTesting
  static ConfigurationFormat detectFormat(
      Map<String, String> fileTexts, Settings settings, ConfigurationFormat format) {
    String fileText = String.join("\n", fileTexts.values());

    if (WHITESPACE_ONLY.matcher(fileText).matches()) {
      return ConfigurationFormat.EMPTY;
    }

    if (settings.ignoreFilesWithStrings().stream().anyMatch(fileText::contains)) {
      return ConfigurationFormat.IGNORED;
    }

    if (format == ConfigurationFormat.UNKNOWN) {
      return VendorConfigurationFormatDetector.identifyConfigurationFormat(fileText);
    }

    return format;
  }

  /**
   * Returns the {@link VendorConfiguration vendor configuration} based on the files in this job.
   *
   * <p>Expects that empty, ignored, unsupported, or format-unknown files have been removed ahead of
   * time.
   *
   * @throws BatfishException if the given file is for an unsupported or unhandled format
   */
  @SuppressWarnings("fallthrough")
  private VendorConfiguration parseFiles(ConfigurationFormat format) {
    VendorConfiguration vc;

    // fileText obtained after flattening some formats, used in fallthrough cases below
    String flattenedFileText = null;

    switch (format) {
      case HOST:
        {
          Entry<String, String> fileEntry = Iterables.getOnlyElement(_fileTexts.entrySet());
          String filename = fileEntry.getKey();
          String fileText = fileEntry.getValue();
          try {
            return HostConfiguration.fromJson(
                filename, fileText, _fileResults.get(filename).getWarnings());
          } catch (Exception e) {
            throw new BatfishException(
                String.format(
                    "Failed to create host config from file: '%s', with error: %s",
                    filename, e.getMessage()),
                e);
          }
        }

      case VYOS:
        {
          Entry<String, String> fileEntry = Iterables.getOnlyElement(_fileTexts.entrySet());
          String filename = fileEntry.getKey();
          String fileText = fileEntry.getValue();
          _fileResults
              .get(filename)
              .getWarnings()
              .pedantic(
                  String.format(
                      "Flattening: '%s' on-the-fly; line-numbers reported for this file will be"
                          + " spurious\n",
                      filename));
          flattenedFileText =
              Batfish.flatten(
                      fileText,
                      _logger,
                      _settings,
                      _fileResults.get(filename).getWarnings(),
                      ConfigurationFormat.VYOS,
                      VendorConfigurationFormatDetector.BATFISH_FLATTENED_VYOS_HEADER)
                  .getFlattenedConfigurationText();
          // fall through
        }
      case FLAT_VYOS:
        {
          Entry<String, String> fileEntry = Iterables.getOnlyElement(_fileTexts.entrySet());
          String filename = fileEntry.getKey();
          String fileText = firstNonNull(flattenedFileText, fileEntry.getValue());
          FlatVyosCombinedParser flatVyosParser = new FlatVyosCombinedParser(fileText, _settings);
          ControlPlaneExtractor extractor =
              new FlatVyosControlPlaneExtractor(
                  fileText,
                  flatVyosParser,
                  _fileResults.get(filename).getWarnings(),
                  _fileResults.get(filename).getSilentSyntax());
          parseFile(filename, flatVyosParser, extractor);
          vc = extractor.getVendorConfiguration();
          vc.setFilename(filename);
          break;
        }

      case IPTABLES:
        {
          Entry<String, String> fileEntry = Iterables.getOnlyElement(_fileTexts.entrySet());
          String filename = fileEntry.getKey();
          String fileText = fileEntry.getValue();
          IptablesCombinedParser iptablesParser = new IptablesCombinedParser(fileText, _settings);
          ControlPlaneExtractor extractor =
              new IptablesControlPlaneExtractor(
                  fileText,
                  iptablesParser,
                  _fileResults.get(filename).getWarnings(),
                  filename,
                  _fileResults.get(filename).getSilentSyntax());
          parseFile(filename, iptablesParser, extractor);
          vc = extractor.getVendorConfiguration();
          vc.setFilename(filename);
          break;
        }

      case MRV:
        {
          Entry<String, String> fileEntry = Iterables.getOnlyElement(_fileTexts.entrySet());
          String filename = fileEntry.getKey();
          String fileText = fileEntry.getValue();
          MrvCombinedParser mrvParser = new MrvCombinedParser(fileText, _settings);
          ControlPlaneExtractor extractor =
              new MrvControlPlaneExtractor(
                  fileText,
                  mrvParser,
                  _fileResults.get(filename).getWarnings(),
                  _fileResults.get(filename).getSilentSyntax());
          parseFile(filename, mrvParser, extractor);
          vc = extractor.getVendorConfiguration();
          vc.setFilename(filename);
          break;
        }

      default:
        {
          VendorParser vendorParser =
              VendorParsers.forFormat(format)
                  .orElseThrow(() ->
                      new BatfishException(
                          String.format(
                              "No parser for file format %s is on the classpath", format)));
          vc = vendorParser.parse(new ParseContext(format));
          break;
        }
    }

    vc.setVendor(format);
    if (Strings.isNullOrEmpty(vc.getHostname())) {
      _warnings.redFlagf("No hostname set in %s\n", jobFilenamesToString(_fileTexts.keySet()));
      String guessedHostname =
          Paths.get(vc.getFilename()) // use the primary file for guessing filename
              .getFileName()
              .toString()
              .toLowerCase()
              .replaceAll("\\.(cfg|conf)$", "");
      _logger.redflag(
          "\tNo hostname set! Guessing hostname from filename: '"
              + vc.getFilename()
              + "' ==> '"
              + guessedHostname
              + "'\n");
      vc.setHostname(guessedHostname);
    }
    return vc;
  }

  /** Gives a {@link VendorParser} this job's files and the means to parse them. */
  private final class ParseContext implements VendorParseContext {
    private final ConfigurationFormat _format;

    ParseContext(ConfigurationFormat format) {
      _format = format;
    }

    @Override
    public ConfigurationFormat getFormat() {
      return _format;
    }

    @Override
    public Map<String, String> getFileTexts() {
      return _fileTexts;
    }

    @Override
    public GrammarSettings getSettings() {
      return _settings;
    }

    @Override
    public Map<String, FileParseResult> getFileResults() {
      return _fileResults;
    }

    @Override
    public ParserRuleContext parse(BatfishCombinedParser<?, ?> parser) {
      return Batfish.parse(parser, _logger, _settings);
    }

    @Override
    public void parseFile(
        String filename, BatfishCombinedParser<?, ?> parser, ControlPlaneExtractor extractor) {
      ParseVendorConfigurationJob.this.parseFile(filename, parser, extractor);
    }
  }

  private void parseFile(
      String filename,
      BatfishCombinedParser<?, ?> combinedParser,
      ControlPlaneExtractor extractor) {
    ParserRuleContext tree;
    _logger.info("\tParsing...");
    tree = Batfish.parse(combinedParser, _logger, _settings);

    if (_settings.getPrintParseTree()) {
      _fileResults
          .get(filename)
          .setParseTreeSentences(
              ParseTreePrettyPrinter.getParseTreeSentences(
                  tree,
                  combinedParser,
                  _settings.getPrintParseTreeLineNums(),
                  extractor.implementedRuleNames()));
    }
    if (!combinedParser.getErrors().isEmpty()) {
      throw new BatfishException(
          String.format(
              "Configuration file(s): %s contains unrecognized lines:\n%s",
              _fileTexts.keySet(), String.join("\n", combinedParser.getErrors())));
    }

    try {
      _logger.info("\tPost-processing...");

      try {
        extractor.processParseTree(_snapshot, tree);
      } catch (BatfishParseException e) {
        _fileResults.get(filename).getWarnings().setErrorDetails(e.getErrorDetails());
        throw new BatfishException("Error processing parse tree", e);
      }

      _logger.info("OK\n");
    } finally {
      Batfish.logWarnings(_logger, _fileResults.get(filename).getWarnings());
    }
  }

  /**
   * Parses the given file and returns a {@link ParseResult} for this job.
   *
   * <p>The returned {@link ParseResult} will always have a valid {@link ParseStatus} for each file.
   * It may also contain a {@link ParseResult#getConfig() parsed vendor-specific configuration} or a
   * {@link ParseResult#getFailureCause() failure cause}.
   */
  public @Nonnull ParseResult parse() {
    ConfigurationFormat format = detectFormat(_fileTexts, _settings, _expectedFormat);

    String jobFiles = jobFilenamesToString(_fileTexts.keySet());
    // Handle specially some cases that will not produce a vendor configuration file.
    if (format == ConfigurationFormat.EMPTY) {
      _warnings.redFlagf("Empty file(s): %s\n", jobFiles);
      setParseStatus(ParseStatus.EMPTY);
      return new ParseResult(null, null, _fileResults, format, _warnings);
    } else if (format == ConfigurationFormat.IGNORED) {
      _warnings.redFlagf("Ignored file(s): %s\n", jobFiles);
      setParseStatus(ParseStatus.IGNORED);
      return new ParseResult(null, null, _fileResults, format, _warnings);
    } else if (format == ConfigurationFormat.UNKNOWN) {
      _warnings.redFlagf("Unable to detect format for file(s): %s\n", jobFiles);
      setParseStatus(ParseStatus.UNKNOWN);
      return new ParseResult(null, null, _fileResults, format, _warnings);
    } else if (UNIMPLEMENTED_FORMATS.contains(format)) {
      String unsupportedError =
          String.format(
              "Unsupported configuration format '%s' for file(s): %s\n", format, jobFiles);
      if (!_settings.ignoreUnsupported()) {
        setParseStatus(ParseStatus.FAILED);
        return new ParseResult(
            null, new BatfishException(unsupportedError), _fileResults, format, _warnings);
      }
      _warnings.redFlag(unsupportedError);
      setParseStatus(ParseStatus.UNSUPPORTED);
      return new ParseResult(null, null, _fileResults, format, _warnings);
    }

    try {
      // Actually parse the files.
      VendorConfiguration vc = parseFiles(format);
      setParseStatus(
          vc.getUnrecognized() ? ParseStatus.PARTIALLY_UNRECOGNIZED : ParseStatus.PASSED);
      return new ParseResult(vc, null, _fileResults, format, _warnings);
    } catch (WillNotCommitException e) {
      setParseStatus(ParseStatus.WILL_NOT_COMMIT);
      if (_settings.getHaltOnParseError()) {
        // Fail the job if we need to
        return new ParseResult(null, e, _fileResults, format, _warnings);
      }
      // Otherwise just generate a warning
      _warnings.redFlag(e.getMessage());
      return new ParseResult(null, null, _fileResults, format, _warnings);
    } catch (Exception e) {
      setParseStatus(ParseStatus.FAILED);
      return new ParseResult(
          null,
          new BatfishException(
              String.format("Error parsing configuration file(s): %s", _fileTexts.keySet()), e),
          _fileResults,
          format,
          _warnings);
    }
  }

  /** Sets the ParseStatus for files for which it is not already set. */
  private void setParseStatus(ParseStatus parseStatus) {
    _fileResults.forEach((filename, fileResult) -> {
      if (fileResult.getParseStatus() == null) {
        fileResult.setParseStatus(parseStatus);
      }
    });
  }

  public ParseVendorConfigurationResult fromResult(ParseResult result, long elapsed) {
    if (result.getConfig() != null) {
      return new ParseVendorConfigurationResult(
          elapsed,
          _logger.getHistory(),
          result.getFileResults(),
          result.getFormat(),
          result.getConfig(),
          result.getWarnings(),
          _duplicateHostnames);
    } else if (result.getFailureCause() != null) {
      return new ParseVendorConfigurationResult(
          elapsed,
          _logger.getHistory(),
          result.getFileResults(),
          result.getFormat(),
          result.getWarnings(),
          result.getFailureCause());
    } else {
      return new ParseVendorConfigurationResult(
          elapsed,
          _logger.getHistory(),
          result.getFileResults(),
          result.getFormat(),
          result.getWarnings());
    }
  }

  @Override
  public ParseVendorConfigurationResult call() {
    _logger.infof("Processing: %s\n", _fileTexts.keySet());
    long startTime = System.currentTimeMillis();
    ParseResult result = parse();
    return fromResult(result, System.currentTimeMillis() - startTime);
  }

  /**
   * Returns a map from file name to its text content. The map has one entry for each file that is
   * part of this parsing job.
   */
  public Map<String, String> getFileTexts() {
    return _fileTexts;
  }

  /** Returns a string, made up of filenames, used in warnings */
  static @Nonnull String jobFilenamesToString(Collection<String> filenames) {
    return filenames.size() == 1
        ? filenames.iterator().next() // backward-compatible, common case of one file
        : filenames.stream()
            .map(Names::escapeNameIfNeeded)
            .collect(ImmutableSortedSet.toImmutableSortedSet(Comparator.naturalOrder()))
            .toString();
  }
}
