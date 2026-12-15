package io.github.jshughes.webhelp.cli;

import io.github.jshughes.webhelp.config.ConfigLoader;
import io.github.jshughes.webhelp.config.WebHelpConfig;
import io.github.jshughes.webhelp.core.WebHelpException;
import io.github.jshughes.webhelp.preview.StaticServer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/** {@code webhelp-classic preview}: serves generated output on http://127.0.0.1:PORT/. */
@Command(
    mixinStandardHelpOptions = true,
    name = "preview", description = "Serve a generated site locally for preview.")
public final class PreviewCommand implements Callable<Integer> {

  @Option(
      names = {"-o", "--output"},
      description = "Generated site directory (default: from config).")
  Path output;

  @Option(
      names = {"-c", "--config"},
      description = "Configuration file.")
  Path config;

  @Option(
      names = {"-p", "--port"},
      defaultValue = "8000",
      description = "Port on 127.0.0.1 (default: ${DEFAULT-VALUE}; 0 = any free port).")
  int port;

  @Override
  public Integer call() throws Exception {
    WebHelpConfig cfg = config == null ? ConfigLoader.defaults() : ConfigLoader.load(config);
    Path dir = output != null ? output : cfg.output;
    if (dir == null || !Files.isRegularFile(dir.resolve("index.html"))) {
      throw new WebHelpException("No generated site at " + dir + " (run 'generate' first)");
    }
    StaticServer server = new StaticServer(dir, port);
    server.start();
    System.out.println("Serving " + dir.toAbsolutePath() + " at " + server.uri());
    System.out.println("Press Ctrl+C to stop.");
    CountDownLatch done = new CountDownLatch(1);
    Runtime.getRuntime()
        .addShutdownHook(
            new Thread(
                () -> {
                  server.close();
                  done.countDown();
                }));
    done.await();
    return WebHelpClassic.OK;
  }
}
