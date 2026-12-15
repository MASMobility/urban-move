package com.urbanmove.shared.configuration;

import software.amazon.awssdk.awscore.client.builder.AwsSyncClientBuilder;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.utils.builder.SdkBuilder;

public final class AwsClientFactory {

  private AwsClientFactory() {}

  public static <B extends AwsSyncClientBuilder<B, C> & SdkBuilder<B, C>, C> C create(B builder) {
    return builder.httpClientBuilder(UrlConnectionHttpClient.builder()).build();
  }
}
