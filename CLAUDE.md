# security-architecture-graph

Application locale de modélisation d'architecture (zones, composants, flux, données transverses, scénarios) avec
exports destinés à un outil de rédaction. Voir [README.md](README.md).

## Remplir un modèle via l'API

Utiliser la compétence `modeliser-architecture` (`.claude/skills/modeliser-architecture/SKILL.md`). Le mode d'emploi
complet de l'API est servi par `GET /api/guide` (source : `backend/src/main/resources/agent-guide.md`).

## Développement

- Back : Spring Boot 4 / Java 25 / Jackson 3 (`tools.jackson.*`), package `io.sag`.
  - `model/` : records du modèle et énumérations documentées (`Labelled`) — toute nouvelle valeur d'énumération
    apparaît automatiquement dans `GET /api/catalog` et dans l'UI.
  - `storage/ModelService` : toutes les écritures passent par `persist()` (résolution des références par nom,
    placement automatique, validation, révision).
  - `analysis/` : validation référentielle et analyse (constats, lignage) ; `export/` : bundle, Markdown, Mermaid,
    PlantUML, DOT ; `layout/AutoLayout` : placement.
- Front : Vue 3 + Vite + Vue Flow (`frontend/src`). `editor.ts` porte l'état, la sauvegarde automatique et la
  synchronisation ; `graph.ts` les conversions modèle ⇄ graphe (positions absolues dans le modèle, relatives au parent
  dans Vue Flow).
- Toute évolution du modèle doit être reportée dans : records Java, `frontend/src/types.ts`, formulaires de
  l'inspecteur, `agent-guide.md`, et si pertinent les exporteurs.
- Vérification : `./gradlew build` (tests back + build front) et `./gradlew :frontend:testFrontend`.
  `JAVA_HOME` doit pointer sur un JDK 25.
- Textes de l'interface, commentaires et documentation en français.
