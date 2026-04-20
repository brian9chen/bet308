package oogasalad.model.authoring;

import java.util.List;

/**
 * Immutable card template defining a card type's identity and properties. Cards in play are
 * instances of a template; multiple instances may share the same template.
 *
 * @param id unique type key, e.g. {@code "hearts_ace"}
 * @param name display name, e.g. {@code "Ace of Hearts"}
 * @param suit suit or color family
 * @param rank face value or action name
 * @param color card color for rule matching
 * @param values numeric values this card can represent (multi-valued for cards like Aces)
 * @param tags arbitrary tags for rule logic, e.g. {@code ["ace", "face"]}
 * @param frontImage asset path for face-up display
 * @param backImage asset path for face-down display
 * @author Michael Lei
 */
public record CardTemplate(
    String id,
    String name,
    String suit,
    String rank,
    String color,
    List<Integer> values,
    List<String> tags,
    String frontImage,
    String backImage
) {}
