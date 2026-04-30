package oogasalad.model.interpreter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.interpreter.functions.ExpressionFunctionContext;
import oogasalad.model.interpreter.functions.ExpressionFunctionRegistry;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.model.runtime.ZoneState;
import oogasalad.model.constants.GameDefaults;
import oogasalad.model.constants.PokerHandEncoding;

/**
 * Evaluates expression strings against game state. Supports property access, comparisons, logical
 * operators, arithmetic, function calls, and string interpolation.
 *
 * <p>Grammar (recursive descent):
 *
 * <pre>
 *   expression  → or_expr
 *   or_expr     → and_expr ( '||' and_expr )*
 *   and_expr    → comparison ( '&&' comparison )*
 *   comparison  → addition ( ('==' | '!=' | '>' | '<' | '>=' | '<=') addition )?
 *   addition    → unary ( ('+' | '-') unary )*
 *   unary       → '!' unary | primary
 *   primary     → NUMBER | STRING | 'true' | 'false' | func_call | property | '(' expr ')'
 * </pre>
 *
 * @author Michael Lei
 */
public class ExpressionEvaluator {

  private static final Pattern INTERPOLATION =
      Pattern.compile("\\$([a-zA-Z_][a-zA-Z0-9_]*(\\.[a-zA-Z_][a-zA-Z0-9_]*)*)");

  private final GameState state;
  private final ExpressionFunctionRegistry functionRegistry;
  private final ExpressionFunctionContext functionContext;

  private List<Token> tokens;
  private int pos;

  public ExpressionEvaluator(GameState state) {
    this(state, ExpressionFunctionRegistry.withBuiltins());
  }

  /**
   * Creates an evaluator with an injected function registry.
   *
   * @param state runtime game state
   * @param functionRegistry registry used to dispatch expression function calls
   */
  public ExpressionEvaluator(GameState state, ExpressionFunctionRegistry functionRegistry) {
    this.state = state;
    this.functionRegistry = java.util.Objects.requireNonNull(functionRegistry, "functionRegistry");
    this.functionContext = new ExpressionFunctionContext(state, this);
  }

  /** Evaluates an expression and returns the result as an arbitrary object. */
  public Object evaluate(String expression) {
    tokens = tokenize(expression);
    pos = 0;
    Object result = parseOrExpr();
    return result;
  }

  /** Evaluates an expression and coerces the result to boolean. */
  public boolean evaluateBoolean(String expression) {
    Object result = evaluate(expression);
    if (result instanceof Boolean b) {
      return b;
    }
    if (result instanceof Number n) {
      return n.doubleValue() != 0;
    }
    return result != null;
  }

  /** Evaluates an expression and coerces the result to a double. */
  public double evaluateNumber(String expression) {
    Object result = evaluate(expression);
    if (result instanceof Number n) {
      return n.doubleValue();
    }
    throw new RuntimeException("Expression did not produce a number: " + expression + " → " + result);
  }

  /**
   * Resolves {@code $variable.property} patterns inside a template string and returns the
   * interpolated result.
   */
  public String interpolate(String template) {
    if (template == null || !template.contains("$")) {
      return template;
    }
    Matcher m = INTERPOLATION.matcher(template);
    StringBuilder sb = new StringBuilder();
    while (m.find()) {
      String path = m.group(1);
      Object resolved = resolvePropertyPath(path.split("\\."));
      m.appendReplacement(sb, Matcher.quoteReplacement(String.valueOf(resolved)));
    }
    m.appendTail(sb);
    return sb.toString();
  }

  // ── Tokenizer ──────────────────────────────────────────────────────────────

  private enum TokenType {
    NUMBER, STRING, IDENT, DOLLAR, DOT, COMMA,
    LPAREN, RPAREN,
    EQ, NEQ, GE, LE, GT, LT,
    AND, OR, NOT,
    PLUS, MINUS,
    EOF
  }

  private record Token(TokenType type, String value) {}

