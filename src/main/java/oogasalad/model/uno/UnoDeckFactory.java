package oogasalad.model.uno;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.data.Card;
import oogasalad.model.uno.config.CardDef;
import oogasalad.model.uno.config.CardType;

/** Builds {@link Card} lists for UNO-style play from {@link CardDef} definitions. */
public final class UnoDeckFactory {

  private static final List<String> COLORS = List.of("red", "blue", "green", "yellow");

  private UnoDeckFactory() {}

  /**
   * Materializes physical {@link Card} instances from deck definitions, stamping {@link
   * UnoCardMapper} attributes for type id, effect id, and payload.
   */
  public static List<Card> cardsFromDefinitions(List<CardDef> defs) {
    List<Card> out = new ArrayList<>();
    int serial = 0;
    for (CardDef def : defs) {
      CardType t = def.type();
      for (int i = 0; i < def.count(); i++) {
        String id = t.typeId() + "__" + (serial++);
        Map<String, Object> attrs = new HashMap<>();
        attrs.put(UnoCardMapper.ATTR_UNO_TYPE_ID, t.typeId());
        if (t.effect() != null && !t.effect().isBlank()) {
          attrs.put(UnoCardMapper.ATTR_UNO_EFFECT, t.effect());
          attrs.put(UnoCardMapper.ATTR_UNO_EFFECT_PAYLOAD, new ArrayList<>(t.effectPayload()));
        }
        out.add(new Card(id, t.color(), rankField(t), attrs));
      }
    }
    return out;
  }

  private static String rankField(CardType t) {
    if (t.rank() != null) {
      return String.valueOf(t.rank());
    }
    if ("wild".equalsIgnoreCase(t.color())) {
      return "wild";
    }
    return "";
  }

  /** One archetype per color 0–9 plus two wilds, matching the legacy compact deck shape. */
  public static List<CardDef> compactDeckDefinitions() {
    List<CardDef> defs = new ArrayList<>();
    for (String color : COLORS) {
      for (int r = 0; r <= 9; r++) {
        String typeId = color + "_" + r;
        defs.add(new CardDef(new CardType(typeId, color, r, null, List.of()), 1));
      }
    }
    defs.add(new CardDef(new CardType("wild_a", "wild", null, null, List.of()), 1));
    defs.add(new CardDef(new CardType("wild_b", "wild", null, null, List.of()), 1));
    return defs;
  }

  /**
   * Classic retail UNO–sized deck (108 cards): per color one 0, two of each 1–9, two Skip, two
   * Reverse, two Draw Two; plus four Wild and four Wild Draw Four. Effect ids match {@link
   * oogasalad.model.uno.card.CardEffectIds} ({@code SKIP}, {@code REVERSE}, {@code DRAW} with
   * payload counts).
   */
  public static List<CardDef> standardUnoDeckDefinitions() {
    List<CardDef> defs = new ArrayList<>();
    for (String color : COLORS) {
      defs.add(new CardDef(new CardType(color + "_0", color, 0, null, List.of()), 1));
      for (int r = 1; r <= 9; r++) {
        defs.add(new CardDef(new CardType(color + "_" + r, color, r, null, List.of()), 2));
      }
      defs.add(new CardDef(new CardType(color + "_skip", color, null, "SKIP", List.of()), 2));
      defs.add(new CardDef(new CardType(color + "_reverse", color, null, "REVERSE", List.of()), 2));
      defs.add(
          new CardDef(
              new CardType(
                  color + "_draw2", color, null, "DRAW", List.of((Object) 2)), 2));
    }
    defs.add(new CardDef(new CardType("wild_plain", "wild", null, null, List.of()), 4));
    defs.add(
        new CardDef(
            new CardType("wild_draw4", "wild", null, "DRAW", List.of((Object) 4)), 4));
    return defs;
  }

  /**
   * Default playable deck: {@link #compactDeckDefinitions()} materialized to {@link Card}
   * instances.
   */
  public static List<Card> compactDeckCards() {
    return cardsFromDefinitions(compactDeckDefinitions());
  }

  /** Full UNO deck: {@link #standardUnoDeckDefinitions()} materialized to {@link Card} instances. */
  public static List<Card> standardDeckCards() {
    return cardsFromDefinitions(standardUnoDeckDefinitions());
  }
}
