package oogasalad.server.saves;

import com.google.gson.JsonElement;
import java.time.Instant;

/**
 * A cloud save for a created game. {@code payload} is kept as a live {@link JsonElement} so the
 * service layer can round-trip arbitrary client-supplied JSON without stringifying it repeatedly.
 * The {@code schemaVersion} travels with the row so future migrations (or clients) can reason
 * about payload shape without a second database column.
 *
 * @author Andrew Li
 */
public record GameSave(
    long id,
    long userId,
    String name,
    int schemaVersion,
    JsonElement payload,
    Instant createdAt,
    Instant updatedAt) {
}