  private List<Token> tokenize(String input) {
    List<Token> result = new ArrayList<>();
    int i = 0;
    while (i < input.length()) {
      char c = input.charAt(i);
      if (Character.isWhitespace(c)) {
        i++;
        continue;
      }
      if (c == '\'' || c == '"') {
        int end = input.indexOf(c, i + 1);
        if (end < 0) {
          end = input.length();
        }
        result.add(new Token(TokenType.STRING, input.substring(i + 1, end)));
        i = end + 1;
      } else if (Character.isDigit(c)) {
        int start = i;
        while (i < input.length() && (Character.isDigit(input.charAt(i)) || input.charAt(i) == '.')) {
          i++;
        }
        result.add(new Token(TokenType.NUMBER, input.substring(start, i)));
      } else if (Character.isLetter(c) || c == '_') {
        int start = i;
        while (i < input.length() && (Character.isLetterOrDigit(input.charAt(i)) || input.charAt(i) == '_')) {
          i++;
        }
        result.add(new Token(TokenType.IDENT, input.substring(start, i)));
      } else if (c == '$') {
        result.add(new Token(TokenType.DOLLAR, "$"));
        i++;
      } else if (c == '.') {
        result.add(new Token(TokenType.DOT, "."));
        i++;
      } else if (c == ',') {
        result.add(new Token(TokenType.COMMA, ","));
        i++;
      } else if (c == '(') {
        result.add(new Token(TokenType.LPAREN, "("));
        i++;
      } else if (c == ')') {
        result.add(new Token(TokenType.RPAREN, ")"));
        i++;
      } else if (c == '!' && i + 1 < input.length() && input.charAt(i + 1) == '=') {
        result.add(new Token(TokenType.NEQ, "!="));
        i += 2;
      } else if (c == '!') {
        result.add(new Token(TokenType.NOT, "!"));
        i++;
      } else if (c == '=' && i + 1 < input.length() && input.charAt(i + 1) == '=') {
        result.add(new Token(TokenType.EQ, "=="));
        i += 2;
      } else if (c == '>' && i + 1 < input.length() && input.charAt(i + 1) == '=') {
        result.add(new Token(TokenType.GE, ">="));
        i += 2;
      } else if (c == '<' && i + 1 < input.length() && input.charAt(i + 1) == '=') {
        result.add(new Token(TokenType.LE, "<="));
        i += 2;
      } else if (c == '>') {
        result.add(new Token(TokenType.GT, ">"));
        i++;
      } else if (c == '<') {
        result.add(new Token(TokenType.LT, "<"));
        i++;
      } else if (c == '&' && i + 1 < input.length() && input.charAt(i + 1) == '&') {
        result.add(new Token(TokenType.AND, "&&"));
        i += 2;
      } else if (c == '|' && i + 1 < input.length() && input.charAt(i + 1) == '|') {
        result.add(new Token(TokenType.OR, "||"));
        i += 2;
      } else if (c == '+') {
        result.add(new Token(TokenType.PLUS, "+"));
        i++;
      } else if (c == '-') {
        result.add(new Token(TokenType.MINUS, "-"));
        i++;
      } else {
        i++;
      }
    }
    result.add(new Token(TokenType.EOF, ""));
    return result;
  }

  // ── Parser ─────────────────────────────────────────────────────────────────

  private Token peek() {
    return tokens.get(pos);
  }

  private Token advance() {
    return tokens.get(pos++);
  }

  private boolean check(TokenType type) {
    return peek().type == type;
  }

  private boolean match(TokenType... types) {
    for (TokenType t : types) {
      if (check(t)) {
        advance();
        return true;
      }
    }
    return false;
  }

  private Object parseOrExpr() {
    Object left = parseAndExpr();
    while (check(TokenType.OR)) {
      advance();
      Object right = parseAndExpr();
      left = toBoolean(left) || toBoolean(right);
    }
    return left;
  }

  private Object parseAndExpr() {
    Object left = parseComparison();
    while (check(TokenType.AND)) {
      advance();
      Object right = parseComparison();
      left = toBoolean(left) && toBoolean(right);
    }
    return left;
  }

  private Object parseComparison() {
    Object left = parseAddition();
    if (check(TokenType.EQ)) {
      advance();
      Object right = parseAddition();
      return compareEqual(left, right);
    }
    if (check(TokenType.NEQ)) {
      advance();
      Object right = parseAddition();
      return !compareEqual(left, right);
    }
    if (check(TokenType.GT)) {
      advance();
      return toDouble(left) > toDouble(parseAddition());
    }
    if (check(TokenType.LT)) {
      advance();
      return toDouble(left) < toDouble(parseAddition());
    }
    if (check(TokenType.GE)) {
      advance();
      return toDouble(left) >= toDouble(parseAddition());
    }
    if (check(TokenType.LE)) {
      advance();
      return toDouble(left) <= toDouble(parseAddition());
    }
    return left;
  }

