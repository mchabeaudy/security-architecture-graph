# Security Architecture Graph

Application web locale pour **modéliser une architecture de SI** — zones de confiance, hébergements cloud ou
on-premise, composants (microservices, brokers, bases de données, data lake, legacy, SaaS…), **flux de données**
internes et externes, **objets de données transverses** et **scénarios** — puis **exporter un modèle structuré**
qu'un autre outil (générateur de documents, LLM…) transformera en document explicatif.

L'application ne rédige pas le document final : elle fournit tout ce qu'il faut pour le produire (modèle brut, vue
résolue, analyse de sécurité, lignage des données, diagrammes texte et image).

![Rendu exporté du modèle d'exemple](docs/example-diagram.png)

## Démarrage

### Avec Docker (aucun prérequis hors Docker)

```bash
docker compose up -d --build
```

Puis ouvrir <http://localhost:8090>. Les modèles sont conservés dans le volume `sag-data`.
Pour travailler sur des fichiers du poste (versionner les modèles avec git, par exemple), remplacer le volume par un
montage et exécuter le conteneur avec votre utilisateur :

```yaml
    user: "1000:1000"        # résultat de `id -u`:`id -g`
    volumes:
      - ./data:/data         # créer ./data avant le lancement
```

### Avec Gradle (JDK 25 requis ; Node est téléchargé par Gradle)

```bash
./gradlew :backend:bootRun
```

Application sur <http://localhost:8090>, modèles dans `./data/models/*.json`.
Au premier démarrage, un modèle d'exemple complet est créé (plateforme e-commerce hybride AWS / on-premise / SaaS).

### Développement du front avec rechargement à chaud

```bash
./gradlew :backend:bootRun -PskipFrontend
```

```bash
cd frontend && npm install && npm run dev
```

Vite sert le front sur <http://localhost:5173> et relaie `/api` vers le back.

### Tests

```bash
./gradlew build
```

Construit le front, exécute les tests du back (JUnit) et produit `backend/build/libs/app.jar` (front embarqué).
Tests du front : `./gradlew :frontend:testFrontend` (Vitest).

### Configuration

| Variable | Défaut | Rôle |
|---|---|---|
| `SAG_PORT` | `8090` | Port HTTP |
| `SAG_BIND_ADDRESS` | `127.0.0.1` | Adresse d'écoute (`0.0.0.0` dans l'image Docker) |
| `SAG_DATA_DIR` | `./data` | Répertoire des modèles (`models/`) et rendus d'image (`snapshots/`) |
| `SAG_SEED_EXAMPLE` | `true` | Crée le modèle d'exemple si aucun modèle n'existe |

L'API n'a **pas d'authentification** : c'est un outil de poste de travail, qui n'écoute que sur la boucle locale.

## Ce que l'on peut modéliser

| Notion | Contenu |
|---|---|
| **Zone** | Frontière de confiance ou d'hébergement, imbriquable : Internet, réseau partenaire, fournisseur cloud, région, VPC, sous-réseau, DMZ, on-premise, datacenter, cluster Kubernetes, tenant SaaS, domaine métier, équipe. Niveau de confiance (non fiable → restreinte), fournisseur. |
| **Composant** | 40 types en 6 catégories : acteurs, applications (microservice, API gateway, serverless, batch, ETL, legacy, mainframe, SaaS, système externe…), messagerie (broker, file, topic, bus, ESB), données (relationnelle, documentaire, clé/valeur, cache, graphe, séries temporelles, recherche, entrepôt, data lake, stockage objet, partage de fichiers), infrastructure & sécurité (LB, CDN, WAF, VPN, IdP, coffre de secrets, supervision), analytique. Technologie, responsable, criticité, cycle de vie (dont legacy/déprécié), hébergement, données détenues avec leur rôle. |
| **Flux** | Orienté source → cible : interaction (synchrone, message, événement, streaming, batch, fichier, réplication, interaction utilisateur), protocole, canal (topic, file…), données transportées, chiffrement, authentification, portée interne/externe (déclarée ou déduite), fréquence, volume. |
| **Objet de données** | Donnée transverse : catégorie (personnelle, sensible, financière, santé, secrets, métier…), classification (public → secret), responsable, format, rétention, réglementations (RGPD, PCI-DSS…). |
| **Scénario** | Suite ordonnée de flux racontant un processus de bout en bout. |
| **Contexte** | Objectif, périmètre, parties prenantes, hypothèses, contraintes, glossaire. |

Tous les éléments acceptent des **tags** et des **propriétés libres** (clé/valeur) pour ce que le modèle ne prévoit pas.

## L'éditeur

- Palette (glisser-déposer) de zones et de composants, relier deux composants depuis leurs poignées pour créer un flux.
- Déplacer une zone déplace son contenu ; déposer un élément dans une zone l'y rattache ; zones redimensionnables.
- Codes visuels : couleur des flux selon la donnée la plus sensible transportée, trait selon le mode d'interaction,
  bordure des zones selon le niveau de confiance, alerte sur les flux sensibles non chiffrés.
- **Lignage** d'une donnée et **scénarios** mis en évidence sur le diagramme.
- **Analyse** : franchissements de frontières de confiance, données sensibles non chiffrées, flux externes sans
  authentification, legacy détenant des données sensibles, données sans source de vérité, composants isolés…
- Disposition automatique, annuler/rétablir (Ctrl+Z / Ctrl+Y), enregistrement automatique.
- **Synchronisation** : les modifications faites par l'API (par exemple par Claude) apparaissent dans l'éditeur en
  quelques secondes ; les éditions concurrentes sont détectées (révision du modèle).

## Exports

`GET /api/models/{id}/export/{format}` ou onglet **Export** :

| Format | Usage |
|---|---|
| `bundle` | **Document bundle** JSON pour l'outil de rédaction : guide de lecture, vue résolue (noms au lieu d'identifiants, libellés, phrases descriptives des flux), analyse, lignage des données, scénarios détaillés, vocabulaire, diagrammes texte. |
| `markdown` | Trame de dossier d'architecture (contexte, zones, composants, flux, données, scénarios avec diagrammes de séquence Mermaid, constats). |
| `json` | Modèle source, réimportable. |
| `mermaid` / `plantuml` / `dot` | Diagrammes texte (zones en sous-graphes). |
| `zip` | Tout ce qui précède + `diagram.png` / `diagram.svg` (rendu enregistré depuis l'éditeur). |

## Utilisation par Claude (ou tout agent)

L'API est conçue pour être remplie par un agent avec de simples requêtes HTTP :

- `GET /api/guide` : mode d'emploi complet (Markdown) — source :
  [backend/src/main/resources/agent-guide.md](backend/src/main/resources/agent-guide.md).
- `GET /api/catalog` : valeurs autorisées de chaque énumération, avec descriptions.
- `POST /api/models/{id}/batch` : création/mise à jour de nombreux éléments en un appel.
- Identifiants facultatifs (dérivés du nom), références acceptées par nom, placement automatique des éléments sans
  position, erreurs de validation détaillées (`issues[]`).

Dans ce dépôt, la compétence Claude Code [`modeliser-architecture`](.claude/skills/modeliser-architecture/SKILL.md)
décrit la marche à suivre ; un Claude ayant accès au projet peut l'utiliser pour démarrer l'application et la remplir.

## Architecture du projet

```
backend/    Spring Boot 4 (Java 25) — API REST, stockage fichier JSON, analyse, exports
frontend/   Vue 3 + Vite + Vue Flow — éditeur de diagrammes (embarqué dans le jar au build)
Dockerfile, docker-compose.yml
```
