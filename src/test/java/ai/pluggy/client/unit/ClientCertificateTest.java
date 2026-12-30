package ai.pluggy.client.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.pluggy.client.PluggyClient;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsExchange;
import com.sun.net.httpserver.HttpsParameters;
import com.sun.net.httpserver.HttpsServer;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Real TLS handshakes against a loopback server that asks for a certificate, like Pluggy's. */
class ClientCertificateTest {

  private static final String PASSWORD = "dummy-password";
  private static final String TRUST_STORE = "javax.net.ssl.trustStore";
  private static final String TRUST_STORE_PASSWORD = "javax.net.ssl.trustStorePassword";

  @TempDir
  static Path dir;
  private static String originalTrustStore;
  private static String originalTrustStorePassword;
  private static HttpsServer server;
  private static KeyStore client;
  private static KeyStore otherClient;
  /** "route certificate", in arrival order; the certificate is null when none was presented. */
  private static final List<String> seen = new CopyOnWriteArrayList<>();

  @BeforeAll
  static void startServer() throws Exception {
    KeyStore serverPair = createPair("localhost");
    client = createPair("client");
    otherClient = createPair("other-client");

    originalTrustStore = System.getProperty(TRUST_STORE);
    originalTrustStorePassword = System.getProperty(TRUST_STORE_PASSWORD);
    System.setProperty(TRUST_STORE, dir.resolve("localhost.jks").toString());
    System.setProperty(TRUST_STORE_PASSWORD, PASSWORD);

    KeyManagerFactory keys =
      KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
    keys.init(serverPair, PASSWORD.toCharArray());
    SSLContext context = SSLContext.getInstance("TLS");
    context.init(keys.getKeyManagers(), new TrustManager[]{new AcceptAnyClient()}, null);

    server = HttpsServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.setHttpsConfigurator(new HttpsConfigurator(context) {
      @Override
      public void configure(HttpsParameters parameters) {
        SSLParameters ssl = getSSLContext().getDefaultSSLParameters();
        ssl.setWantClientAuth(true);
        parameters.setSSLParameters(ssl);
      }
    });
    server.createContext("/", exchange -> {
      String route = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();
      seen.add(route + " " + presentedSubject((HttpsExchange) exchange));
      String body = route.equals("POST /auth")
        ? "{\"apiKey\":\"" + FakePluggyServer.jwt("key", FakePluggyServer.FAR_FUTURE) + "\"}"
        : "{}";
      byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().set("Content-Type", "application/json");
      exchange.sendResponseHeaders(200, bytes.length);
      try (OutputStream output = exchange.getResponseBody()) {
        output.write(bytes);
      }
    });
    server.start();
  }

  @AfterAll
  static void stopServer() {
    restore(TRUST_STORE, originalTrustStore);
    restore(TRUST_STORE_PASSWORD, originalTrustStorePassword);
    if (server != null) {
      server.stop(0);
    }
  }

  @BeforeEach
  void clearSeen() {
    seen.clear();
  }

  @Test
  void presentsTheCertificateOnAuthAndOnTheRequestsThatFollow() throws Exception {
    PluggyClient pluggyClient = PluggyClient.builder()
      .clientIdAndSecret("dummy-id", "dummy-secret")
      .clientCertificate(certificatePem(client), privateKeyPem(client))
      .baseUrl(serverUrl())
      .build();

    pluggyClient.service().getConnector(1).execute();

    assertEquals(Arrays.asList("POST /auth CN=client", "GET /connectors/1 CN=client"), seen);
  }

  @Test
  void presentsNoCertificateWhenNoneIsConfigured() throws Exception {
    PluggyClient.PluggyClientBuilder builder = PluggyClient.builder()
      .clientIdAndSecret("dummy-id", "dummy-secret")
      .baseUrl(serverUrl());
    trustTestServer(builder);

    builder.build().service().getConnector(1).execute();

    assertEquals(Arrays.asList("POST /auth null", "GET /connectors/1 null"), seen);
  }

  @Test
  void callsTheMtlsHostByDefault() throws Exception {
    PluggyClient pluggyClient = PluggyClient.builder()
      .clientIdAndSecret("dummy-id", "dummy-secret")
      .clientCertificate(certificatePem(client), privateKeyPem(client))
      .build();

    assertEquals("https://matls-api.pluggy.ai", pluggyClient.getBaseUrl());
  }