  private Object parseAddition() {
    Object left = parseUnary();
    while (check(TokenType.PLUS) || check(TokenType.MINUS)) {
      Token op = advance();
      Object right = parseUnary();
      if (op.type == TokenType.PLUS) {
        left = toDouble(left) + toDouble(right);
      } else {
        left = toDouble(left) - toDouble(right);
      }
    }
    return left;
  }

  private Object parseUnary() {
    if (match(TokenType.NOT)) {
      return !toBoolean(parseUnary());
    }
    if (match(TokenType.MINUS)) {
      return -toDouble(parseUnary());
    }
    return parsePrimary();
  }

  private Object parsePrimary() {
    if (check(TokenType.NUMBER)) {
      String val = advance().value;
      if (val.contains(".")) {
        return Double.parseDouble(val);
      }
      return Integer.parseInt(val);
    }
    if (check(TokenType.STRING)) {
      return advance().value;
    }
    if (check(TokenType.LPAREN)) {
      advance();
      Object expr = parseOrExpr();
      if (check(TokenType.RPAREN)) {
        advance();
      }
      return expr;
    }
    if (check(TokenType.DOLLAR)) {
      advance();
      return parseDollarPath();
    }
    if (check(TokenType.IDENT)) {
      String name = advance().value;
      if ("true".equals(name)) {
        return true;
      }
      if ("false".equals(name)) {
        return false;
      }
      if ("null".equals(name)) {
        return null;
      }
      if (check(TokenType.LPAREN)) {
        return parseFunctionCall(name);
      }
      List<String> path = new ArrayList<>();
      path.add(name);
      while (check(TokenType.DOT)) {
        advance();
        if (check(TokenType.IDENT)) {
          path.add(advance().value);
        }
      }
      return resolvePropertyPath(path.toArray(new String[0]));
    }
    return null;
  }

  private Object parseDollarPath() {
    List<String> path = new ArrayList<>();
    if (check(TokenType.IDENT)) {
      path.add(advance().value);
    }
    while (check(TokenType.DOT)) {
      advance();
      if (check(TokenType.IDENT)) {
        path.add(advance().value);
      }
    }
    if (path.isEmpty()) {
      return null;
    }
    if ("params".equals(path.getFirst())) {
      if (path.size() > 1) {
        return state.getParam(path.get(1));
      }
      return state.params();
    }
    return resolvePropertyPath(path.toArray(new String[0]));
  }

  private Object parseFunctionCall(String name) {
    advance(); // consume '('
    List<Object> args = new ArrayList<>();
    if (!check(TokenType.RPAREN)) {
      args.add(parseOrExpr());
      while (check(TokenType.COMMA)) {
        advance();
        args.add(parseOrExpr());
      }
    }
    if (check(TokenType.RPAREN)) {
      advance();
    }
    return callFunction(name, args);
  }

  // ── Property resolution ────────────────────────────────────────────────────

  private Object resolvePropertyPath(String[] parts) {
    if (parts.length == 0) {
      return null;
    }
    String root = parts[0];
    if ("params".equals(root)) {
      if (parts.length == 1) {
        return state.params();
      }
      Object v = state.getParam(parts[1]);
      for (int i = 2; i < parts.length && v instanceof Map<?, ?> map; i++) {
        v = map.get(parts[i]);
      }
      return v;
    }
    Object current = state.getVariable(root);
    if (current == null && state.players().containsKey(root)) {
      current = playerAsMap(state.player(root));
    }
    if (current == null && state.hasZone(root)) {
      current = state.zone(root);
    }
    for (int i = 1; i < parts.length && current != null; i++) {
      String key = parts[i];
      if (current instanceof Map<?, ?> map) {
        current = map.get(key);
      } else if (current instanceof PlayerState ps) {
        current = getPlayerProperty(ps, key);
      } else if (current instanceof ZoneState zs) {
        current = getZoneProperty(zs, key);
      } else {
        current = null;
      }
    }
    return current;
  }

  private Map<String, Object> playerAsMap(PlayerState ps) {
    return Map.of(
        "id", ps.playerId(),
        "role", ps.role(),
        "type", ps.type(),
        "balance", ps.balance(),
        "currentBet", ps.currentBet(),
        "bet", ps.currentBet(),
        "score", ps.score(),
        "active", ps.isActive());
  }

