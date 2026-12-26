# E-Bank — Extension Sécurisée de Demande de Crédit

Extension de l'application microservices E-Bank intégrant la gestion des demandes de crédit via **Angular** et **Telegram (Spring AI + MCP)**, sécurisée par **Keycloak (OIDC / OAuth2 PKCE)**, avec publication d'événements **Apache Kafka (Transactional Outbox)** et consommation idempotente dans **Notification Service**.

## Architecture Globale

```mermaid
flowchart LR
    Client["Client (Angular / Telegram)"]
    Advisor["Conseiller (Angular)"]
    KC["Keycloak (OIDC / OAuth2)"]
    GW["API Gateway (9999)"]
    DISC["Discovery Service (8761)"]
    CS["Customer Service (8056)"]
    EB["EBank Service (8057)"]
    BOT["EBank Bot (8058 - Spring AI + MCP)"]
    CR["Credit Service (8059)"]
    CRDB[("Credit DB (PostgreSQL 5433)")]
    KAFKA["Apache Kafka (9092)"]
    NS["Notification Service (8060)"]
    NSDB[("Notification DB (PostgreSQL 5434)")]

    Client -->|"PKCE OIDC"| KC
    Advisor -->|"PKCE OIDC"| KC
    Client -->|"JWT Bearer"| GW
    Advisor -->|"JWT Bearer"| GW
    Client -->|"Telegram"| BOT
    BOT -->|"MCP / X-Internal-Secret"| CR
    GW --> CR
    GW --> NS
    GW --> CS
    GW --> EB
    CR --> CRDB
    CR -->|"Outbox: CREDIT_REQUEST_CREATED / DECIDED"| KAFKA
    KAFKA -->|"Idempotent Consumer"| NS
    NS --> NSDB
    CR -.-> DISC
    NS -.-> DISC
    GW -.-> DISC
```

## Stack Technique

- **Backend :** Java 21, Spring Boot 4.1.1, Spring Cloud 2025.1.3, Spring AI 2.0.1, Spring Security OAuth2 Resource Server
- **Frontend :** Angular 19 (Standalone Components, OIDC PKCE)
- **Messaging :** Apache Kafka 3.8.1 (KRaft)
- **Sécurité :** Keycloak 26.0.7 (Realm `ebank`, rôles `CLIENT` et `CONSEILLER`)
- **Bases de données :** PostgreSQL 16 (`credit_db`, `notification_db`), H2 (services existants & tests)

## Comptes de Démonstration (Keycloak)

| Rôle | Identifiant | Mot de passe |
| :--- | :--- | :--- |
| `CLIENT` (Client A) | `client1` | `client123` |
| `CLIENT` (Client B) | `client2` | `client123` |
| `CONSEILLER` | `conseiller1` | `conseiller123` |

## Démarrage Rapide

1. Copier `.env.example` vers `.env` et renseigner `OPENAI_API_KEY` et `TELEGRAM_TOKEN`.
2. Démarrer l'infrastructure Docker (Keycloak, Kafka, PostgreSQL) :
   ```bash
   docker compose up -d
   ```
3. Démarrer les microservices dans l'ordre :
   - `discovery-service` (port 8761)
   - `gateway-service` (port 9999)
   - `credit-service` (port 8059)
   - `notification-service` (port 8060)
   - `ebank-bot` (port 8058)
4. Démarrer le frontend Angular :
   ```bash
   cd ebank-frontend
   npm install
   npm start
   ```
   Accéder à `http://localhost:4200`.

## Outils MCP & Chatbot Telegram

- `submitCreditRequest(amount, durationMonths)` : Soumission sécurisée après confirmation explicite dans la machine à états.
- `getMyCreditRequests()` : Liste des demandes du client authentifié.
- `getCreditRequestStatus(reference)` : Suivi d'une demande par référence (avec isolation stricte par client).

## Contributeurs

- **Reda EL KHAYATI** (`elkhayatireda`) : `credit-service`, `notification-service`, Kafka Outbox, Gateway routes, Dashboard Conseiller, Tests backend.
- **Mostapha BAYI** (`bayi-mostapha`) : Keycloak OIDC/OAuth2, Liaison Telegram sécurisée, Outils MCP & Chatbot Telegram, Interface Client Angular, Documentation.
