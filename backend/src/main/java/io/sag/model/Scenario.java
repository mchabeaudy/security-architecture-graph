package io.sag.model;

import java.util.List;

/** Scénario (parcours, cas d'usage) : suite ordonnée de flux racontant un processus de bout en bout. */
public record Scenario(String id, String name, String description, List<ScenarioStep> steps) {
    public Scenario {
        steps = Defaults.list(steps);
    }

    public record ScenarioStep(String flowId, String description) {}
}
