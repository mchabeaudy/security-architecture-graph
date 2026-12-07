# Guide de l'API — security-architecture-graph

API HTTP locale (sans authentification) pour modéliser une architecture : zones, composants, flux de données,
objets de données transverses et scénarios. Base : `http://localhost:8090` (variable `SAG_PORT`).
Tout ce qui est écrit par l'API apparaît dans l'éditeur web (rafraîchissement automatique toutes les 3 s).

## Démarrage rapide (agent)

```bash
BASE=http://localhost:8090/api
curl -s $BASE/catalog                       # valeurs autorisées pour chaque énumération
curl -s $BASE/models                        # modèles existants
curl -s -X POST $BASE/models -H 'Content-Type: application/json' \
  -d '{"id":"mon-si","name":"Mon SI","description":"..."}'
curl -s -X POST $BASE/models/mon-si/batch -H 'Content-Type: application/json' -d @lot.json
curl -s $BASE/models/mon-si/analysis        # constats et propriétés calculées
curl -s $BASE/models/mon-si/export/bundle   # export complet pour l'outil de rédaction
```

## Règles générales

- **Identifiants** : facultatifs. Absents, ils sont dérivés du nom (`"Service Commandes"` → `service-commandes`).
  Fournir ses propres identifiants courts et stables (`order-svc`, `orders-db`) est recommandé : ils servent de
  références. Format : `[A-Za-z0-9][A-Za-z0-9_.:-]*`, uniques sur tout le modèle (zones, composants, flux, données, scénarios).
- **Références par nom acceptées** : `zoneId`, `parentId`, `sourceId`, `targetId`, `dataObjectIds[]`,
  `dataUsages[].dataObjectId`, `steps[].flowId` peuvent contenir le nom exact (insensible à la casse) de l'élément visé.
- **Énumérations** insensibles à la casse ; liste dans `GET /api/catalog`.
- **Positions** : ne pas les fournir. Les éléments sans `layout` sont placés automatiquement dans leur zone.
  `POST /api/models/{id}/layout?mode=full` réorganise tout le diagramme.
- **Validation** : toute écriture qui rendrait le modèle incohérent (référence inconnue, identifiant dupliqué, cycle de
  zones, composant sans `type`) est refusée en `400` avec `issues[]` détaillant chaque problème. Rien n'est écrit.
- **Ordre de création** dans un même lot : données → zones → composants → flux → scénarios (géré par `/batch`).
- **Concurrence** : chaque écriture incrémente `revision`. `PUT /api/models/{id}` avec `revision` > 0 dans le corps
  échoue en `409` si le modèle a changé entre-temps ; les autres écritures sont fusionnées sur la dernière version.

## Endpoints

