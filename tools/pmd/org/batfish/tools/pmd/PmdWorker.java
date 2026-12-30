package org.batfish.tools.pmd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.MappingIterator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.sourceforge.pmd.PMDConfiguration;
import net.sourceforge.pmd.PmdAnalysis;
import net.sourceforge.pmd.lang.rule.RulePriority;
import net.sourceforge.pmd.reporting.ReportStats;

/**
 * Runs PMD over one library per request, as a Bazel multiplex persistent worker.
 *
 * <p>Most of the cost of a PMD run on a small library is starting the JVM and loading PMD, so
 * {@code pmd_aspect} in {@code //skylark:pmd.bzl} sends its analyses to a long-lived instance of
 * this class. When Bazel does not use workers for the action, it runs this class once per action
 * with the same arguments in a file named by an {@code @} argument.
 *
 * <p>The arguments of a request are {@code --ruleset}, {@code --sources}, {@code --aux-classpath},
 * and {@code --report}, each followed by its value. If PMD finds nothing wrong, the request
 * succeeds and leaves an empty report. Otherwise it fails, and its output is the violations and
 * errors followed by PMD's log.
 *
 * <p>Bazel compiles tools at Java 11, which is why this class uses neither records nor switch
 * expressions.
 */
public final class PmdWorker {

  /** The arguments of one request. */
  private static final class Request {
    final String _ruleset;
    final Path _sources;
    final String _auxClasspath;
    final Path _report;

    private Request(String ruleset, Path sources, String auxClasspath, Path report) {
      _ruleset = ruleset;
      _sources = sources;
      _auxClasspath = auxClasspath;
      _report = report;
    }

    static Request parse(List<String> args) {
      String ruleset = null;
      String sources = null;
      String auxClasspath = "";
      String report = null;
      if (args.size() % 2 != 0) {
        throw new IllegalArgumentException("Expected flag/value pairs, got: " + args);
      }
      for (int i = 0; i < args.size(); i += 2) {
        String flag = args.get(i);
        String value = args.get(i + 1);
        if (flag.equals("--ruleset")) {
          ruleset = value;
        } else if (flag.equals("--sources")) {
          sources = value;
        } else if (flag.equals("--aux-classpath")) {
          auxClasspath = value;
        } else if (flag.equals("--report")) {
          report = value;
        } else {
          throw new IllegalArgumentException("Unknown flag: " + flag);
        }
      }
      if (ruleset == null || sources == null || report == null) {
        throw new IllegalArgumentException(
            "--ruleset, --sources, and --report are required, got: " + args);
      }
      return new Request(ruleset, Path.of(sources), auxClasspath, Path.of(report));
    }
  }

  /**
   * Sends what a thread writes to the buffer that thread registered, or to a fallback stream if it
   * registered none. PMD logs to {@link System#err}, and requests run concurrently, so this keeps
   * the log of each request separate.
   */
  private static final class PerThreadOutput extends OutputStream {
    private final OutputStream _fallback;
    private final ThreadLocal<OutputStream> _target = new ThreadLocal<>();

    PerThreadOutput(OutputStream fallback) {
      _fallback = fallback;
    }

    void capture(OutputStream target) {
      _target.set(target);
    }

    void release() {
      _target.remove();
    }

    private OutputStream current() {
      OutputStream target = _target.get();
      return target != null ? target : _fallback;
    }

    @Override
    public void write(int b) throws IOException {
      current().write(b);
    }

    @Override
    public void write(byte[] b, int off, int len) throws IOException {
      current().write(b, off, len);
    }

    @Override
    public void flush() throws IOException {
      current().flush();
    }
  }

