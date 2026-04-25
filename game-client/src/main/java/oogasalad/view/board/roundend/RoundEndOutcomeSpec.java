package oogasalad.view.board.roundend;

/**
 * Maps one setResult token to popup image file, bundle key, and text-fallback CSS class.
 *
 * @author Michael Setji
 */
public record RoundEndOutcomeSpec(
    String engineToken,
    String popupImageFileName,
    String messageBundleKey,
    String bannerStyleClass) {}
