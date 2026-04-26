package oogasalad.server.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import io.javalin.http.Context;
import java.io.IOException;
import java.time.Instant;
import java.time.format.DateTimeParseException;

/**
 * Minimal JSON read/write helper used by the HTTP layer. Wraps Gson so controllers do not
 * sprinkle {@code new Gson()} everywhere and so invalid JSON becomes a 400 instead of a 500.
 *
 * @author Andrew Li
 */
public final class JsonIo {

  private static final Gson GSON = new GsonBuilder()
      .serializeNulls()
      .registerTypeAdapter(Instant.class, new InstantAdapter())
      .create();

  private static final class InstantAdapter extends TypeAdapter<Instant> {
    @Override
    public void write(JsonWriter out, Instant value) throws IOException {
      if (value == null) {
        out.nullValue();
      } else {
        out.value(value.toString());
      }
    }

    @Override
    public Instant read(JsonReader in) throws IOException {
      if (in.peek() == JsonToken.NULL) {
        in.nextNull();
        return null;
      }
      try {
        return Instant.parse(in.nextString());
      } catch (DateTimeParseException e) {
        throw new JsonSyntaxException("invalid Instant: " + e.getMessage(), e);
      }
    }
  }

  private JsonIo() {
  }

  public static <T> T readBody(Context ctx, Class<T> type) {
    String body = ctx.body();
    if (body == null || body.isBlank()) {
      throw new BadRequestException("request body is required");
    }
    try {
      T parsed = GSON.fromJson(body, type);
      if (parsed == null) {
        throw new BadRequestException("request body must be a JSON object");
      }
      return parsed;
    } catch (JsonSyntaxException e) {
      throw new BadRequestException("invalid JSON: " + e.getMessage());
    }
  }

  public static void writeJson(Context ctx, int status, Object body) {
    ctx.status(status);
    ctx.contentType("application/json");
    ctx.result(GSON.toJson(body));
  }

  /**
   * Thrown by {@link #readBody(Context, Class)} when the request body is missing or malformed;
   * the HTTP layer translates it into a 400 response.
   */
  public static final class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
      super(message);
    }
  }
}