  @SuppressWarnings("PMD.CloseResource") // The process streams stay open.
  public static void main(String[] args) throws IOException, InterruptedException {
    PrintStream stdout = System.out;
    PrintStream stderr = System.err;
    PerThreadOutput log = new PerThreadOutput(stderr);
    System.setErr(new PrintStream(log, true, StandardCharsets.UTF_8));
    // In worker mode stdout carries the protocol, so nothing else may write to it.
    System.setOut(System.err);

    if (args.length == 1 && args[0].equals("--persistent_worker")) {
      serve(stdout, log);
      return;
    }
    List<String> expanded = new ArrayList<>();
    for (String arg : args) {
      if (arg.startsWith("@")) {
        expanded.addAll(Files.readAllLines(Path.of(arg.substring(1)), StandardCharsets.UTF_8));
      } else {
        expanded.add(arg);
      }
    }
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    int exitCode = handle(expanded, log, output);
    stderr.write(output.toByteArray(), 0, output.size());
    stderr.flush();
    System.exit(exitCode);
  }

  /** Answers work requests on stdin with work responses on {@code responses} until stdin closes. */
  @SuppressWarnings("PMD.CloseResource") // ExecutorService is not closeable in Java 11.
  private static void serve(PrintStream responses, PerThreadOutput log)
      throws IOException, InterruptedException {
    ObjectMapper mapper = new ObjectMapper();
    // Bazel bounds the number of requests in flight.
    ExecutorService executor = Executors.newCachedThreadPool();
    try (MappingIterator<JsonNode> requests =
        mapper.readerFor(JsonNode.class).readValues(System.in)) {
      while (requests.hasNext()) {
        JsonNode request = requests.next();
        if (request.path("cancel").asBoolean(false)) {
          continue;
        }
        List<String> args = new ArrayList<>();
        request.path("arguments").forEach(arg -> args.add(arg.asText()));
        int requestId = request.path("requestId").asInt(0);
        executor.execute(() -> {
          ByteArrayOutputStream output = new ByteArrayOutputStream();
          int exitCode = handle(args, log, output);
          ObjectNode response = mapper.createObjectNode();
          response.put("exitCode", exitCode);
          response.put("output", output.toString(StandardCharsets.UTF_8));
          response.put("requestId", requestId);
          synchronized (responses) {
            responses.println(response);
            responses.flush();
          }
        });
      }
    } finally {
      executor.shutdownNow();
    }
  }

  /**
   * Runs one request. Returns the exit code of the action and writes to {@code output} what Bazel
   * should print for it, which is nothing if PMD finds nothing wrong.
   */
  private static int handle(List<String> args, PerThreadOutput log, ByteArrayOutputStream output) {
    ByteArrayOutputStream pmdLog = new ByteArrayOutputStream();
    log.capture(pmdLog);
    try (PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8)) {
      try {
        Request request = Request.parse(args);
        String problems = analyze(request);
        System.err.flush();
        if (problems == null) {
          return 0;
        }
        out.print(Files.readString(request._report, StandardCharsets.UTF_8));
        out.print(problems);
      } catch (Exception | LinkageError e) {
        System.err.flush();
        e.printStackTrace(out);
      }
      out.write(pmdLog.toByteArray(), 0, pmdLog.size());
      return 1;
    } finally {
      log.release();
    }
  }

  /**
   * Analyzes the sources of {@code request} and writes PMD's text report. Returns a summary of what
   * is wrong, or {@code null} if nothing is, by the criteria under which PMD's command line exits
   * with a nonzero status.
   */
  private static String analyze(Request request) {
    PMDConfiguration config = new PMDConfiguration();
    config.setMinimumPriority(RulePriority.MEDIUM);
    config.addRuleSet(request._ruleset);
    config.setInputPathList(List.of(request._sources));
    config.prependAuxClasspath(request._auxClasspath);
    config.setIgnoreIncrementalAnalysis(true);
    // Analyze on the calling thread, where the log is captured.
    config.setThreads(0);
    config.setReportFormat("text");
    config.setReportFile(request._report);
    ReportStats stats;
    try (PmdAnalysis pmd = PmdAnalysis.create(config)) {
      stats = pmd.runAndReturnStats();
    }
    int errors = stats.getNumErrors() + config.getReporter().numErrors();
    if (stats.getNumViolations() == 0 && errors == 0) {
      return null;
    }
    return String.format(
        "PMD found %d violation(s) and %d error(s).%n", stats.getNumViolations(), errors);
  }

  private PmdWorker() {}
}
