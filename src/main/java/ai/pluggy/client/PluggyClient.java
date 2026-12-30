package ai.pluggy.client;

import static ai.pluggy.utils.Asserts.assertNotNull;
import static ai.pluggy.utils.Asserts.assertValidUrl;

import ai.pluggy.client.auth.ApiKeyAuthInterceptor;
import ai.pluggy.client.auth.AuthenticationHelper;
import ai.pluggy.client.auth.ClientCertificate;
import ai.pluggy.client.auth.EncryptedParametersInterceptor;
import ai.pluggy.client.response.ErrorResponse;
import ai.pluggy.exception.PluggyException;
import ai.pluggy.utils.Utils;
import ai.pluggy.utils.Version;
import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.OkHttpClient.Builder;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.jetbrains.annotations.Nullable;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class PluggyClient {
  public static final int ONE_MIB_BYTES = 1024 * 1024;
  public static String AUTH_URL_PATH = "/auth";
  private String baseUrl;
  private String clientId;
  private String clientSecret;
  private OkHttpClient httpClient;
  private PluggyApiService service;

  /**
   * Can't be instantiated directly - use PluggyClient.builder() instead.
   */
  private PluggyClient() {
  }

  public static PluggyClientBuilder builder() {
    return new PluggyClientBuilder();
  }

  @Nullable
  private static String peekBodyString(Response response) {
    if (response.body() == null) {
      return null;
    }
    try {
      return response.peekBody(ONE_MIB_BYTES).string();
    } catch (IOException e) {
      // ignore, just leave the body out
      return null;
    }
  }

  /**
   * @return the codeDescription of a JSON error body, or null if it has none or isn't JSON
   */
  @Nullable
  private static String readCodeDescription(@Nullable String errorBody) {
    try {
      return Utils.parseJsonResponse(errorBody, ErrorResponse.class).getCodeDescription();
    } catch (RuntimeException e) {
      return null;
    }
  }

  private static String buildResponseErrorMessage(Response response, String responseBodyString) {
    Request originalRequest = response.request();

    String errorMessage = String.format("Pluggy '%s %s' request failed, message: %s (%d)",
        originalRequest.method(),
        originalRequest.url().encodedPath(),
        response.message(),
        response.code());

    if (responseBodyString != null) {
      errorMessage += " - response: '" + responseBodyString + "'";
    }
    return errorMessage;
  }

  public void setClientId(String clientId) {
    this.clientId = clientId;
  }

  public void setClientSecret(String clientSecret) {
    this.clientSecret = clientSecret;
  }

  public void setBaseUrl(String baseUrl) {
    this.baseUrl = baseUrl;
  }

  public void setHttpClient(OkHttpClient httpClient) {
    this.httpClient = httpClient;
  }

  public void setService(PluggyApiService service) {
    this.service = service;
  }

  public String getBaseUrl() {
    return baseUrl;
  }

  public OkHttpClient getHttpClient() {
    return httpClient;
  }

  public ErrorResponse parseError(retrofit2.Response responseWithError) throws IOException {
    if (responseWithError.isSuccessful()) {
      throw new IllegalStateException(
          "Response is successful, can't be parsed as an error response!");
    }

    // extract the response body string to parse
    String errorResponseJson;
    try (ResponseBody errorResponseBody = responseWithError.errorBody()) {
      assertNotNull(errorResponseBody, "responseWithError.body()");

      try {
        errorResponseJson = errorResponseBody.string();
      } catch (IOException e) {
        throw new IOException("Could not convert error response to string", e);
      }
    }

    // build the errorResponse object
    ErrorResponse errorResponse;

    try {
      errorResponse = Utils.parseJsonResponse(errorResponseJson, ErrorResponse.class);
    } catch (JsonSyntaxException e) {
      // malformed or non-json response (ie. responded with 'Network error' string)
      String rawResponseErrorMessage = buildResponseErrorMessage(responseWithError.raw(),
          errorResponseJson);
      errorResponse = new ErrorResponse();
      errorResponse.setCode(responseWithError.code());
      errorResponse.setMessage(rawResponseErrorMessage);
    }

    return errorResponse;
  }

  /**
   * Provides an API to build a PluggyClient instance while ensuring all
   * parameters are defined and
   * valid.
   */
  public static class PluggyClientBuilder {

    private static String DEFAULT_BASE_URL = "https://api.pluggy.ai";
    /** Same API, behind a load balancer that asks for a client certificate (mTLS). */
    private static final String MTLS_BASE_URL = "https://matls-api.pluggy.ai";

    private static Integer DEFAULT_HTTP_CONNECT_TIMEOUT_SECONDS = 10;
    private static Integer DEFAULT_HTTP_READ_TIMEOUT_SECONDS = 180;

    private String clientId;
    private String clientSecret;
    private String baseUrl;
    private String rsaPublicKey;
    private boolean hasClientCertificate = false;
    private Builder okHttpClientBuilder;
    private boolean disableDefaultAuthInterceptor = false;

    private PluggyClientBuilder() {
      // init OkHttpClient.Builder instance, to expose it for configurability
      this.okHttpClientBuilder = new Builder()
          .readTimeout(DEFAULT_HTTP_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
          .connectTimeout(DEFAULT_HTTP_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
          // OkHttp would keep the x-api-key header, and the body on 307/308, when
          // redirected to another host. A redirect surfaces as a non-successful response.
          .followRedirects(false);
    }

    public PluggyClientBuilder clientIdAndSecret(String clientId, String clientSecret) {
      assertNotNull(clientId, "clientId");
      assertNotNull(clientSecret, "clientSecret");
      this.clientId = clientId;
      this.clientSecret = clientSecret;
      return this;
    }

    public PluggyClientBuilder baseUrl(String baseUrl) {
      assertNotNull(baseUrl, "baseUrl");
      this.baseUrl = baseUrl;
      return this;
    }

    public PluggyClientBuilder rsaPublicKey(String rsaPublicKey) {
      // a key read from an unset variable must not silently disable encryption
      assertNotNull(rsaPublicKey, "rsaPublicKey");
      this.rsaPublicKey = rsaPublicKey;
      return this;
    }

    /**
     * Presents a client certificate on every request (mTLS). Unless {@link #baseUrl} is set, the
     * client then calls https://matls-api.pluggy.ai, the only host that asks for the certificate.
     * <p>
     * It sets the SSL socket factory of {@link #okHttpClientBuilder()}. To use your own, for
     * example with a key in a hardware module, set it there instead of calling this method, and
     * set the base URL.
     *
     * @param certificatePem the certificate downloaded from the Dashboard, in PEM format
     * @param privateKeyPem  its private key, in PEM format (PKCS#8). It is never sent to Pluggy.
     */
    public PluggyClientBuilder clientCertificate(String certificatePem, String privateKeyPem) {
      new ClientCertificate(certificatePem, privateKeyPem).applyTo(okHttpClientBuilder);
      this.hasClientCertificate = true;
      return this;
    }

    /**
     * Opt-out from provided default ApiKeyAuthInterceptor, which takes care of
     * apiKey
     * authorization, by requesting a new apiKey token when it's not set, or by
     * reactively
     * refreshing an existing one and retrying a request in case of 401 or 403
     * unauthorized error
     * responses.
     * <p>
     * In case of opt-out, the client will have to provide it's own auth interceptor
     * implementation,
     * which has to take care of including the "x-api-key" auth header to each http
     * request.
     */
    public PluggyClientBuilder noAuthInterceptor() {
      this.disableDefaultAuthInterceptor = true;
      return this;
    }

    /**
     * Provides access to the OkHttpClient.Builder instance, for more complex builds
     * and
     * configurations (interceptors, SSL, etc.)
     * <p>
     * Redirects are not followed by default. Enabling them with followRedirects(true)
     * means that the "x-api-key" header, and on a 307 or 308 the request body, can be
     * sent to whichever host a redirect points to.
     */
    public OkHttpClient.Builder okHttpClientBuilder() {
      return okHttpClientBuilder;
    }

    private OkHttpClient buildOkHttpClient(String baseUrl) {
      // add the SDK interceptors to a copy, so a builder that is built again doesn't
      // carry over the interceptors, and so the credentials, of its earlier clients.
      Builder clientBuilder = okHttpClientBuilder.build().newBuilder();

      if (!disableDefaultAuthInterceptor) {
        // use ApiKeyAuthInterceptor, unless decided to opt-out and use your own
        // auth header interceptor implementation.
        String authUrlPath = baseUrl + PluggyClient.AUTH_URL_PATH;
        clientBuilder
            .addInterceptor(new ApiKeyAuthInterceptor(authUrlPath, clientId, clientSecret));
      }

      if (this.rsaPublicKey != null) {
        clientBuilder.addInterceptor(new EncryptedParametersInterceptor(this.rsaPublicKey));
      }

      return clientBuilder.build();
    }

    private Gson buildGson() {
      return new GsonBuilder()
          .setFieldNamingPolicy(FieldNamingPolicy.IDENTITY)
          .create();
    }

    public PluggyClient build() {
      if (clientId == null || clientSecret == null) {
        throw new IllegalArgumentException("Must set a clientId and clientSecret.");
      }

      if (baseUrl == null) {
        baseUrl = hasClientCertificate ? MTLS_BASE_URL : DEFAULT_BASE_URL;
        assertValidUrl(baseUrl, "DEFAULT_BASE_URL");
      } else {
        assertValidUrl(baseUrl, "baseUrl");
      }

      OkHttpClient httpClient = buildOkHttpClient(baseUrl);

      Retrofit retrofit = new Retrofit.Builder()
          .baseUrl(baseUrl)
          .validateEagerly(true)
          .addConverterFactory(GsonConverterFactory.create(buildGson()))
          .client(httpClient)
          .build();

      PluggyApiService pluggyRetrofitApiService = retrofit.create(PluggyApiService.class);

      PluggyClient pluggyClient = new PluggyClient();
      pluggyClient.setClientId(clientId);
      pluggyClient.setClientSecret(clientSecret);
      pluggyClient.setBaseUrl(baseUrl);
      pluggyClient.setHttpClient(httpClient);
      pluggyClient.setService(pluggyRetrofitApiService);

      return pluggyClient;
    }
  }

  /**
   * Request a new apiKey from API using defined clientId & clientSecret.
   */
  public String authenticate() throws IOException, PluggyException {
    if (clientId == null || clientSecret == null) {
      throw new IllegalStateException(
          "Invalid state, both clientId and clientSecret must be defined!");
    }

    Map<String, String> parameters = new HashMap<>();
    parameters.put("clientId", clientId);
    parameters.put("clientSecret", clientSecret);

    MediaType mediaType = MediaType.parse("application/json");
    Gson gson = new Gson();
    String jsonBody = gson.toJson(parameters);

    RequestBody body = RequestBody.create(jsonBody, mediaType);

    Request request = new Request.Builder()
        .url(this.baseUrl + AUTH_URL_PATH)
        .post(body)
        .addHeader("content-type", "application/json")
        .addHeader("cache-control", "no-cache")
        .addHeader("User-Agent", Version.userAgent())
        .build();

    String apiKey;

    try (okhttp3.Response response = this.httpClient.newCall(request).execute()) {
      try {
        apiKey = AuthenticationHelper.extractApiKeyFromResponse(response);
      } catch (IOException e) {
        // unexpected IO exception
        throw e;
      } catch (Exception e) {
        // non-successful or malformed JSON response. A successful /auth body carries the api
        // key, so it is only read when the response is an error.
        if (response.isSuccessful()) {
          throw new PluggyException(buildResponseErrorMessage(response, null), response, e);
        }

        String errorBody = peekBodyString(response);
        throw new PluggyException(buildResponseErrorMessage(response, errorBody), response, e,
            readCodeDescription(errorBody));
      }
    }

    return apiKey;
  }

  public PluggyApiService service() {
    return this.service;
  }
}
