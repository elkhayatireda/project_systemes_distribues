# E-Bank : demande de crédit sécurisée

Application bancaire en microservices. Un client connecté dépose une demande de crédit depuis **Angular** ou depuis un **chatbot Telegram (via MCP)**. Un conseiller accepte ou refuse la demande, puis le client reçoit une notification transmise par **Apache Kafka**. Les accès sont protégés par **Keycloak**.

**Réalisé par :** Reda EL KHAYATI et Mostapha BAYI
**Encadré par :** Pr. Mohamed YOUSSFI

## Sommaire

1. [Architecture](#1-architecture)
2. [Lancement](#2-lancement)
3. [Comptes de démonstration](#3-comptes-de-démonstration)
4. [Configuration de Kafka](#4-configuration-de-kafka)
5. [Scénarios à tester](#5-scénarios-à-tester)
6. [Extension : suivi des demandes via Telegram](#6-extension--suivi-des-demandes-via-telegram)
7. [Tests automatisés](#7-tests-automatisés)
8. [Répartition du travail](#8-répartition-du-travail)

## 1. Architecture

![Schéma d'architecture](docs/architecture.png)

<details>
<summary>Source Mermaid du schéma</summary>

```mermaid
flowchart LR
    CLIENT(["Client"])
    ADVISOR(["Conseiller"])
    NG["Angular<br/>:4200"]
    TG["Telegram"]
    KC["Keycloak<br/>:8080"]
    GW["API Gateway<br/>:9999"]
    BOT["ebank-bot<br/>client MCP :8058"]
    CR["credit-service<br/>API REST + serveur MCP :8059"]
    NS["notification-service<br/>:8060"]
    K{{"Kafka<br/>topic credit-events"}}
    CRDB[("credit_db")]
    NSDB[("notification_db")]

    CLIENT --> NG
    CLIENT --> TG
    ADVISOR --> NG
    NG <-->|"connexion OIDC + PKCE"| KC
    NG ==>|"dépôt 1 : REST + JWT"| GW
    GW ==>|"REST + JWT"| CR
    TG -.->|"dépôt 2 : dialogue et confirmation"| BOT
    BOT -.->|"MCP : submitCreditRequest"| CR
    GW -->|"REST + JWT"| NS
    CR --> CRDB
    CR -->|"création et décision"| K
    K -->|"décision"| NS
    NS --> NSDB
    CR -.-|"clés publiques JWT"| KC
    NS -.-|"clés publiques JWT"| KC

    style CR fill:#dbeafe,stroke:#1d4ed8
    style K fill:#fef3c7,stroke:#b45309
    style KC fill:#dcfce7,stroke:#15803d
```

</details>

Trait épais : dépôt depuis Angular. Trait pointillé depuis Telegram : dépôt via MCP. Tous les services s'enregistrent aussi auprès d'Eureka, que la Gateway utilise pour les localiser.

### Rôle de chaque composant

| Composant | Port | Rôle |
| :--- | :--- | :--- |
| `ebank-frontend` | 4200 | Espace client et tableau de bord conseiller (Angular 19) |
| `gateway-service` | 9999 | Point d'entrée unique des API |
| `discovery-service` | 8761 | Annuaire des services (Eureka) |
| `credit-service` | 8059 | Demandes, décisions, indicateurs, association Telegram, serveur MCP |
| `notification-service` | 8060 | Consomme les décisions et enregistre les notifications |
| `ebank-bot` | 8058 | Chatbot Telegram et client MCP |
| `customer-service`, `ebank-service` | 8056, 8057 | Clients et comptes, exposés au chatbot via MCP |
| Keycloak | 8080 | Connexion, jetons JWT et rôles `CLIENT` / `CONSEILLER` |
| Kafka | 9092 | Topic `credit-events` |
| PostgreSQL | 5433, 5434 | Une base par service : `credit_db` et `notification_db` |

**Technologies :** Java 21, Spring Boot 4.1.1, Spring Cloud 2025.1.3, Spring AI 2.0.1, Angular 19, Keycloak 26.0.7, Kafka 3.8.1, PostgreSQL 16.

### Dépôt depuis Angular

```mermaid
sequenceDiagram
    actor C as Client
    participant A as Angular
    participant K as Keycloak
    participant G as Gateway
    participant S as credit-service
    participant Q as Kafka
    C->>A: Se connecter
    A->>K: OIDC avec PKCE
    K-->>A: Jeton JWT (rôle CLIENT)
    C->>A: Montant, durée, confirmation
    A->>G: POST /api/credits + JWT
    G->>S: POST /api/credits + JWT
    S->>S: Vérifie le JWT et enregistre (En attente)
    S-->>A: Référence CR-XXXXXX
    S->>Q: CREDIT_REQUEST_CREATED
```

### Dépôt depuis Telegram via MCP

```mermaid
sequenceDiagram
    actor C as Client
    participant A as Angular
    participant B as ebank-bot
    participant S as credit-service
    participant Q as Kafka
    C->>A: Générer un lien d'association
    A->>S: Demande un jeton (session authentifiée)
    S-->>A: Jeton à usage unique, valable 10 min
    C->>B: /start jeton
    B->>S: Associe le compte Telegram au client
    C->>B: Crédit, montant, durée
    B-->>C: Récapitulatif, confirmer ?
    C->>B: Oui
    B->>S: Outil MCP submitCreditRequest
    S->>S: Retrouve le client associé et enregistre
    S-->>B: Référence CR-XXXXXX
    B-->>C: Référence de la demande
    S->>Q: CREDIT_REQUEST_CREATED
```

### Sécurité

- `credit-service` et `notification-service` vérifient chaque JWT et appliquent les rôles **côté serveur**.
- Un client n'accède qu'à ses propres demandes : son identité vient du jeton, jamais du formulaire.
- Le serveur MCP `/mcp` n'accepte que le chatbot, grâce au secret `INTERNAL_SERVICE_SECRET`.
- Les outils de crédit ne sont pas proposés au modèle d'IA. Seul le dialogue contrôlé peut déposer une demande, après la confirmation du client.

## 2. Lancement

### Prérequis

- JDK 21, Node.js 20 ou 22, Docker Desktop
- Une connexion Internet pour le premier lancement
- Un bot Telegram créé avec [@BotFather](https://t.me/BotFather)
- Une clé API OpenAI et un jeton de bot Discord : `ebank-bot` en a besoin pour démarrer

Les commandes ci-dessous sont pour PowerShell, depuis la racine du projet.

### Étape 1 : configurer les variables

```powershell
Copy-Item .env.example .env
```

Renseignez ensuite dans `.env` :

| Variable | Valeur |
| :--- | :--- |
| `OPENAI_API_KEY` | Votre clé OpenAI |
| `TELEGRAM_TOKEN` | Le jeton donné par BotFather |
| `DISCORD_TOKEN` | Le jeton d'un bot Discord valide |
| `INTERNAL_SERVICE_SECRET` | Une valeur secrète, identique pour `credit-service` et `ebank-bot` |

Les autres valeurs conviennent à une exécution locale. Le fichier `.env` est ignoré par Git.

### Étape 2 : démarrer l'infrastructure

```powershell
docker compose up -d
docker compose ps
```

Cette commande démarre Keycloak, Kafka et les deux bases PostgreSQL. Le realm `ebank` est importé automatiquement.

### Étape 3 : démarrer les microservices

Spring Boot ne lit pas `.env` tout seul. **Dans chaque nouveau terminal**, ouvert à la racine du projet, chargez d'abord les variables :

```powershell
Get-Content .env | Where-Object { $_ -match '^\s*[^#\s].*=' } | ForEach-Object {
  $nom, $valeur = $_ -split '=', 2
  Set-Item "env:$($nom.Trim())" $valeur.Trim()
}
```

Lancez ensuite un service par terminal, **dans cet ordre** :

```powershell
cd discovery-service;    .\mvnw.cmd spring-boot:run
cd gateway-service;      .\mvnw.cmd spring-boot:run
cd customer-service;     .\mvnw.cmd spring-boot:run
cd ebank-service;        .\mvnw.cmd spring-boot:run
cd credit-service;       .\mvnw.cmd spring-boot:run
cd notification-service; .\mvnw.cmd spring-boot:run
cd ebank-bot;            .\mvnw.cmd spring-boot:run
```

`ebank-bot` démarre en dernier, car il se connecte aux trois serveurs MCP au lancement.

Vérifiez les services sur <http://localhost:8761>.

![Services enregistrés dans Eureka](docs/captures/13-eureka.png)

*Extrait avec les trois services du parcours de crédit.*

### Étape 4 : démarrer Angular

```powershell
cd ebank-frontend
npm install
npm start
```

Ouvrez <http://localhost:4200> : la page de connexion Keycloak s'affiche.

![Connexion Keycloak](docs/captures/01-connexion-keycloak.png)

## 3. Comptes de démonstration

Ces comptes fictifs sont créés par `keycloak/realm-ebank.json`.

| Identifiant | Mot de passe | Rôle | Utilisation |
| :--- | :--- | :--- | :--- |
| `client1` | `client123` | `CLIENT` | Dépose les deux demandes |
| `client2` | `client123` | `CLIENT` | Vérifie qu'il ne voit pas celles de `client1` |
| `conseiller1` | `conseiller123` | `CONSEILLER` | Traite les demandes |

La console Keycloak est sur <http://localhost:8080> (`admin` / `admin`).

**Pour la démonstration :**

- Utilisez une fenêtre de navigation privée pour le conseiller, afin de garder les deux sessions ouvertes.
- L'espace conseiller est sur <http://localhost:4200/advisor>.

## 4. Configuration de Kafka

Kafka tourne dans Docker en mode KRaft, sans ZooKeeper.

| Paramètre | Valeur |
| :--- | :--- |
| Broker | `localhost:9092` (`KAFKA_BOOTSTRAP_SERVERS`) |
| Topic | `credit-events`, créé automatiquement |
| Clé des messages | Référence de la demande (`CR-XXXXXX`) |
| Producteur | `credit-service`, avec `acks=all` et idempotence |
| Consommateur | `notification-service`, groupe `notification-service-group` |
| Lecture initiale | `earliest` |
| Validation de l'offset | Manuelle, après l'enregistrement de la notification |

| Événement | Publié | Consommé par `notification-service` |
| :--- | :--- | :--- |
| `CREDIT_REQUEST_CREATED` | À la création, depuis Angular ou Telegram | Ignoré |
| `CREDIT_REQUEST_DECIDED` | Après la décision du conseiller | Crée une notification |

**Publication après l'enregistrement.** La demande et son événement sont enregistrés dans la même transaction (table `outbox_events`). Une tâche publie ensuite les événements en attente toutes les 2 secondes. Si Kafka est arrêté, ils partent à son retour.

**Pas de doublon.** Chaque événement a un `eventId` unique. `notification-service` vérifie cet identifiant, protégé par une contrainte d'unicité en base.

Exemple d'événement :

```json
{
  "eventId": "8a572ceb-eee9-4944-be83-729e8f96c92f",
  "eventType": "CREDIT_REQUEST_DECIDED",
  "reference": "CR-CSBWXK",
  "customerId": "11111111-1111-1111-1111-111111111111",
  "channel": "TELEGRAM",
  "timestamp": "2026-12-27T21:24:05.876825Z",
  "amount": 50000.00,
  "durationMonths": 36,
  "status": "ACCEPTED",
  "decisionReason": "Dossier complet, revenus vérifiés",
  "advisorId": "33333333-3333-3333-3333-333333333333"
}
```

Commandes utiles :

```powershell
# Lire les événements avec leur clé (Ctrl+C pour quitter)
docker exec -it ebank-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic credit-events --from-beginning --property print.key=true

# Voir les messages en attente pour le consommateur (colonne LAG)
docker exec ebank-kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group notification-service-group
```

## 5. Scénarios à tester

Toutes les données sont fictives. Les scénarios se suivent dans cet ordre.

### Scénario 1 : dépôt depuis Angular

1. Connectez-vous avec `client1` et ouvrez **Demander un crédit**.
2. Saisissez 20 000 MAD sur 24 mois, puis **Continuer vers le récapitulatif**.
3. Cliquez sur **Confirmer et envoyer**.

**Résultat attendu :** une référence s'affiche avec le statut « En attente ».

![Formulaire Angular](docs/captures/02-angular-formulaire.png)
![Récapitulatif avant confirmation](docs/captures/03-angular-recapitulatif.png)
![Référence de la demande](docs/captures/04-angular-reference.png)

### Scénario 2 : association du compte Telegram

1. Avec `client1`, ouvrez **Telegram**.
2. Remplacez le nom proposé par le nom d'utilisateur de **votre** bot.
3. Cliquez sur **Générer un lien d'association**, puis **Ouvrir dans Telegram**.

**Résultat attendu :** le bot confirme l'association, visible aussi dans Angular après actualisation.

![Génération du lien](docs/captures/05-liaison-telegram.png)
![Compte Telegram associé](docs/captures/06-telegram-associe.png)

### Scénario 3 : dépôt Telegram interrompu

1. Envoyez `Je veux un crédit`, puis `35000`, puis `36`.
2. Au récapitulatif, envoyez `annuler`, ou arrêtez simplement de répondre.

**Résultat attendu :** aucune demande de 35 000 MAD dans **Mes demandes**. Vérification en base :

```powershell
docker exec ebank-credit-db psql -U credit_user -d credit_db -c "select reference, channel, amount, status from credit_requests;"
```

### Scénario 4 : dépôt depuis Telegram via MCP

1. Si le dialogue précédent est resté ouvert, envoyez `annuler`.
2. Envoyez `Je veux un crédit`, puis `50000`, puis `36`, puis `oui`.

**Résultat attendu :** le bot renvoie une référence, et `client1` voit ses deux demandes dans Angular.

Transcription des réponses du code du bot pour les scénarios 3 et 4 :

```text
Client > Je veux un crédit
Bot    > Quel montant souhaitez-vous emprunter ? (en MAD)
Client > 35000
Bot    > Quelle est la durée souhaitée en mois ? (entre 3 et 360 mois)
Client > 36
Bot    > Vous souhaitez demander un crédit de 35000 MAD sur 36 mois. Confirmez-vous cette demande ? (Oui / Non)
Client > annuler
Bot    > Votre demande de crédit a été annulée. Aucune demande n'a été enregistrée.

Client > Je veux un crédit
Bot    > Quel montant souhaitez-vous emprunter ? (en MAD)
Client > 50000
Bot    > Quelle est la durée souhaitée en mois ? (entre 3 et 360 mois)
Client > 36
Bot    > Vous souhaitez demander un crédit de 50000 MAD sur 36 mois. Confirmez-vous cette demande ? (Oui / Non)
Client > oui
Bot    > Votre demande a été enregistrée. Référence : CR-CSBWXK. Statut : En attente.
```

![Dialogue du chatbot dans le terminal](docs/captures/14-dialogue-chatbot.png)

*Sortie du chatbot affichée dans un terminal.*

![Les deux demandes du client](docs/captures/07-client-deux-demandes.png)

### Scénario 5 : accès interdits par l'API

Remplacez `CR-XXXXXX` par la référence de la demande Telegram :

```powershell
function Get-Jeton($utilisateur, $motDePasse) {
  (Invoke-RestMethod -Method Post `
    -Uri "http://localhost:8080/realms/ebank/protocol/openid-connect/token" `
    -Body @{ grant_type = "password"; client_id = "ebank-angular"; username = $utilisateur; password = $motDePasse }).access_token
}
$client1 = Get-Jeton "client1" "client123"
$client2 = Get-Jeton "client2" "client123"

# Un autre client consulte la demande
curl.exe -i -H "Authorization: Bearer $client2" http://localhost:9999/api/credits/CR-XXXXXX

# Un client ouvre le tableau de bord
curl.exe -i -H "Authorization: Bearer $client1" http://localhost:9999/api/advisor/dashboard/stats

# Un client prend une décision
curl.exe -i -X POST -H "Authorization: Bearer $client1" -H "Content-Type: application/json" -d "{}" http://localhost:9999/api/advisor/credits/CR-XXXXXX/accept

# Sans connexion
curl.exe -i http://localhost:9999/api/credits/my
```

**Résultat attendu :** `403 Forbidden` pour les trois premiers appels, `401 Unauthorized` pour le dernier.

### Scénario 6 : décision pendant l'arrêt des notifications

1. Arrêtez `notification-service` avec `Ctrl+C`.
2. Connectez-vous avec `conseiller1`. Les deux demandes et les deux canaux sont visibles.
3. Sur la demande **TELEGRAM**, cliquez sur **Traiter**, saisissez un motif et cliquez sur **Accepter**.

**Résultat attendu :** « En attente » passe de 2 à 1, « Acceptées » de 0 à 1, et le temps moyen est calculé. La demande traitée ne peut plus être modifiée.

![Tableau de bord avant la décision](docs/captures/08-conseiller-avant.png)
![Saisie du motif](docs/captures/09-conseiller-decision.png)
![Tableau de bord après la décision](docs/captures/10-conseiller-apres.png)

Le filtre **Date de début / Date de fin** recalcule les indicateurs sur la période de dépôt choisie.

### Scénario 7 : notification après redémarrage

1. Redémarrez `notification-service`.
2. Avec `client1`, ouvrez **Notifications**, puis **Actualiser**.

**Résultat attendu :** la notification arrive et la demande est « Acceptée » dans l'espace client.

![Notification reçue](docs/captures/11-client-notification.png)
![Statut mis à jour](docs/captures/12-client-statut.png)

### Scénario 8 : rejeu du même événement

La première commande copie la dernière décision, la seconde la renvoie à l'identique :

```powershell
docker exec ebank-kafka sh -c "/opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic credit-events --from-beginning --timeout-ms 5000 --property print.key=true --property key.separator='|' 2>/dev/null | grep CREDIT_REQUEST_DECIDED | tail -n 1 > /tmp/evenement.txt; cat /tmp/evenement.txt"

docker exec ebank-kafka sh -c "/opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 --topic credit-events --property parse.key=true --property key.separator='|' < /tmp/evenement.txt"
```

**Résultat attendu :** toujours une seule notification dans Angular, et ce message dans `notification-service` :

```text
Duplicate event 8a572ceb-eee9-4944-be83-729e8f96c92f ignored (idempotent)
```

## 6. Extension : suivi des demandes via Telegram

Le client consulte ses demandes depuis le chatbot, grâce à deux outils MCP supplémentaires.

| Outil MCP | Rôle | Message Telegram |
| :--- | :--- | :--- |
| `submitCreditRequest` | Déposer une demande confirmée | `oui`, après le récapitulatif |
| `getMyCreditRequests` | Lister ses demandes | `mes demandes` |
| `getCreditRequestStatus` | Consulter une demande | `statut CR-XXXXXX` |

**À tester :**

1. Envoyez `mes demandes` : seules les demandes du client associé apparaissent.
2. Envoyez `statut CR-XXXXXX` avec la référence acceptée : le bot répond qu'elle est acceptée.
3. Envoyez la référence d'une demande d'un autre client : l'accès est refusé.

```text
Client > mes demandes
Bot    > Voici vos demandes de crédit :
         - Votre demande CR-CSBWXK de 50000.00 MAD est en attente.
         - Votre demande CR-4VWZBG de 20000.00 MAD est en attente.
```

## 7. Tests automatisés

```powershell
cd credit-service;       .\mvnw.cmd test
cd notification-service; .\mvnw.cmd test
```

Ces tests n'ont pas besoin de Docker. Ils couvrent la décision unique, l'isolation entre clients, l'association Telegram, les appels MCP par HTTP et le rejeu d'un événement sur un broker Kafka embarqué.

Une collection Postman est disponible dans `postman/ebank-credit-collection.json`. La documentation Swagger est sur <http://localhost:8059/swagger-ui.html> et <http://localhost:8060/swagger-ui.html>.

## 8. Répartition du travail

| Membre | Contributions |
| :--- | :--- |
| **Reda EL KHAYATI** | `credit-service`, `notification-service`, événements Kafka, routes de la Gateway, tableau de bord conseiller, tests backend |
| **Mostapha BAYI** | Keycloak et OAuth 2.0, association Telegram, outils MCP et chatbot, interface client Angular, documentation |
