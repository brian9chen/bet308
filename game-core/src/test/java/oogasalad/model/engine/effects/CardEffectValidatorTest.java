package oogasalad.model.engine.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CardEffectValidatorTest {

  private CardEffectRegistry registry;
  private CardEffectValidator validator;

  @BeforeEach
  void setUp() {
    registry = new CardEffectRegistry();
    registry.register(new CardEffectHandler() {
      @Override
      public CardEffectTypeDescriptor describe() {
        return new CardEffectTypeDescriptor(
            "test",
            "Test",
            "test handler",
            Set.of(CardEffectTrigger.ON_PLAY),
            List.of(
                ParamSpec.required("requiredText", ParamType.TEXT, "", "required text"),
                ParamSpec.optional("optionalNumber", ParamType.NUMBER, 7),
                new ParamSpec("color", ParamType.ENUM, "red", false, "",
                    List.of("red", "blue", "green"))));
      }

      @Override
      public void apply(CardEffectContext ctx) {}
    });
    validator = new CardEffectValidator(registry);
  }

  @Test
  void errors_FullyPopulatedTestDescriptor_ReturnsNoMessages() {
    EffectDescriptor d = new EffectDescriptor("test",
        Map.of("requiredText", "hello", "optionalNumber", 5, "color", "blue"));
    assertTrue(validator.errors(d).isEmpty());
  }

  @Test
  void errors_UnknownHandlerId_SingleErrorMentionsId() {
    EffectDescriptor d = new EffectDescriptor("nope", Map.of());
    List<String> errors = validator.errors(d);
    assertEquals(1, errors.size());
    assertTrue(errors.getFirst().contains("nope"));
  }

  @Test
  void errors_MissingRequiredTextParam_ListIncludesRequiredText() {
    EffectDescriptor d = new EffectDescriptor("test", Map.of("optionalNumber", 5));
    List<String> errors = validator.errors(d);
    assertTrue(errors.stream().anyMatch(e -> e.contains("requiredText")));
  }

  @Test
  void errors_StringForNumberParam_ListIncludesParamName() {
    EffectDescriptor d = new EffectDescriptor("test",
        Map.of("requiredText", "ok", "optionalNumber", "not-a-number"));
    List<String> errors = validator.errors(d);
    assertTrue(errors.stream().anyMatch(e -> e.contains("optionalNumber")));
  }

  @Test
  void errors_NumericStringForNumberParam_Passes() {
    EffectDescriptor d = new EffectDescriptor("test",
        Map.of("requiredText", "ok", "optionalNumber", "42"));
    assertTrue(validator.errors(d).isEmpty());
  }

  @Test
  void errors_EnumValueNotInList_ListIncludesColorParam() {
    EffectDescriptor d = new EffectDescriptor("test",
        Map.of("requiredText", "ok", "color", "purple"));
    List<String> errors = validator.errors(d);
    assertTrue(errors.stream().anyMatch(e -> e.contains("color")));
  }

  @Test
  void validate_IncompleteParams_ThrowsIllegalArgument() {
    EffectDescriptor d = new EffectDescriptor("test", Map.of());
    assertThrows(IllegalArgumentException.class, () -> validator.validate(d));
  }

  @Test
  void validate_RequiredTextOnly_ThrowsNothingAndNoRequiredErrors() {
    EffectDescriptor d = new EffectDescriptor("test",
        Map.of("requiredText", "ok"));
    validator.validate(d);
    assertFalse(validator.errors(d).stream().anyMatch(e -> e.contains("requiredText")));
  }
}
