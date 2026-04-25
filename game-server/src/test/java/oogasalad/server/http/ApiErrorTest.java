package oogasalad.server.http;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ApiErrorTest {

  @Test
  void of_createsRecordWithFields() {
    ApiError e = ApiError.of("not_found", "missing row");
    assertEquals("not_found", e.error());
    assertEquals("missing row", e.message());
  }
}