  /**
   * Reads a supported player property by authored key.
   *
   * @param ps player state to inspect
   * @param key property key
   * @return property value, or null when unsupported
   */
  public Object getPlayerProperty(PlayerState ps, String key) {
    return switch (key) {
      case "id" -> ps.playerId();
      case "role" -> ps.role();
      case "type" -> ps.type();
      case "balance" -> ps.balance();
      case "currentBet", "bet" -> ps.currentBet();
      case "score" -> ps.score();
      case "active" -> ps.isActive();
      default -> null;
    };
  }

  private Object getZoneProperty(ZoneState zs, String key) {
    return switch (key) {
      case "size" -> zs.size();
      case "empty" -> zs.isEmpty();
      default -> null;
    };
  }

  // ── Built-in functions ─────────────────────────────────────────────────────

  private Object callFunction(String name, List<Object> args) {
    return functionRegistry.require(name).apply(functionContext, args);
  }

  /**
   * Computes the best hand total for cards in a zone. For multi-valued cards (like Aces), maximizes
   * the total without exceeding the bust threshold parameter.
   */
  public int computeHandTotal(String zoneId) {
    ZoneState zone = state.zone(zoneId);
    int baseTotal = 0;
    int flexCount = 0;
    int flexDelta = 0;

    for (CardInstance ci : zone.cards()) {
      CardTemplate template = state.getCardTemplate(ci.cardTypeId());
      if (template == null || template.values() == null || template.values().isEmpty()) {
        continue;
      }
      List<Integer> vals = template.values();
      baseTotal += vals.getFirst();
      if (vals.size() > 1) {
        flexCount++;
        flexDelta = vals.get(1) - vals.getFirst();
      }
    }

    Object bustParam = state.getParam("bustThreshold");
    int threshold = bustParam instanceof Number n
        ? n.intValue()
        : GameDefaults.DEFAULT_BUST_THRESHOLD;

    int total = baseTotal;
    for (int i = 0; i < flexCount; i++) {
      if (total + flexDelta <= threshold) {
        total += flexDelta;
      }
    }
    return total;
  }

  /**
   * Counts cards in a runtime zone.
   *
   * @param zoneId runtime zone id
   * @return card count
   */
  public int countCards(String zoneId) {
    return state.zone(zoneId).size();
  }

  /**
   * Returns whether a zone contains a card matching a property value.
   *
   * @param zoneId runtime zone id
   * @param property card property name
   * @param value expected property value
   * @return true when at least one card matches
   */
  public boolean hasMatch(String zoneId, String property, String value) {
    return countMatch(zoneId, property, value) > 0;
  }

  /**
   * Counts cards in a zone matching a property value.
   *
   * @param zoneId runtime zone id
   * @param property card property name
   * @param value expected property value
   * @return matching card count
   */
  public int countMatch(String zoneId, String property, String value) {
    ZoneState zone = state.zone(zoneId);
    int count = 0;
    for (CardInstance ci : zone.cards()) {
      CardTemplate t = state.getCardTemplate(ci.cardTypeId());
      if (t != null && value.equals(getCardProperty(t, property))) {
        count++;
      }
    }
    return count;
  }

  /**
   * Reads a property from the top card in a zone.
   *
   * @param zoneId runtime zone id
   * @param property card property name
   * @return property value, or null when unavailable
   */
  public Object topCardProp(String zoneId, String property) {
    ZoneState zone = state.zone(zoneId);
    if (zone.isEmpty()) {
      return null;
    }
    CardTemplate t = state.getCardTemplate(zone.peekTop().cardTypeId());
    return t == null ? null : getCardProperty(t, property);
  }

  /**
   * Returns true if any rank in the zone has at least {@code groupSize} cards.
   */
  public boolean hasGroup(String zoneId, int groupSize) {
    return findGroupRank(zoneId, groupSize) != null;
  }

  /**
   * Returns the rank of the first group with at least {@code groupSize} same-rank cards,
   * or null if no such group exists.
   */
  public String findGroupRank(String zoneId, int groupSize) {
    ZoneState zone = state.zone(zoneId);
    Map<String, Integer> rankCounts = new java.util.LinkedHashMap<>();
    for (CardInstance ci : zone.cards()) {
      CardTemplate t = state.getCardTemplate(ci.cardTypeId());
      if (t != null) {
        rankCounts.merge(t.rank(), 1, Integer::sum);
      }
    }
    for (Map.Entry<String, Integer> e : rankCounts.entrySet()) {
      if (e.getValue() >= groupSize) {
        return e.getKey();
      }
    }
    return null;
  }

