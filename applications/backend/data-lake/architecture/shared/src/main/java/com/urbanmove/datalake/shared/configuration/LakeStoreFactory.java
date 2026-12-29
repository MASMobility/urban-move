package com.urbanmove.datalake.shared.configuration;

import com.urbanmove.shared.adapters.out.S3ObjectStore;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import com.urbanmove.shared.ports.out.ObjectStore;
import software.amazon.awssdk.services.s3.S3Client;

public final class LakeStoreFactory {

  private LakeStoreFactory() {}

  public static ObjectStore create(LambdaConfiguration configuration) {
    S3Client s3 = AwsClientFactory.create(S3Client.builder());
    return new S3ObjectStore(s3, configuration.required("BUCKET_DATALAKE"));
  }
}
