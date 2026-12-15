package io.github.jshughes.webhelp.preview;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StaticServerTest {
  @TempDir Path tmp;

  @Test
  void servesFilesAndRefusesTraversal() throws Exception {
    Path site = Files.createDirectories(tmp.resolve("site"));
    Files.writeString(site.resolve("index.html"), "<p>hi</p>");
    Files.writeString(tmp.resolve("secret.txt"), "secret");
    try (StaticServer server = new StaticServer(site, 0)) {
      server.start();
      HttpClient c = HttpClient.newHttpClient();
      HttpResponse<String> ok =
          c.send(HttpRequest.newBuilder(server.uri()).build(), HttpResponse.BodyHandlers.ofString());
      assertThat(ok.statusCode()).isEqualTo(200);
      assertThat(ok.body()).contains("hi");
      assertThat(ok.headers().firstValue("Content-Type").orElse("")).startsWith("text/html");

      // Raw request so the HTTP client cannot normalise the traversal away.
      try (Socket s = new Socket("127.0.0.1", server.port())) {
        s.getOutputStream()
            .write(
                "GET /%2e%2e/secret.txt HTTP/1.1\r\nHost: x\r\nConnection: close\r\n\r\n"
                    .getBytes(StandardCharsets.US_ASCII));
        String resp = new String(s.getInputStream().readAllBytes(), StandardCharsets.US_ASCII);
        assertThat(resp).startsWith("HTTP/1.1 403").doesNotContain("secret");
      }
      HttpResponse<String> missing =
          c.send(
              HttpRequest.newBuilder(URI.create(server.uri() + "nope.html")).build(),
              HttpResponse.BodyHandlers.ofString());
      assertThat(missing.statusCode()).isEqualTo(404);
    }
  }
}