  /**
   * Counts non-dealer players.
   *
   * @return non-dealer player count
   */
  public int playerCount() {
    int count = 0;
    for (PlayerState ps : state.players().values()) {
      if (!"Dealer".equals(ps.role())) {
        count++;
      }
    }
    return count;
  }

  /**
   * Returns the player id at the given turn order index, wrapping for out-of-bounds indices.
   */
  public String playerAt(int index) {
    List<String> order = state.turnOrder();
    if (order.isEmpty()) {
      return "";
    }
    int n = order.size();
    int wrapped = ((index % n) + n) % n;
    return order.get(wrapped);
  }

  /**
   * Evaluates a 5-card poker hand and returns a numeric score. Higher is better.
   * Encoding: handRank (0-9) * 10^8, then card values in group-priority order.
   */
  public int evaluatePokerHand(String zoneId) {
    ZoneState zone = state.zone(zoneId);
    List<CardInstance> cards = zone.cards();
    if (cards.size() < PokerHandEncoding.POKER_HAND_SIZE) {
      return 0;
    }

    int n = PokerHandEncoding.POKER_HAND_SIZE;
    int[] vals = new int[n];
    String[] suits = new String[n];
    for (int i = 0; i < n; i++) {
      CardTemplate t = state.getCardTemplate(cards.get(i).cardTypeId());
      vals[i] = t != null && t.values() != null && !t.values().isEmpty()
          ? t.values().getFirst() : 0;
      suits[i] = t != null ? t.suit() : "";
    }

    java.util.Arrays.sort(vals);
    int[] desc = new int[n];
    for (int i = 0; i < n; i++) {
      desc[i] = vals[n - 1 - i];
    }

    boolean flush = suits[0].equals(suits[1]) && suits[1].equals(suits[2])
        && suits[2].equals(suits[3]) && suits[3].equals(suits[4]);
    boolean straight = desc[0] - desc[1] == 1 && desc[1] - desc[2] == 1
        && desc[2] - desc[3] == 1 && desc[3] - desc[4] == 1;
    boolean aceLow = desc[0] == PokerHandEncoding.ACE_VALUE
        && desc[1] == PokerHandEncoding.ACE_LOW_STRAIGHT_HIGH
        && desc[2] == PokerHandEncoding.ACE_LOW_STRAIGHT_NEXT
        && desc[3] == PokerHandEncoding.ACE_LOW_STRAIGHT_MID
        && desc[4] == PokerHandEncoding.ACE_LOW_STRAIGHT_LOW;
    if (aceLow) {
      straight = true;
    }

    Map<Integer, Integer> counts = new java.util.LinkedHashMap<>();
    for (int v : desc) {
      counts.merge(v, 1, Integer::sum);
    }
    List<Map.Entry<Integer, Integer>> groups = new java.util.ArrayList<>(counts.entrySet());
    groups.sort((a, b) -> a.getValue() != b.getValue()
        ? b.getValue() - a.getValue() : b.getKey() - a.getKey());

    int handRank;
    if (straight && flush) {
      handRank = desc[0] == PokerHandEncoding.ACE_VALUE && !aceLow
          ? PokerHandEncoding.TIER_STRAIGHT_FLUSH_ACE_HIGH
          : PokerHandEncoding.TIER_STRAIGHT_FLUSH;
    } else if (groups.getFirst().getValue() == 4) {
      handRank = PokerHandEncoding.TIER_FOUR_KIND;
    } else if (groups.getFirst().getValue() == 3 && groups.size() >= 2
        && groups.get(1).getValue() >= 2) {
      handRank = PokerHandEncoding.TIER_FULL_HOUSE;
    } else if (flush) {
      handRank = PokerHandEncoding.TIER_FLUSH;
    } else if (straight) {
      handRank = PokerHandEncoding.TIER_STRAIGHT;
    } else if (groups.getFirst().getValue() == 3) {
      handRank = PokerHandEncoding.TIER_THREE_KIND;
    } else if (groups.getFirst().getValue() == 2 && groups.size() >= 2
        && groups.get(1).getValue() == 2) {
      handRank = PokerHandEncoding.TIER_TWO_PAIR;
    } else if (groups.getFirst().getValue() == 2) {
      handRank = PokerHandEncoding.TIER_ONE_PAIR;
    } else {
      handRank = PokerHandEncoding.TIER_HIGH_CARD;
    }

    int score = handRank * PokerHandEncoding.HAND_CATEGORY_MULTIPLIER;
    int mult = PokerHandEncoding.KICKER_MULTIPLIER;
    for (Map.Entry<Integer, Integer> g : groups) {
      score += g.getKey() * mult;
      mult /= PokerHandEncoding.KICKER_SCALE_DIVISOR;
    }
    return score;
  }

