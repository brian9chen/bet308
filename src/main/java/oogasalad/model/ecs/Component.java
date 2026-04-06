package oogasalad.model.ecs;

/**
 * Marker for ECS data attached to an {@linkplain World entity}. Concrete components hold state only;
 * systems own behavior in later migration stages.
 */
public interface Component {}