| Méthode | Chemin | Rôle |
|---|---|---|
| GET | `/api/catalog` | Vocabulaire : types de composant, natures de zone, niveaux de confiance, etc. |
| GET | `/api/models` | Liste résumée des modèles |
| POST | `/api/models` | Crée un modèle (`{"name":...}`) ou importe un modèle complet |
| GET / PUT / PATCH / DELETE | `/api/models/{id}` | Lire / remplacer / fusionner les champs racine (nom, description, contexte, tags) / supprimer |
| POST | `/api/models/{id}/duplicate` | Copie (`{"name": "..."}` facultatif) |
| GET | `/api/models/{id}/revision` | Révision courante |
| POST | `/api/models/{id}/batch` | Création/mise à jour **fusionnée** de plusieurs éléments + suppressions, en une révision |
| GET / POST | `/api/models/{id}/{collection}` | Lister / créer (ou remplacer si l'id existe) |
| GET / PUT / PATCH / DELETE | `/api/models/{id}/{collection}/{elementId}` | Lire / remplacer / fusionner / supprimer |
| POST | `/api/models/{id}/layout?mode=missing\|full` | Placement automatique |
| GET | `/api/models/{id}/validation` | Problèmes d'intégrité (normalement vide) |
| GET | `/api/models/{id}/analysis` | Statistiques, constats, propriétés calculées des flux, lignage des données |
| GET | `/api/models/{id}/export/{format}` | `json`, `bundle`, `markdown`, `mermaid`, `plantuml`, `dot`, `zip` (`?download=true`) |
| GET | `/api/models/{id}/snapshot.png` | Dernier rendu image enregistré depuis l'éditeur |

`{collection}` ∈ `zones`, `components`, `flows`, `data-objects`, `scenarios`.

Suppressions en cascade : supprimer un composant supprime ses flux (et les étapes de scénario correspondantes) ;
supprimer une zone rattache son contenu à la zone parente ; supprimer une donnée la retire des flux et des usages.

## Modèle de données

### Modèle (racine)
`id, name, description, version, tags[], properties{}, context{purpose, scope, stakeholders[], assumptions[], constraints[], glossary[]}`
+ collections `zones, components, flows, dataObjects, scenarios`. `revision, createdAt, updatedAt` sont gérés par le serveur.

### Zone — frontière de confiance, hébergement ou regroupement (imbriquable)
```json
{"id":"aws-eks","name":"Cluster EKS","kind":"K8S_CLUSTER","parentId":"aws","provider":"AWS",
 "trustLevel":"TRUSTED","description":"...","owner":"...","tags":[],"properties":{},"color":"#hex"}
```
`kind` : INTERNET, PARTNER_NETWORK, CLOUD_PROVIDER, CLOUD_REGION, VPC, SUBNET, DMZ, ON_PREMISE, DATACENTER,
K8S_CLUSTER, SAAS_TENANT, BUSINESS_DOMAIN, TEAM, OTHER.
`trustLevel` : UNTRUSTED < PARTNER < SEMI_TRUSTED < TRUSTED < RESTRICTED (hérité de la zone parente si absent).

### Composant
```json
{"id":"order-svc","name":"Service Commandes","type":"MICROSERVICE","technology":"Spring Boot",
 "zoneId":"aws-eks","description":"...","owner":"Équipe commande","criticality":"CRITICAL",
 "lifecycle":"ACTIVE","hosting":"CAAS",
 "dataUsages":[{"dataObjectId":"order","role":"SOURCE_OF_TRUTH","description":"..."}],
 "tags":[],"properties":{"repo":"git@..."}}
```
`type` (obligatoire) — acteurs : USER, EXTERNAL_ACTOR ; applications : WEB_APP, MOBILE_APP, API_GATEWAY,
MICROSERVICE, BACKEND_SERVICE, SERVERLESS_FUNCTION, BATCH_JOB, ETL, LEGACY_APP, MAINFRAME, SAAS, EXTERNAL_SYSTEM ;
messagerie : MESSAGE_BROKER, QUEUE, TOPIC, EVENT_BUS, ESB ; données : RELATIONAL_DB, DOCUMENT_DB, KEY_VALUE_DB, CACHE,
GRAPH_DB, TIME_SERIES_DB, SEARCH_ENGINE, DATA_WAREHOUSE, DATA_LAKE, OBJECT_STORAGE, FILE_SHARE ; infrastructure :
LOAD_BALANCER, CDN, FIREWALL, VPN_GATEWAY, IDENTITY_PROVIDER, SECRETS_VAULT, MONITORING ; analytique : BI_REPORTING,
ML_PLATFORM ; OTHER.
`criticality` : LOW, MEDIUM, HIGH, CRITICAL. `lifecycle` : PLANNED, IN_DEVELOPMENT, ACTIVE, LEGACY, DEPRECATED, RETIRED.
`hosting` : ON_PREMISE, IAAS, CAAS, PAAS, FAAS, SAAS, EXTERNAL, CLIENT_DEVICE.
`dataUsages[].role` : SOURCE_OF_TRUTH, STORES_COPY, PRODUCES, PROCESSES, CONSUMES, ARCHIVES.

### Flux — orienté de `sourceId` vers `targetId` (sens de la donnée, ou de l'appel pour du synchrone)
```json
{"id":"f-order-event","name":"OrderPlaced","sourceId":"order-svc","targetId":"kafka",
 "protocol":"Kafka","interaction":"ASYNC_EVENT","channel":"orders.placed.v1","bidirectional":false,
 "dataObjectIds":["order"],"encryption":"TLS","authentication":"SERVICE_ACCOUNT",
 "frequency":"temps réel","volume":"20k/jour","scope":null,"lifecycle":"ACTIVE","description":"..."}
```
`interaction` : SYNC_REQUEST, ASYNC_MESSAGE, ASYNC_EVENT, STREAMING, BATCH, FILE_TRANSFER, REPLICATION, USER_INTERACTION.
`encryption` : NONE, TLS, MTLS, VPN, APPLICATION_LEVEL, UNKNOWN.
`authentication` : NONE, API_KEY, BASIC, OAUTH2, OIDC, SAML, MTLS, KERBEROS, SERVICE_ACCOUNT, UNKNOWN.
`scope` : INTERNAL | EXTERNAL ; laisser `null` pour qu'il soit déduit (EXTERNAL si une extrémité est un tiers,
un SaaS, ou dans une zone Internet/partenaire/non fiable).
Un échange via broker se modélise en deux flux : producteur → broker, broker → consommateur (même `channel`).