  @Test
  void rejectsTheKeyOfAnotherCertificate() throws Exception {
    String certificate = certificatePem(client);
    String otherKey = privateKeyPem(otherClient);

    IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
      () -> PluggyClient.builder().clientCertificate(certificate, otherKey));

    assertTrue(error.getMessage().contains("not the one"));
  }

  @Test
  void explainsHowToConvertAnUnsupportedKeyWithoutRevealingIt() throws Exception {
    String certificate = certificatePem(client);
    String pkcs1 = privateKeyPem(client).replace("PRIVATE KEY", "RSA PRIVATE KEY");

    IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
      () -> PluggyClient.builder().clientCertificate(certificate, pkcs1));

    assertTrue(error.getMessage().contains("openssl pkcs8"));
    assertFalse(error.getMessage().contains(pkcs1.split("\\R")[1]));
  }

  @Test
  void rejectsSomethingThatIsNotACertificate() throws Exception {
    String key = privateKeyPem(client);

    assertThrows(IllegalArgumentException.class,
      () -> PluggyClient.builder().clientCertificate("not a certificate", key));
  }

  private static String serverUrl() {
    return "https://localhost:" + server.getAddress().getPort();
  }

  private static String presentedSubject(HttpsExchange exchange) {
    try {
      Certificate[] presented = exchange.getSSLSession().getPeerCertificates();
      return ((X509Certificate) presented[0]).getSubjectX500Principal().getName();
    } catch (SSLPeerUnverifiedException e) {
      return null;
    }
  }

  /** OkHttp reads the JVM's trust store once per process, maybe before this test replaced it. */
  private static void trustTestServer(PluggyClient.PluggyClientBuilder builder) throws Exception {
    AcceptAnyClient trustManager = new AcceptAnyClient();
    SSLContext context = SSLContext.getInstance("TLS");
    context.init(null, new TrustManager[]{trustManager}, null);
    builder.okHttpClientBuilder().sslSocketFactory(context.getSocketFactory(), trustManager);
  }

  /** Self-signed pair made on the spot, so no private key lives in the repository. */
  private static KeyStore createPair(String name) throws Exception {
    Path file = dir.resolve(name + ".jks");
    String keytool = System.getProperty("java.home") + File.separator + "bin" + File.separator
      + "keytool";
    Process process = new ProcessBuilder(keytool, "-genkeypair", "-keyalg", "RSA", "-keysize",
      "2048", "-sigalg", "SHA256withRSA", "-validity", "2", "-alias", "pair", "-dname",
      "CN=" + name, "-ext", "SAN=dns:localhost", "-storetype", "JKS", "-keystore",
      file.toString(), "-storepass", PASSWORD, "-keypass", PASSWORD)
      .redirectErrorStream(true)
      .redirectOutput(dir.resolve(name + ".log").toFile())
      .start();
    if (process.waitFor() != 0) {
      throw new IOException(new String(Files.readAllBytes(dir.resolve(name + ".log")),
        StandardCharsets.UTF_8));
    }
    KeyStore keyStore = KeyStore.getInstance("JKS");
    try (InputStream input = Files.newInputStream(file)) {
      keyStore.load(input, PASSWORD.toCharArray());
    }
    return keyStore;
  }

  private static String certificatePem(KeyStore pair) throws Exception {
    return pem("CERTIFICATE", pair.getCertificate("pair").getEncoded());
  }

  private static String privateKeyPem(KeyStore pair) throws Exception {
    return pem("PRIVATE KEY", pair.getKey("pair", PASSWORD.toCharArray()).getEncoded());
  }

  private static String pem(String label, byte[] content) {
    String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8))
      .encodeToString(content);
    return "-----BEGIN " + label + "-----\n" + body + "\n-----END " + label + "-----\n";
  }

  private static void restore(String property, String value) {
    if (value == null) {
      System.clearProperty(property);
    } else {
      System.setProperty(property, value);
    }
  }

  /** Accepts any peer, as Pluggy's load balancer does with client certificates. */
  private static final class AcceptAnyClient implements X509TrustManager {

    @Override
    public void checkClientTrusted(X509Certificate[] chain, String authType) {
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String authType) {
    }

    @Override
    public X509Certificate[] getAcceptedIssuers() {
      return new X509Certificate[0];
    }
  }
}
