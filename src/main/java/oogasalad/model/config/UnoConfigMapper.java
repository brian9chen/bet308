package oogasalad.model.config;

import java.util.List;
import java.util.Objects;
import oogasalad.model.uno.config.GameEndPolicyKind;
import oogasalad.model.uno.config.InitPolicy;
import oogasalad.model.uno.config.TurnPolicyKind;
import oogasalad.model.uno.config.UNOConfig;
import oogasalad.model.uno.config.WinningPolicyKind;

/** Builds {@link UNOConfig} from loaded {@link GameConfig}. */
public final class UnoConfigMapper {

  private UnoConfigMapper() {}

  public static UNOConfig fromGameConfig(GameConfig config) {
    Objects.requireNonNull(config, "config");
    GameConfig.Uno u = config.uno();
    if (u == null) {
      return UNOConfig.placeholder();
    }
    return new UNOConfig(
        u.minPlayers(),
        u.maxPlayers(),
        List.of("UNOPlayer"),
        List.of(),
        u.actions(),
        List.of(InitPolicy.PLACEHOLDER),
        List.of(TurnPolicyKind.PLACEHOLDER),
        List.of(GameEndPolicyKind.PLACEHOLDER),
        List.of(WinningPolicyKind.PLACEHOLDER));
  }
}
