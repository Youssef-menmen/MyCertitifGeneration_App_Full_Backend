# EMSI Certificate Generator — Backend

API Spring Boot 3.2 (Java 17), package `com.emsi.certgen` :

- JWT (jjwt) + BCrypt ;
- JPA/Hibernate (`ddl-auto=update`) : **PostgreSQL en production (Aiven)**, **MySQL/MariaDB en local (XAMPP)**. Le pilote est choisi automatiquement d'après l'URL ;
- Brevo via son API HTTPS (pas de SMTP, bloqué sur Render gratuit), uniquement pour les emails de compte (bienvenue, mot de passe oublié). Plan gratuit : 300 emails/jour.

> L'envoi des certificats par email est **désactivé pour le moment** (retiré du projet).

## Avant de lancer en local (à faire une fois)

1. **Java 17 ou plus** : `java -version` doit afficher 17 ou plus. Sinon, installez *Eclipse Temurin 17* (https://adoptium.net).
2. **Maven** : `mvn -version` doit répondre. Sinon, installez Maven (https://maven.apache.org/download.cgi) et ajoutez son dossier `bin` au PATH. Vous pouvez aussi ouvrir le dossier `backend` dans IntelliJ IDEA, qui intègre Maven.
3. **MySQL démarré** : ouvrez le panneau de contrôle XAMPP et cliquez sur **Start** à côté de **MySQL**. Apache n'est pas nécessaire.
4. **`src/main/resources/application.properties`** : il est déjà fourni, prêt pour XAMPP (`root` sans mot de passe, secret JWT aléatoire). Pour un autre MySQL, adaptez `spring.datasource.username` / `password`, retirez la ligne `MariaDBDialect` (propre à XAMPP), ou repartez de `application.properties.example`.
5. Port **8080** libre (aucune autre application dessus).

## Lancer en local

```bash
mvn spring-boot:run          # puis ouvrez http://localhost:8080/api/health -> {"status":"UP"}
mvn package          # compile + tests (H2 en mémoire en modes MySQL et PostgreSQL, Brevo simulé)
```

Au premier démarrage, le super admin **youssef.assid** est créé (en local : mot de passe `Admin1234`, à changer à la première connexion).
- Son mot de passe initial vient de `SUPERADMIN_INITIAL_PASSWORD`.
- Si cette variable est vide, un mot de passe aléatoire est affiché **une fois** dans les logs.
- Le changement est imposé à la première connexion.

## Endpoints

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/health` | public |
| POST | `/api/auth/login` · `/forgot-password` · `/reset-password` | public |
| GET/PUT | `/api/auth/me` · PUT `/api/auth/me/password` | connecté |
| POST | `/api/admin/exports/record` | connecté |
| GET/POST/PUT/DELETE | `/api/admins…` (+ `/{id}/reset-password`, `/export.csv`) | super admin |
| GET/POST/DELETE | `/api/admins/invitations` (+ `/{id}/resend`) | super admin |
| GET | `/api/invitations/{jeton}` · POST `/api/invitations/accept` | public (lien d'invitation) |
| GET | `/api/assistant/status` · POST `/api/assistant/chat` | connecté (assistant d'aide IA) |
| GET | `/api/admin/stats` · `/api/admin/students[/export.csv]` · `/api/admin/exports[/export.csv]` | super admin |

Toutes les erreurs ont la forme `{"message": "…"}`. Les dates sont en UTC ISO-8601 (`2026-11-21T10:00:00Z`).

## Points techniques

- **Brevo non configuré** : l'application fonctionne, mais les emails de bienvenue et de réinitialisation ne partent pas. L'erreur est affichée au super admin à la création d'un compte et écrite dans les logs.
- **CORS** :
  - `setAllowedOriginPatterns` (compatible avec `allowCredentials` et `*`) ;
  - requêtes `OPTIONS` autorisées ;
  - `CORS_ORIGINS` accepte une liste séparée par des virgules.
- **Sécurité des comptes** :
  - 5 échecs de connexion bloquent l'identifiant pendant 15 minutes ;
  - les JWT émis avant un changement de mot de passe sont refusés ;
  - les jetons de réinitialisation sont stockés hachés (SHA-256) et sont à usage unique.
- **Invitations** : le super admin saisit un email. La personne reçoit un lien valable 7 jours (`INVITATION_VALIDITY_HOURS`) et crée elle-même son compte (prénom, nom, email, mot de passe). Le nom d'utilisateur est généré à partir de l'email (`sara.benali@…` donne `sara.benali`), et la connexion se fait avec l'email. Le jeton est stocké haché et ne sert qu'une fois. Renvoyer une invitation invalide l'ancien lien.
- **Assistant d'aide (IA)** : il appelle une API compatible OpenAI (Groq par défaut, plan gratuit) avec le guide `src/main/resources/assistant/guide-utilisateur.md` comme contexte. La clé est `AI_API_KEY` (côté serveur uniquement). Il y a une limite de questions par admin et par jour (`AI_DAILY_LIMIT`), et aucune donnée d'étudiant n'est transmise. Pour enrichir les réponses, modifiez le guide.
- **Suppression d'un admin** : son historique est conservé (le nom d'utilisateur est gardé sur chaque ligne).
- **Dates** : `@JsonFormat` sur les DTO + `spring.jackson.serialization.write-dates-as-timestamps=false`.
