package oogasalad.model.uno.card;

/** Executable effect triggered by playing a UNO card. */
@FunctionalInterface
public interface CardEffect {

  void apply(EffectContext context);
}
