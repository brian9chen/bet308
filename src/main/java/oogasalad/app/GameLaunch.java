package oogasalad.app;

/**
 * @author Lydia Jung
 */
public record GameLaunch(
    String definitionPath,
    String playerDisplayName,
    boolean networked,
    String serverHost,
    int serverPort) {}
