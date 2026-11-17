# 5. Sécurité, données et interopérabilité

> Révision 2026-11-16.

## 5.1 Contrôles contractuels (SOURCE) → mécanisme

| Clause | Exigence | Mécanisme | Story |
|---|---|---|---|
| 10.23.04 | Hébergement au Canada, y compris relève et sauvegardes; changement de lieu soumis à consentement | Registre `lieu_hebergement` par usage; région = référentiel plateforme; alerte si un lieu non approuvé apparaît dans l'inventaire d'infrastructure | US-311 |
| 10.23.02 | Mesures sur tout le cycle de vie : collecte → destruction | Chiffrement TLS 1.2+ en transit, AES-256 au repos, clé par tenant dans un KMS canadien | ADR-0015 |
| 10.23.02 c) | Responsable sécurité nommé (J+10) | Rôle plateforme `securite.gerer` attribué nominativement | US-306 |
| 10.23.03 a) | Minimisation, forme non identifiante quand possible | Pseudonymisation des extractions d'évaluation (existant), masquage par permission | US-302 |
| 10.23.03 d) i) | Accès réservé à qui en a besoin | Permission + portée (équipe, territoire, relation de soins) | US-204 |
| 10.23.03 d) iii) | Produits technologiques autorisés par l'organisme pour le travail à distance | Le soutien n'accède aux données qu'à travers des outils inscrits au registre US-311, accès privilégié journalisé | US-311 |
| 10.12 | Journaux ≥ 12 mois, date et auteur | Journal chaîné par tenant, rétention = max(12 mois, paramètre) | US-301 |
| 10.23.05 | Signalement immédiat, enquête, rapport | Registre et processus P10 | US-306 |
| 10.23.06 | Destruction NIST 800-88, attestation 60 j | Effacement cryptographique + processus P11 | US-305 |
| 10.26 | IA sous autorisation | Module `ia-assistance` inactif par défaut + `autorisation_ia` | US-310 |
| 10.23.01 | Exempt de vers et virus | Analyse des dépendances (SBOM, audit npm/Maven), analyse antivirale des pièces jointes téléversées | Transverse |

## 5.2 Contrôles d'architecture (PROPOSITION / MANDAT)

| Domaine | Mesure | Vérification |
|---|---|---|
| Identité | Session serveur `HttpOnly` (existant), TOTP (existant), fédération OIDC/SAML optionnelle par tenant (le fournisseur d'identité est un paramètre du tenant, pas du code) | Tests d'intégration |
| Cloisonnement | `tenant_id` issu de la session (existant) + **RLS PostgreSQL** (`SET app.tenant_id` par transaction) | Testcontainers : sans tenant positionné, 0 ligne |
| Super-admin | Permission plateforme hors catalogue tenant; aucun cas d'utilisation clinique ne l'accepte | ArchUnit |
| Modules | Garde `ModuleInactif` avant toute lecture | Test de contrat sur chaque contrôleur |
| Secrets | Variables d'environnement / coffre; rien dans le dépôt (existant : `.env` hors dépôt) | Analyse de secrets en CI |
| Journaux techniques | Aucun renseignement de santé; identifiants pseudonymisés | Test de journalisation |
| DevSecOps | SBOM, analyse SCA, SAST, tests d'intrusion annuels indépendants (à confirmer Devis) | CI |

## 5.3 Classification des données

| Classe | Exemples | Règles |
|---|---|---|
| Renseignement de santé (Loi R-22.1) | Dossier, notes, évaluations, mesures, NAM accolé | Chiffré, portée, journalisé à la lecture, exportable, détruit en fin de contrat |
| Renseignement personnel (Loi A-2.1) | Coordonnées du personnel, comptes | Chiffré, journalisé |
| Renseignement confidentiel | Configuration, documentation du tenant | Hébergé au Canada (10.23.07 d) |
| Paramétrage | Référentiels, rôles, formulaires, workflows | Exporté avec les données (réversibilité), versionné |
| Technique | Métriques, journaux techniques sans santé | Rétention technique paramétrable |

## 5.4 Interopérabilité

Les pièces reçues **n'imposent aucune norme d'échange**. La TGV atteste notamment l'interopérabilité
(10.27). Approche : chaque interface est un **module** activable avec ses propres référentiels de
correspondance (`codes_externes` des valeurs de référentiel), de façon qu'un établissement qui n'utilise
pas I-CLSC ne paie ni ne voie l'interface.

| Interface candidate | Probabilité | Module | Question |
|---|---|---|---|
| I-CLSC (statistiques d'intervention CLSC) | Élevée en SAD | `sad-statistiques` | Q-P1 interop |
| Index patient / DSQ (identité, résumé) | Moyenne | `usager` | idem |
| Systèmes d'horaires / RH | Moyenne | `sad-planification` | idem |
| Fédération d'identité de l'établissement | Moyenne | socle | idem |
| FHIR R4 (export structuré) | Option pour la réversibilité | `reversibilite` | ADR-0014 |
