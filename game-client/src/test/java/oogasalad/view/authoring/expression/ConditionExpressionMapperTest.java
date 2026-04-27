package oogasalad.view.authoring.expression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * @author Carrie Hang
 */
class ConditionExpressionMapperTest {

  private ConditionExpressionMapper mapper;

  @BeforeEach
  void setUp() {
    mapper = new ConditionExpressionMapper(ConditionSubjectCatalog.loadDefault());
  }

  @Test
  void formatRightSide_RepresentativeInputStrings_FormatsPerConditionBuilderRules() {
    assertEquals("''", ConditionExpressionMapper.formatRightSide(""));
    assertEquals("0", ConditionExpressionMapper.formatRightSide("0"));
    assertEquals("$params.bustThreshold", ConditionExpressionMapper.formatRightSide("$params.bustThreshold"));
    assertEquals("'human'", ConditionExpressionMapper.formatRightSide("human"));
    assertEquals("true", ConditionExpressionMapper.formatRightSide("true"));
    assertEquals("false", ConditionExpressionMapper.formatRightSide("false"));
    assertEquals("3.14", ConditionExpressionMapper.formatRightSide("3.14"));
  }

  @Test
  void unformatRightSide_QuotedOrPlainStrings_ReturnsStrippedValue() {
    assertEquals("human", ConditionExpressionMapper.unformatRightSide("'human'"));
    assertEquals("21", ConditionExpressionMapper.unformatRightSide("21"));
  }

  @Test
  void emit_NullOperatorToken_EmitsWithDefaultEquality() {
    var row =
        new ConditionExpressionMapper.ConditionRowModel(
            null, "active_players", Map.of(), null, null, "2");
    assertEquals("activePlayers() == 2", mapper.emit(List.of(row)));
  }

  @Test
  void emit_HandTotalComparedToBustParam_EmitsHandTotalExpression() {
    var row = new ConditionExpressionMapper.ConditionRowModel(
        null,
        "hand_total_current",
        Map.of(),
        null,
        "<",
        "$params.bustThreshold");
    assertEquals(
        "handTotal('hand_$player.id') < $params.bustThreshold",
        mapper.emit(List.of(row)));
  }

  @Test
  void emit_TwoRowsWithAndConjunction_EmitsAndJoinedExpression() {
    var r1 = new ConditionExpressionMapper.ConditionRowModel(
        null, "card_count_zone", Map.of("zone", "drawPile"), null, ">", "0");
    var r2 = new ConditionExpressionMapper.ConditionRowModel(
        "AND (&&)", "active_players", Map.of(), null, "==", "2");
    assertEquals(
        "count('drawPile') > 0 && activePlayers() == 2",
        mapper.emit(List.of(r1, r2)));
  }

  @Test
  void emit_TwoRowsWithOrConjunction_EmitsOrJoinedExpression() {
    var r1 = new ConditionExpressionMapper.ConditionRowModel(
        null, "player_count", Map.of(), null, ">", "1");
    var r2 = new ConditionExpressionMapper.ConditionRowModel(
        "OR (||)", "player_balance", Map.of(), null, "<", "100");
    assertEquals(
        "playerCount() > 1 || player.balance < 100",
        mapper.emit(List.of(r1, r2)));
  }

  @Test
  void parseStructured_HandTotalExpression_EmitRoundTripEqualsInput() {
    String expr = "handTotal('hand_$player.id') < $params.bustThreshold";
    Optional<List<ConditionExpressionMapper.ConditionRowModel>> parsed = mapper.parseStructured(expr);
    assertTrue(parsed.isPresent());
    assertEquals(expr, mapper.emit(parsed.get()));
  }

  @Test
  void parseStructured_TopCardPropExpression_ParsesSubjectSlotsAndEmitsInput() {
    String expr = "topCardProp('discard', 'rank') == 'A'";
    Optional<List<ConditionExpressionMapper.ConditionRowModel>> parsed = mapper.parseStructured(expr);
    assertTrue(parsed.isPresent());
    List<ConditionExpressionMapper.ConditionRowModel> rows = parsed.get();
    assertEquals(1, rows.size());
    assertEquals("top_card_prop", rows.getFirst().subjectId());
    assertEquals("discard", rows.getFirst().slotValues().get("zone"));
    assertEquals("rank", rows.getFirst().slotValues().get("cardProp"));
    assertEquals(expr, mapper.emit(rows));
  }

  @Test
  void parseStructured_BlackjackCompoundWithPlayerDone_EmptyOptionalWhenSubjectNotInCatalog() {
    String expr =
        "handTotal('hand_$player.id') < $params.bustThreshold && playerDone == false";
    assertTrue(mapper.parseStructured(expr).isEmpty());
  }

  @Test
  void parseStructured_UnknownLeftSide_EmptyOptional() {
    assertTrue(mapper.parseStructured("player.type == 'human'").isEmpty());
  }

  @Test
  void parseStructured_BlankInput_SingleEmptyRow() {
    Optional<List<ConditionExpressionMapper.ConditionRowModel>> p = mapper.parseStructured("   ");
    assertTrue(p.isPresent());
    assertEquals(1, p.get().size());
    assertEquals(ConditionExpressionMapper.ConditionRowModel.empty(), p.get().getFirst());
  }

  @Test
  void parseStructured_BlackjackDealerHandTotalClause_EmitRoundTripEqualsInput() {
    String expr = "handTotal('hand_$player.id') < $params.dealerStandThreshold";
    Optional<List<ConditionExpressionMapper.ConditionRowModel>> p = mapper.parseStructured(expr);
    assertTrue(p.isPresent());
    assertEquals(expr, mapper.emit(p.get()));
  }

  @Test
  void parseStructured_DealerHandHandTotalExpression_EmptyOptional() {
    String expr = "handTotal('dealerHand') < $params.dealerStandThreshold";
    assertTrue(mapper.parseStructured(expr).isEmpty());
  }

  @Test
  void parseStructured_MixedConjunctions_PreservesConnectorSemanticsOnEmit() {
    String expr = "playerCount() > 1 || activePlayers() == 2 && player.balance < 100";
    Optional<List<ConditionExpressionMapper.ConditionRowModel>> parsed = mapper.parseStructured(expr);
    assertTrue(parsed.isPresent());
    assertEquals("playerCount() > 1 || activePlayers() == 2 && player.balance < 100",
        mapper.emit(parsed.get()));
  }
}
