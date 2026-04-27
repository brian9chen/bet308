package oogasalad.network;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * @author Lydia Jung
 */
public final class NetworkJson {

  private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

  private NetworkJson() {}

  public static Gson gson() {
    return GSON;
  }

  public static JsonObject parseObject(String line) {
    return JsonParser.parseString(line).getAsJsonObject();
  }
}