  /**
   * Evaluates a 5-card ace-to-five lowball hand and returns a numeric score. Lower is better.
   * Straights and flushes are ignored; aces are always treated as low.
   */
  public int evaluateAceToFiveLowHand(String zoneId) {
    ZoneState zone = state.zone(zoneId);
    List<CardInstance> cards = zone.cards();
    if (cards.size() < PokerHandEncoding.POKER_HAND_SIZE) {
      return Integer.MAX_VALUE;
    }

    int[] values = new int[PokerHandEncoding.POKER_HAND_SIZE];
    for (int i = 0; i < PokerHandEncoding.POKER_HAND_SIZE; i++) {
      CardTemplate template = state.getCardTemplate(cards.get(i).cardTypeId());
      values[i] = aceToFiveValue(template);
    }
    java.util.Arrays.sort(values);

    Map<Integer, Integer> counts = new java.util.LinkedHashMap<>();
    for (int i = values.length - 1; i >= 0; i--) {
      counts.merge(values[i], 1, Integer::sum);
    }

    List<Integer> groupSizes = new java.util.ArrayList<>(counts.values());
    groupSizes.sort(java.util.Comparator.reverseOrder());

    int categoryScore = aceToFiveCategory(groupSizes);

    int tiebreakScore = 0;
    for (int i = values.length - 1; i >= 0; i--) {
      tiebreakScore = tiebreakScore * 15 + values[i];
    }

    return categoryScore * 1_000_000 + tiebreakScore;
  }

  /**
   * Evaluates the best 5-card Omaha hand enforcing the PLO constraint: exactly 2 cards
   * from the hole zone and exactly 3 from the community zone. Returns
   * {@link PokerHandEncoding#PRE_FLOP_SENTINEL} when fewer than 3 community cards are
   * available, signaling "don't fold yet" to AI.
   */
  public int bestOmahaHand(String holeZoneId, String communityZoneId) {
    List<CardInstance> holeCards = state.zone(holeZoneId).cards();
    List<CardInstance> communityCards = state.zone(communityZoneId).cards();

    if (communityCards.size() < 3 || holeCards.size() < 2) {
      return PokerHandEncoding.PRE_FLOP_SENTINEL;
    }

    int best = 0;
    for (int[] holeCombo : combinations(holeCards.size(), 2)) {
      for (int[] commCombo : combinations(communityCards.size(), 3)) {
        List<CardInstance> hand = new java.util.ArrayList<>(5);
        for (int i : holeCombo) {
          hand.add(holeCards.get(i));
        }
        for (int i : commCombo) {
          hand.add(communityCards.get(i));
        }
        int score = scoreHand(hand, new int[]{0, 1, 2, 3, 4});
        if (score > best) {
          best = score;
        }
      }
    }
    return best;
  }

  /**
   * Evaluates the best 5-card poker hand from hole cards + community cards combined.
   * Uses C(n,5) combination search. Returns 200,000,000 when fewer than 5 total cards
   * (pre-flop), signaling "don't fold yet" to AI.
   */
  public int bestPokerHand(String holeZoneId, String communityZoneId) {
    ZoneState holeZone = state.zone(holeZoneId);
    ZoneState communityZone = state.zone(communityZoneId);
    List<CardInstance> allCards = new java.util.ArrayList<>();
    allCards.addAll(holeZone.cards());
    allCards.addAll(communityZone.cards());

    if (allCards.size() < PokerHandEncoding.POKER_HAND_SIZE) {
      return PokerHandEncoding.PRE_FLOP_SENTINEL;
    }

    int best = 0;
    List<int[]> combos = combinations(
        allCards.size(), PokerHandEncoding.POKER_HAND_SIZE);
    for (int[] combo : combos) {
      int score = scoreHand(allCards, combo);
      if (score > best) {
        best = score;
      }
    }
    return best;
  }

