package oogasalad.model.config;

import oogasalad.model.rules.ActionType;

/**
 * @author andrewli
 * A simple data record. Represents a button (an action + a label + a styling class)
 * */
public record ActionButtonConfig(ActionType action, String label, String styleClass) {}