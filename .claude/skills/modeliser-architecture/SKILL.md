---
name: modeliser-architecture
description: Modéliser ou compléter une architecture (zones, composants, flux de données, objets de données, scénarios) dans l'application security-architecture-graph via son API HTTP locale, puis récupérer les exports (document bundle, Markdown, diagrammes). À utiliser quand on demande de décrire, cartographier, importer ou documenter un système d'information, ou de remplir/modifier un modèle de l'application.
---

# Modéliser une architecture via l'API locale

## 1. S'assurer que l'application tourne

```bash
curl -sf http://localhost:8090/actuator/health
```

Si elle ne répond pas, la démarrer depuis la racine du dépôt (en arrière-plan) :

- Docker : `docker compose up -d --build`
- ou Gradle (JDK 25) : `./gradlew :backend:bootRun` (lancer en tâche de fond, prêt quand `/actuator/health` répond `UP`)

Le port peut être changé avec `SAG_PORT`. Aucune authentification.

## 2. Lire le mode d'emploi et le vocabulaire

```bash
curl -s http://localhost:8090/api/guide     # règles, endpoints, format de chaque élément, exemple de lot
curl -s http://localhost:8090/api/catalog   # valeurs autorisées des énumérations
curl -s http://localhost:8090/api/models    # modèles existants
```

Le guide fait foi ; le résumé ci-dessous ne le remplace pas.

## 3. Construire le modèle

- Créer le modèle : `POST /api/models` avec `{"id": "...", "name": "...", "description": "...", "context": {...}}`
  (ou réutiliser un modèle existant).
- Envoyer le contenu par lots : `POST /api/models/{id}/batch` avec `dataObjects`, `zones`, `components`, `flows`,
  `scenarios` (et `delete`). Un élément dont l'`id` existe est fusionné (seuls les champs envoyés changent).
- Choisir des identifiants courts et stables (`order-svc`, `orders-db`, `f-order-event`) ; les références
  (`zoneId`, `sourceId`, `dataObjectIds`…) peuvent aussi être données par nom exact.
- Ne pas envoyer de positions : le placement est automatique. Pour réorganiser tout le diagramme :
  `POST /api/models/{id}/layout?mode=full`.
- Écrire les corps JSON dans un fichier temporaire et utiliser `curl -d @fichier.json` pour les gros lots.

Une réponse `400` liste les problèmes dans `issues[]` (référence inconnue, identifiant dupliqué, valeur
d'énumération invalide) : corriger et renvoyer — rien n'a été écrit.

## 4. Règles de modélisation

- Un flux va de la source vers la cible dans le sens de la donnée (ou de l'appel pour du synchrone).
- Un échange via broker = deux flux (producteur → broker, broker → consommateur) avec le même `channel`.
- Une seule `SOURCE_OF_TRUTH` par objet de données ; les autres détenteurs sont `STORES_COPY`, `PROCESSES`, etc.
- Renseigner `trustLevel` sur les zones de premier niveau ; les sous-zones en héritent.
- Laisser `scope` vide sur les flux : il est déduit (externe si une extrémité est un tiers, un SaaS ou dans une zone
  Internet/partenaire).
- Ne jamais inventer une information inconnue (chiffrement, authentification…) : utiliser `UNKNOWN` ou laisser vide,
  et le signaler à l'utilisateur.

## 5. Vérifier et restituer

```bash
curl -s http://localhost:8090/api/models/{id}/analysis    # constats : manques de modélisation et risques
curl -s http://localhost:8090/api/models/{id}/export/bundle -o bundle.json
curl -s http://localhost:8090/api/models/{id}/export/markdown
```

Traiter les constats de modélisation (`FLOW_WITHOUT_DATA`, `DATA_WITHOUT_SOURCE_OF_TRUTH`, `ISOLATED_COMPONENT`,
`FLOW_WITHOUT_PROTOCOL`) quand l'information est connue ; rapporter les constats de sécurité sans les « corriger ».
Indiquer à l'utilisateur l'URL de l'éditeur : `http://localhost:8090/#/m/{id}` (il se met à jour automatiquement).