  private int scoreHand(List<CardInstance> allCards, int[] indices) {
    int n = PokerHandEncoding.POKER_HAND_SIZE;
    int[] vals = new int[n];
    String[] suits = new String[n];
    for (int i = 0; i < n; i++) {
      CardTemplate t = state.getCardTemplate(allCards.get(indices[i]).cardTypeId());
      vals[i] = t != null && t.values() != null && !t.values().isEmpty()
          ? t.values().getFirst() : 0;
      suits[i] = t != null ? t.suit() : "";
    }
    java.util.Arrays.sort(vals);
    int[] desc = new int[n];
    for (int i = 0; i < n; i++) {
      desc[i] = vals[n - 1 - i];
    }

    boolean flush = suits[0].equals(suits[1]) && suits[1].equals(suits[2])
        && suits[2].equals(suits[3]) && suits[3].equals(suits[4]);
    boolean straight = desc[0] - desc[1] == 1 && desc[1] - desc[2] == 1
        && desc[2] - desc[3] == 1 && desc[3] - desc[4] == 1;
    boolean aceLow = desc[0] == PokerHandEncoding.ACE_VALUE
        && desc[1] == PokerHandEncoding.ACE_LOW_STRAIGHT_HIGH
        && desc[2] == PokerHandEncoding.ACE_LOW_STRAIGHT_NEXT
        && desc[3] == PokerHandEncoding.ACE_LOW_STRAIGHT_MID
        && desc[4] == PokerHandEncoding.ACE_LOW_STRAIGHT_LOW;
    if (aceLow) {
      straight = true;
    }

    Map<Integer, Integer> counts = new java.util.LinkedHashMap<>();
    for (int v : desc) {
      counts.merge(v, 1, Integer::sum);
    }
    List<Map.Entry<Integer, Integer>> groups = new java.util.ArrayList<>(counts.entrySet());
    groups.sort((a, b) -> a.getValue() != b.getValue()
        ? b.getValue() - a.getValue() : b.getKey() - a.getKey());

    int handRank;
    if (straight && flush) {
      handRank = desc[0] == PokerHandEncoding.ACE_VALUE && !aceLow
          ? PokerHandEncoding.TIER_STRAIGHT_FLUSH_ACE_HIGH
          : PokerHandEncoding.TIER_STRAIGHT_FLUSH;
    } else if (groups.getFirst().getValue() == 4) {
      handRank = PokerHandEncoding.TIER_FOUR_KIND;
    } else if (groups.getFirst().getValue() == 3 && groups.size() >= 2
        && groups.get(1).getValue() >= 2) {
      handRank = PokerHandEncoding.TIER_FULL_HOUSE;
    } else if (flush) {
      handRank = PokerHandEncoding.TIER_FLUSH;
    } else if (straight) {
      handRank = PokerHandEncoding.TIER_STRAIGHT;
    } else if (groups.getFirst().getValue() == 3) {
      handRank = PokerHandEncoding.TIER_THREE_KIND;
    } else if (groups.getFirst().getValue() == 2 && groups.size() >= 2
        && groups.get(1).getValue() == 2) {
      handRank = PokerHandEncoding.TIER_TWO_PAIR;
    } else if (groups.getFirst().getValue() == 2) {
      handRank = PokerHandEncoding.TIER_ONE_PAIR;
    } else {
      handRank = PokerHandEncoding.TIER_HIGH_CARD;
    }

    int score = handRank * PokerHandEncoding.HAND_CATEGORY_MULTIPLIER;
    int mult = PokerHandEncoding.KICKER_MULTIPLIER;
    for (Map.Entry<Integer, Integer> g : groups) {
      score += g.getKey() * mult;
      mult /= PokerHandEncoding.KICKER_SCALE_DIVISOR;
    }
    return score;
  }

  private int aceToFiveValue(CardTemplate template) {
    if (template == null || template.values() == null || template.values().isEmpty()) {
      return 0;
    }
    if ("Ace".equalsIgnoreCase(template.rank())
        || (template.tags() != null && template.tags().contains("ace"))
        || template.values().contains(PokerHandEncoding.ACE_VALUE)) {
      return 1;
    }
    return template.values().getFirst();
  }