### Objet de données (transverse)
```json
{"id":"customer","name":"Client","category":"PERSONAL","classification":"CONFIDENTIAL",
 "owner":"Marketing","format":"JSON","retention":"3 ans","regulations":["RGPD"],"description":"...","color":"#8e44ad"}
```
`category` : PERSONAL, SENSITIVE_PERSONAL, FINANCIAL, HEALTH, CREDENTIALS, BUSINESS, TECHNICAL, REFERENCE, ANALYTICS.
`classification` : PUBLIC < INTERNAL < CONFIDENTIAL < SECRET.

### Scénario — parcours ordonné de flux
```json
{"id":"sc-checkout","name":"Passage de commande","description":"...",
 "steps":[{"flowId":"f-api","description":"..."},{"flowId":"f-order-event"}]}
```

## Exemple de lot (`POST /api/models/{id}/batch`)

```json
{
  "dataObjects": [{"id":"order","name":"Commande","category":"BUSINESS","classification":"INTERNAL"}],
  "zones": [
    {"id":"aws","name":"AWS","kind":"CLOUD_PROVIDER","provider":"AWS","trustLevel":"TRUSTED"},
    {"id":"onprem","name":"Datacenter","kind":"ON_PREMISE","trustLevel":"RESTRICTED"}
  ],
  "components": [
    {"id":"order-svc","name":"Service Commandes","type":"MICROSERVICE","zoneId":"aws",
     "dataUsages":[{"dataObjectId":"order","role":"PRODUCES"}]},
    {"id":"kafka","name":"Kafka","type":"MESSAGE_BROKER","zoneId":"aws"},
    {"id":"erp","name":"ERP","type":"LEGACY_APP","zoneId":"onprem","lifecycle":"LEGACY",
     "dataUsages":[{"dataObjectId":"order","role":"SOURCE_OF_TRUTH"}]}
  ],
  "flows": [
    {"sourceId":"order-svc","targetId":"kafka","name":"OrderPlaced","interaction":"ASYNC_EVENT",
     "protocol":"Kafka","dataObjectIds":["order"],"encryption":"TLS","authentication":"SERVICE_ACCOUNT"},
    {"sourceId":"kafka","targetId":"ERP","name":"Intégration","interaction":"ASYNC_MESSAGE","dataObjectIds":["Commande"]}
  ],
  "delete": {"components": [], "flows": []}
}
```
Dans un lot, un élément dont l'`id` existe déjà est **fusionné** (seuls les champs fournis changent).

## Méthode conseillée pour modéliser un système existant

1. Lire `GET /api/catalog` puis créer le modèle avec son `context` (objectif, périmètre, contraintes).
2. Déclarer les objets de données transverses avec catégorie et classification.
3. Déclarer les zones (frontières de confiance et hébergement) avec `trustLevel`.
4. Déclarer les composants, leur zone, leur technologie, leur responsable et leurs `dataUsages`
   (une seule `SOURCE_OF_TRUTH` par donnée).
5. Déclarer les flux avec protocole, interaction, données transportées, chiffrement et authentification.
6. Regrouper les flux en scénarios pour les parcours clés.
7. Vérifier `GET /api/models/{id}/analysis` : traiter les constats `DATA_WITHOUT_SOURCE_OF_TRUTH`,
   `FLOW_WITHOUT_DATA`, `FLOW_WITHOUT_PROTOCOL`, `ISOLATED_COMPONENT` (manques de modélisation) ; les constats de
   sécurité (`SENSITIVE_DATA_UNENCRYPTED`, ...) décrivent le système réel et ne doivent pas être « corrigés » en inventant
   des valeurs. Utiliser `UNKNOWN` quand une information n'est pas connue.
8. `POST /api/models/{id}/layout?mode=full` si le diagramme doit être réorganisé.
