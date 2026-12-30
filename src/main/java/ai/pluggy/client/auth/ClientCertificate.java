package ai.pluggy.client.auth;

import static ai.pluggy.utils.Asserts.assertNotNull;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import okhttp3.OkHttpClient;

/**
 * A client certificate and its private key, presented in the TLS handshake (mTLS). No message of
 * this class includes the private key.
 */
public final class ClientCertificate {

  private static final Pattern PKCS8_KEY = Pattern.compile(
    "-----BEGIN PRIVATE KEY-----([A-Za-z0-9+/=\\s]+)-----END PRIVATE KEY-----");

  private final Certificate certificate;
  private final PrivateKey privateKey;

  /**
   * @param certificatePem the certificate downloaded from the Dashboard, in PEM format
   * @param privateKeyPem  its RSA private key, in PEM format (PKCS#8, not encrypted)
   * @throws IllegalArgumentException if either can't be read, or they aren't a pair
   */
  public ClientCertificate(String certificatePem, String privateKeyPem) {
    assertNotNull(certificatePem, "certificatePem");
    assertNotNull(privateKeyPem, "privateKeyPem");
    this.certificate = readCertificate(certificatePem);
    this.privateKey = readPrivateKey(privateKeyPem);

    if (!(certificate.getPublicKey() instanceof RSAPublicKey)
      || !((RSAPublicKey) certificate.getPublicKey()).getModulus()
      .equals(((RSAPrivateKey) privateKey).getModulus())) {
      throw new IllegalArgumentException(
        "The private key is not the one 'certificatePem' was issued for");
    }
  }

  private static Certificate readCertificate(String pem) {
    try {
      return CertificateFactory.getInstance("X.509")
        .generateCertificate(new ByteArrayInputStream(pem.getBytes(StandardCharsets.UTF_8)));
    } catch (GeneralSecurityException e) {
      throw new IllegalArgumentException("'certificatePem' must be a certificate in PEM format", e);
    }
  }

  private static PrivateKey readPrivateKey(String pem) {
    Matcher matcher = PKCS8_KEY.matcher(pem);
    if (matcher.find()) {
      try {
        byte[] encoded = Base64.getMimeDecoder().decode(matcher.group(1));
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(encoded));
      } catch (GeneralSecurityException | IllegalArgumentException e) {
        // the cause is left out: it could describe the content of the key
      }
    }
    throw new IllegalArgumentException("'privateKeyPem' must be an unencrypted RSA private key in "
      + "PKCS#8 PEM format (BEGIN PRIVATE KEY). To convert another format: "
      + "openssl pkcs8 -topk8 -nocrypt -in pluggy.key -out pluggy-pkcs8.key");
  }

  /** Presents this certificate on the connections of the client, which trusts the JVM's CAs. */
  public void applyTo(OkHttpClient.Builder builder) {
    try {
      char[] password = new char[0];
      KeyStore keyStore = KeyStore.getInstance(KeyStore.getDefaultType());
      keyStore.load(null, null);
      keyStore.setKeyEntry("pluggy", privateKey, password, new Certificate[]{certificate});
      KeyManagerFactory keyManagers =
        KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
      keyManagers.init(keyStore, password);

      X509TrustManager trustManager = defaultTrustManager();
      SSLContext context = SSLContext.getInstance("TLS");
      context.init(keyManagers.getKeyManagers(), new TrustManager[]{trustManager}, null);
      builder.sslSocketFactory(context.getSocketFactory(), trustManager);
    } catch (GeneralSecurityException | IOException e) {
      throw new IllegalStateException("Could not configure the client certificate", e);
    }
  }

  private static X509TrustManager defaultTrustManager() throws GeneralSecurityException {
    TrustManagerFactory factory =
      TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
    factory.init((KeyStore) null);
    for (TrustManager trustManager : factory.getTrustManagers()) {
      if (trustManager instanceof X509TrustManager) {
        return (X509TrustManager) trustManager;
      }
    }
    throw new IllegalStateException("This JVM has no default X509TrustManager");
  }
}
