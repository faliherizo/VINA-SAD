# 5. Sécurité intégrée, données et interopérabilité

> Révision 2026-11-16. La sécurité est intégrée à chaque étape (conception, code, chaîne de
> livraison, exploitation) et non ajoutée en fin de projet : c'est ce que vérifiera la certification
> TGV (Contrat 10.27) et ce qu'exigent les lois A-2.1 et R-22.1 citées au Contrat 10.23.03.

## 5.1 Obligations contractuelles → mécanismes

| Clause | Exigence | Mécanisme | Story |
|---|---|---|---|
| 10.23.04 | Hébergement au Canada, relève et sauvegardes comprises; changement soumis à consentement | Registre `lieu_hebergement`, politique d'infrastructure refusant toute autre région, alerte d'inventaire | US-311 |
| 10.23.02 | Mesures sur tout le cycle de vie | Chiffrement en transit (TLS 1.2+) et au repos (AES-256), clé par tenant dans un KMS canadien | ADR-0015 |
| 10.23.02 c) | Responsable sécurité nommé à J+10 | Rôle plateforme `securite.gerer` nominatif | US-306 |
| 10.23.02 d) | Vérification par l'organisme | Accès auditeur en lecture, dossier de preuves | US-301 |
| 10.23.03 a) | Minimisation, forme non identifiante quand possible | Pseudonymisation des extractions, masquage par permission | US-302 |
| 10.23.03 d) i) | Accès réservé à qui en a besoin | Permission + portée (équipe, territoire, relation de soins) | US-204 |
| 10.23.03 d) ii) | Engagements de confidentialité avant accès | Registre des engagements, accès production conditionné | Exploitation |
| 10.23.03 d) iii) | Seulement des outils autorisés par l'organisme | Registre des outils de soutien et d'IA; accès privilégié journalisé | US-311, US-310 |
| 10.12 | Journaux ≥ 12 mois, date et auteur | Journal chaîné par tenant | US-301 |
| 10.23.05 | Signalement immédiat, enquête, rapport | Registre et processus P10 | US-306 |
| 10.23.06 | Destruction NIST 800-88, attestation ≤ 60 j | Effacement cryptographique + processus P11 | US-305 |
| 10.26 | IA sous autorisation | Module `ia-assistance` inactif par défaut + autorisation | US-310 |
| 10.23.01 | Exempt de vers et virus | Analyse des dépendances et des images, analyse antivirale des fichiers téléversés | Transverse |

## 5.2 Modèle de menaces (STRIDE)

Actifs : renseignements de santé, identités, paramétrage des tenants, clés, journaux.
Frontières : Internet ↔ zone exposée; API ↔ base; tenant ↔ tenant; plateforme ↔ fournisseurs externes;
appareil mobile ↔ API.

| Menace | Exemple dans VINA SAD | Contrôle | Vérification |
|---|---|---|---|
| **S**usurpation | Se faire passer pour un autre établissement par un en-tête | Tenant issu de la session serveur; en-têtes de développement désactivés hors essais | Essai existant « à faux, aucun en-tête n'authentifie » |
| **S**usurpation | Vol de mot de passe | MFA TOTP (existant), fédération OIDC/SAML par tenant, verrouillage progressif | Essais d'intégration |
| **T**altération | Modifier un journal d'audit | Chaînage d'empreintes, droits en insertion seule | Vérification de chaîne (US-301) |
| **T**altération | Changer une note signée | Verrouillage, correction = nouvelle version liée | Essais de domaine |
| **R**épudiation | Nier une action clinique | Journal date + auteur + permission, signature avec empreinte | US-301, US-408 |
| **I**nformation | Lire les dossiers d'un autre tenant | RLS PostgreSQL + filtrage applicatif + clé par tenant | Essai : sans tenant positionné, 0 ligne |
| **I**nformation | Donnée de santé dans un journal technique | Journalisation sans contenu clinique, pseudonymes | Essai de journalisation |
| **I**nformation | Fuite par un fournisseur d'IA hors Canada | Module IA inactif par défaut, moteur par tenant, registre | US-310, US-311 |
| **I**nformation | Appareil d'intervenant perdu | Stockage local chiffré, durée bornée, effacement à distance (MDM) | ADR-0012 |
| **D**éni de service | Image « bombe de décompression » | Dimensions lues dans l'en-tête avant décodage (corrigé, D-3) | `NormalisateurDePhotoTest` |
| **D**éni de service | Rafales sur l'API | Limitation de débit par compte et par tenant, WAF | Essais de charge |
| **É**lévation | Administrateur local qui se donne le rôle d'exploitant | Permission plateforme hors catalogue tenant | Essai existant `refuseLElevation` |
| **É**lévation | Rôle accordant une permission d'un module inactif | Garde module actif avant permission | US-104, US-204 |

