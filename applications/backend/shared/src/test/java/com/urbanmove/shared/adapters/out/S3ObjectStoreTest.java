package com.urbanmove.shared.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.S3Error;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.paginators.ListObjectsV2Iterable;

class S3ObjectStoreTest {

  private final FakeS3Client s3 = new FakeS3Client();
  private final S3ObjectStore store = new S3ObjectStore(s3, "lake");

  @Test
  void listsEveryPage() {
    assertEquals(List.of("trusted/1", "trusted/2"), store.list("trusted/"));
  }

  @Test
  void deletesInBatchesThatS3Accepts() {
    store.delete(IntStream.range(0, 2500).mapToObj(Integer::toString).toList());

    assertEquals(List.of(1000, 1000, 500), s3.deletedPerRequest);
  }

  @Test
  void deletingNothingMakesNoRequest() {
    store.delete(List.of());

    assertTrue(s3.deletedPerRequest.isEmpty());
  }

  @Test
  void aFileThatS3CouldNotDeleteIsAnError() {
    s3.deleteFails = true;

    assertThrows(IllegalStateException.class, () -> store.delete(List.of("a")));
  }

  private static final class FakeS3Client implements S3Client {
    final List<Integer> deletedPerRequest = new ArrayList<>();
    boolean deleteFails;

    @Override
    public ListObjectsV2Response listObjectsV2(ListObjectsV2Request request) {
      boolean firstPage = request.continuationToken() == null;
      return ListObjectsV2Response.builder()
          .contents(S3Object.builder().key(request.prefix() + (firstPage ? "1" : "2")).build())
          .isTruncated(firstPage)
          .nextContinuationToken(firstPage ? "page-2" : null)
          .build();
    }

    @Override
    public ListObjectsV2Iterable listObjectsV2Paginator(ListObjectsV2Request request) {
      return new ListObjectsV2Iterable(this, request);
    }

    @Override
    public DeleteObjectsResponse deleteObjects(DeleteObjectsRequest request) {
      deletedPerRequest.add(request.delete().objects().size());
      return deleteFails
          ? DeleteObjectsResponse.builder().errors(S3Error.builder().key("a").build()).build()
          : DeleteObjectsResponse.builder().build();
    }

    @Override
    public String serviceName() {
      return "s3";
    }

    @Override
    public void close() {}
  }
}
