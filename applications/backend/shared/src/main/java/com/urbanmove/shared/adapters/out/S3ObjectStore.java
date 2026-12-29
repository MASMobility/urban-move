package com.urbanmove.shared.adapters.out;

import com.urbanmove.shared.ports.out.ObjectStore;
import java.util.List;
import java.util.stream.IntStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.S3Object;

public record S3ObjectStore(S3Client s3, String bucket) implements ObjectStore {

  private static final int MAX_KEYS_PER_DELETE = 1000;

  @Override
  public String read(String key) {
    return s3.getObjectAsBytes(request -> request.bucket(bucket).key(key)).asUtf8String();
  }

  @Override
  public void write(String key, String content) {
    s3.putObject(
        request -> request.bucket(bucket).key(key).contentType("application/x-ndjson"),
        RequestBody.fromString(content));
  }

  @Override
  public List<String> list(String prefix) {
    return s3.listObjectsV2Paginator(request -> request.bucket(bucket).prefix(prefix)).contents()
        .stream()
        .map(S3Object::key)
        .toList();
  }

  @Override
  public void delete(List<String> keys) {
    IntStream.iterate(0, from -> from < keys.size(), from -> from + MAX_KEYS_PER_DELETE)
        .mapToObj(from -> keys.subList(from, Math.min(from + MAX_KEYS_PER_DELETE, keys.size())))
        .map(S3ObjectStore::identifiersOf)
        .forEach(this::deleteBatch);
  }

  private static List<ObjectIdentifier> identifiersOf(List<String> keys) {
    return keys.stream().map(key -> ObjectIdentifier.builder().key(key).build()).toList();
  }

  private void deleteBatch(List<ObjectIdentifier> objects) {
    requireNoErrors(
        s3.deleteObjects(
            request -> request.bucket(bucket).delete(batch -> batch.objects(objects))));
  }

  private static void requireNoErrors(DeleteObjectsResponse response) {
    if (response.hasErrors()) {
      throw new IllegalStateException("S3 could not delete " + response.errors());
    }
  }
}