## 5.3 Contrôles par couche

| Couche | Contrôle |
|---|---|
| Réseau | WAF, protection DDoS, zones (09 §9.2), sorties en liste blanche, bastion juste-à-temps |
| Identité | Session serveur `HttpOnly`, `Secure`, `SameSite`; MFA; fédération par tenant; mots de passe BCrypt coût 12 |
| Autorisation | Garde unique : session → tenant actif → module actif → permission → portée; refus par défaut |
| Application | Validation à la frontière (Bean Validation), erreurs typées sans détail interne, en-têtes de sécurité (CSP, HSTS — `politique-contenu.conf` existant), protection CSRF |
| Données | RLS, chiffrement au repos par tenant, NAM chiffré au niveau colonne, minimisation |
| Fichiers | Taille bornée, type vérifié par contenu, ré-encodage des images (métadonnées retirées), analyse antivirale |
| Mobile | Stockage chiffré (pas `AsyncStorage` en clair), durée de conservation paramétrable, épinglage TLS à évaluer |
| Exploitation | Journaux techniques sans santé, alertes, gestion des vulnérabilités, correctifs sous 72 h pour une faille critique |
| Fournisseurs | Registre des sous-traitants et lieux, ententes reprenant le Devis (10.13.08) |

## 5.4 Sécurité dans la chaîne de développement (DevSecOps)

| Étape | Contrôle | Seuil bloquant |
|---|---|---|
| Conception | Section menaces dans chaque fiche de story sensible; ADR si décision de sécurité | Revue |
| Code | Analyse statique au niveau strict, règles de dépendance (ArchUnit) | Zéro violation |
| Dépendances | Audit Maven et npm, SBOM | Aucune vulnérabilité critique ou élevée non traitée |
| Secrets | Analyse de secrets à chaque PR; `.gitignore` racine | Zéro secret |
| Images | Analyse des images de conteneurs, image de base minimale, utilisateur non privilégié | Aucune critique |
| Essais | Essais d'autorisation par point d'entrée (« aucune adresse d'API orpheline »), cloisonnement, injection | Verts |
| Pré-production | DAST sur l'environnement d'acceptation | Aucune élevée |
| Annuel | Essai d'intrusion indépendant (à confirmer au Devis) | Correctifs suivis |

## 5.5 Classification des données

| Classe | Exemples | Règles |
|---|---|---|
| Renseignement de santé (R-22.1) | Dossier, notes, évaluations, mesures, NAM accolé | Chiffré, portée, lecture journalisée, exportable, détruit en fin de contrat |
| Renseignement personnel (A-2.1) | Coordonnées du personnel, comptes | Chiffré, journalisé |
| Renseignement confidentiel | Configuration, documentation du tenant | Hébergé au Canada (10.23.07 d) |
| Paramétrage | Référentiels, rôles, formulaires, cycles de vie | Exporté avec les données, versionné |
| Technique | Métriques, journaux techniques | Rétention technique, aucune donnée de santé |

## 5.6 Interopérabilité

Les pièces reçues **n'imposent aucune norme d'échange**; la TGV atteste l'interopérabilité (10.27).
Chaque interface est un **module** activable avec ses correspondances de codes (`codes_externes` des
valeurs de référentiel) : un établissement qui n'utilise pas I-CLSC ne la voit ni ne la paie.

| Interface candidate | Probabilité | Module | Question |
|---|---|---|---|
| I-CLSC (statistiques d'intervention) | Élevée en SAD | `sad-statistiques` | QM-11 |
| Index patient / DSQ | Moyenne | `usager` | QM-24, QM-25 |
| Horaires / RH | Moyenne | `sad-planification` | QM-26 |
| RSIPA (évaluations SAPA) | À confirmer | `sad-evaluation` | QM-05 |
| Fédération d'identité de l'établissement | Moyenne | socle | QM-38 |
| FHIR R4 (export structuré) | Option de réversibilité | `reversibilite` | ADR-0014 |
