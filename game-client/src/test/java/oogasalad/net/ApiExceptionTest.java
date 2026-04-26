package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ApiExceptionTest {

  @Test
  void constructor_NullMessage_FallsBackToStatusMessage() {
    ApiException ex = new ApiException(500, "server_error", null);
    assertEquals("HTTP 500", ex.getMessage());
    assertEquals(500, ex.statusCode());
    assertEquals("server_error", ex.errorCode());
  }

  @Test
  void accessors_returnFields() {
    ApiException ex = new ApiException(403, "forbidden", "nope");
    assertEquals("nope", ex.getMessage());
    assertEquals(403, ex.statusCode());
    assertEquals("forbidden", ex.errorCode());
  }
}