  private int aceToFiveCategory(List<Integer> groupSizes) {
    int largestGroup = groupSizes.isEmpty() ? 0 : groupSizes.getFirst();
    int secondGroup = groupSizes.size() > 1 ? groupSizes.get(1) : 0;

    if (largestGroup == 1) {
      return 0;
    }
    if (largestGroup == 2 && secondGroup == 1) {
      return 1;
    }
    if (largestGroup == 2) {
      return 2;
    }
    if (largestGroup == 3 && secondGroup == 1) {
      return 3;
    }
    if (largestGroup == 3) {
      return 4;
    }
    if (largestGroup == 4) {
      return 5;
    }
    return 6;
  }

  private List<int[]> combinations(int n, int k) {
    List<int[]> result = new java.util.ArrayList<>();
    combHelper(result, new int[k], 0, 0, n, k);
    return result;
  }

  private void combHelper(List<int[]> result, int[] current, int start, int idx, int n, int k) {
    if (idx == k) {
      result.add(current.clone());
      return;
    }
    for (int i = start; i < n; i++) {
      current[idx] = i;
      combHelper(result, current, i + 1, idx + 1, n, k);
    }
  }

  /**
   * Counts active non-dealer players.
   *
   * @return active player count
   */
  public int countActivePlayers() {
    int count = 0;
    for (PlayerState ps : state.players().values()) {
      if (ps.isActive() && !"Dealer".equals(ps.role())) {
        count++;
      }
    }
    return count;
  }

  /**
   * Lists active non-dealer player ids.
   *
   * @return active player ids
   */
  public List<String> getActivePlayerList() {
    List<String> result = new java.util.ArrayList<>();
    for (PlayerState ps : state.players().values()) {
      if (ps.isActive() && !"Dealer".equals(ps.role())) {
        result.add(ps.playerId());
      }
    }
    return result;
  }

  /**
   * Returns the instanceId of the first card in a zone matching the given property/value,
   * or empty string if none found.
   */
  public String findMatch(String zoneId, String property, String value) {
    ZoneState zone = state.zone(zoneId);
    for (CardInstance ci : zone.cards()) {
      CardTemplate t = state.getCardTemplate(ci.cardTypeId());
      if (t != null && value.equals(getCardProperty(t, property))) {
        return ci.instanceId();
      }
    }
    return "";
  }

  /**
   * Returns the most common suit among cards in a zone, excluding "Wild" suits.
   * Useful for AI color selection in UNO.
   */
  public String mostCommonSuit(String zoneId) {
    ZoneState zone = state.zone(zoneId);
    Map<String, Integer> suitCounts = new java.util.LinkedHashMap<>();
    for (CardInstance ci : zone.cards()) {
      CardTemplate t = state.getCardTemplate(ci.cardTypeId());
      if (t != null && !"Wild".equalsIgnoreCase(t.suit())) {
        suitCounts.merge(t.suit(), 1, Integer::sum);
      }
    }
    String best = "Red";
    int bestCount = 0;
    for (Map.Entry<String, Integer> e : suitCounts.entrySet()) {
      if (e.getValue() > bestCount) {
        bestCount = e.getValue();
        best = e.getKey();
      }
    }
    return best;
  }

  /**
   * Resolves a named property from a card template. Supported properties: rank, suit, color, id,
   * name.
   */
  public String getCardProperty(CardTemplate template, String property) {
    return switch (property) {
      case "rank" -> template.rank();
      case "suit" -> template.suit();
      case "color" -> template.color();
      case "id" -> template.id();
      case "name" -> template.name();
      default -> null;
    };
  }

  /**
   * Builds the integer range [0, n).
   *
   * @param n exclusive upper bound
   * @return integer range
   */
  public List<Integer> buildRange(int n) {
    List<Integer> list = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      list.add(i);
    }
    return list;
  }

  // ── Type coercion ──────────────────────────────────────────────────────────

  private boolean toBoolean(Object o) {
    if (o instanceof Boolean b) {
      return b;
    }
    if (o instanceof Number n) {
      return n.doubleValue() != 0;
    }
    return o != null;
  }

  private double toDouble(Object o) {
    if (o instanceof Number n) {
      return n.doubleValue();
    }
    if (o instanceof String s) {
      try {
        return Double.parseDouble(s);
      } catch (NumberFormatException e) {
        return 0;
      }
    }
    return 0;
  }

  private boolean compareEqual(Object a, Object b) {
    if (a == null && b == null) {
      return true;
    }
    if (a == null || b == null) {
      return false;
    }
    if (a instanceof Number && b instanceof Number) {
      return ((Number) a).doubleValue() == ((Number) b).doubleValue();
    }
    return String.valueOf(a).equals(String.valueOf(b));
  }
}
