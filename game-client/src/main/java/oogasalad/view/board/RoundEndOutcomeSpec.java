package oogasalad.view.board;

/** Maps one setResult token to popup image file, bundle key, and text-fallback CSS class. */
public record RoundEndOutcomeSpec(
    String engineToken,
    String popupImageFileName,
    String messageBundleKey,
    String bannerStyleClass) {}
