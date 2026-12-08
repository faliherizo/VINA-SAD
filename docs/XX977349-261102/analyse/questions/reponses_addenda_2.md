# Réponses de l'organisme — Addenda no 2 (4 décembre 2026)

> Source : [`addenda/ADD 2.md`](../../addenda/ADD%202.md), converti de `ADD 2.pdf`, qui fait foi.
> L'addenda répond à 26 questions. Il ne modifie aucune pièce, mais ses réponses précisent la portée de
> plusieurs critères, et **il prévaut sur les documents d'appel d'offres** en cas de contradiction.
> **Le dépôt reste fixé au 16 décembre 2026 à 14 h.** Une plainte sur l'addenda se dépose au plus tard le
> **14 décembre 2026**.
>
> **Provenance.** L'addenda ne nomme pas les auteurs des questions. Aucune des 26 ne reprend nos deux
> questions encore ouvertes après l'addenda no 1 (QM-13, QM-32). Les questions issues de la réalisation
> (QR-xx) n'ont jamais été transmises. Plusieurs réponses tranchent néanmoins certaines d'entre elles :
> elles sont rapprochées dans la colonne « Nos questions ».

**Légende de l'effet.** ✅ confirme la solution telle qu'elle est · 📄 documentation ou soumission
seulement · 🛠️ écart à combler par une story · ⚠️ risque pour la soumission · ➖ retire du périmètre.

## 1. Ce qui change la soumission

| ADD2 | Réponse (résumé fidèle) | Nos questions | Effet |
|---|---|---|---|
| Q19 | Une solution non certifiée **TGV** au dépôt est admissible avec l'annexe 7.00 (mesures et échéancier). Mais elle doit **obligatoirement détenir la certification au moment de l'adjudication**, et la maintenir pendant tout le contrat. | QR-28 | ⚠️ **Durcit l'addenda no 1 (Q5).** Celui-ci laissait lire « preuve au début du contrat ». Désormais, sans certification à l'adjudication, il n'y a pas de contrat. L'échéancier de certification de l'annexe 7.00 doit aboutir avant l'adjudication. |
| Q17 | Le **31 mars 2027** vaut pour les **deux lots**. Il n'est pas reporté pour les démarches de certification TGV. Obtention et maintien de la certification aux frais du fournisseur (Contrat 10.27). | QR-27, QR-28 | ⚠️ 📄 Le plan d'implantation ne peut pas compter sur un report. Le coût de la certification va au prix. |
| Q2 | Un **échéancier détaillé par lot** : étapes, livrables, dates; **mise en production complète au plus tard le 31 mars 2027**. Seule la formation des utilisateurs qui n'avaient pas de solution peut se poursuivre après. | QR-27 | 📄 Échéancier par lot à joindre ([plan d'implantation](../05_gouvernance/11_plan_d_implantation_et_de_migration.md), [feuille de route](../03_roadmap_stories/01_roadmap.md)). |
| Q3 | Reprise des données. **Gaspésie** : sources **Clinibase CI** et **I-CLSC**; usagers ouverts au SAD seulement, environ **6 000 dossiers** actifs à la mise en production. **Bas-Saint-Laurent** : source **I-CLSC**; environ **6 600 dossiers** SAD actifs. Aucune pièce jointe à reprendre : formulaires et documents sont sur papier, aux archives. **L'établissement** collabore à l'extraction et à la validation des données sources. **Le fournisseur** réalise l'import et les contrôles de qualité. | Q-13.13 | 🛠️ L'import de démarrage existe (ADR-0128 : gabarit, contrôles ligne par ligne, rapprochement par NAM, simulation, idempotence). Il lui manque la **correspondance des exports Clinibase CI et I-CLSC** vers ce gabarit. Le format de ces exports reste inconnu : à obtenir à l'implantation. Volumétrie : **12 600 dossiers**, à essayer à blanc. Pas d'historique ni de pièces : confirme les limites d'ADR-0128. |
| Q18 | Les heures de gestion de projet du bordereau (item 1) sont **à estimer par le soumissionnaire**, et doivent suffire jusqu'à l'implantation complète. | — | 📄 Prix. |
| Q20 | Lot 2 : l'**addenda prévaut** sur l'avis SEAO (4 ans + 1 option). | — | 📄 Confirme l'addenda no 1. |
| Q1 | Annexe 7.00 : la **région ou zone d'hébergement** peut remplacer l'adresse exacte, quand celle-ci ne peut être divulguée pour des raisons de sécurité. | QR-30 (en partie) | 📄 Déclarer les régions Azure **Canada Central** et **Canada East** (ADR-0133). |
| Q4 | Le code de conduite (Régie 10.04) est en ligne sur le site de Santé Québec Bas-Saint-Laurent, page « Faire affaire avec Santé Québec Bas-Saint-Laurent ». | — | 📄 À lire et à attester. |

## 2. Précisions de portée sur les critères

| ADD2 | Critère | Réponse (résumé fidèle) | Nos questions | Effet |
|---|---|---|---|---|
| Q5 | 3.7 | Les pièces visées comprennent **notamment des PDF et des images JPG/JPEG**, sans s'y limiter. Les formats doivent respecter les besoins cliniques et les règles de sécurité, d'accès et de conservation. | QR-33 | ✅ Catégories de pièces administrées par l'établissement, formats reconnus au contenu (ADR-0061). 🟡 inchangé : stockage et antivirus réels. |
| Q6 | 4.1 | Les intervenants autorisés documentent à domicile observations, évaluations, interventions, notes et suivis de leur rôle et de leur champ d'exercice, **y compris en mobilité et sans connectivité lorsque requis**. | QR-33 (6.8) | ✅ Saisies de visite, notes, formulaires de visite, constats en coffre chiffré hors ligne, note signée hors ligne (ADR-0078, ADR-0171). |
| Q7 | 4.1, 4.2 | L'information est disponible aux intervenants autorisés **dès son enregistrement**. Hors ligne : **après la synchronisation**. | — | ✅ Lecture directe en base, file d'envoi au retour du réseau. |
| Q8 | 4.3, 1.2 | Pendant la formation des pilotes, le fournisseur **accompagne la création de plusieurs formulaires représentatifs**, choisis avec l'établissement, pour que les pilotes créent, modifient et gèrent ensuite les formulaires **de façon autonome**. | QR-33 (1.2) | 📄 Le constructeur existe (ADR-0032). Il faut prévoir au plan de formation et au bordereau des ateliers de création de formulaires. |
| Q9 | 4.5 | Commencer une saisie, la sauvegarder et la reprendre plus tard sans perte, **y compris en mobilité**. Les exigences hors ligne et de synchronisation restent applicables. | — | ✅ Brouillons de note sur le téléphone, en coffre chiffré (`brouillons-de-note.ts`); saisie progressive des formulaires au web (ADR-0032). |
| Q10 | 5.6 | Consulter et **mettre à jour les tâches et leur statut en mobilité**, selon les droits, **y compris hors ligne lorsque requis**. | — | 🛠️ « Mes tâches » sur le téléphone (US-589) lit la file et applique les transitions **en ligne seulement**. Il manque la mise à jour hors ligne, mise en file chiffrée et rejouée au retour du réseau. Les statuts des **visites** de la tournée, eux, se consignent déjà hors ligne. |
| Q11 | 6.5 | Faciliter le **repérage d'un remplaçant disponible** selon les compétences requises, les disponibilités, le territoire d'intervention et, lorsque l'information est disponible, **la proximité ou le temps de déplacement**. | — | 🛠️ Les remplaçants proposés (`RemplacerUnIntervenant`) sont les membres de l'équipe, triés par conflits : compétence manquante ou échue, indisponibilité, chevauchement, règles de travail. **La proximité et le temps de déplacement ne sont pas pris en compte**, alors que le moteur de routes (OSRM, ADR-0062) sait les calculer. Le territoire n'est retenu qu'à travers l'équipe. |
| Q12 | 7.3 | La justification d'un service non entièrement réalisé se saisit **en mobilité, y compris hors ligne** lorsque requis. | — | ✅ Statut de la visite et motif exigé, consignés hors ligne dans la tournée (`MaTournee.tsx`, `motifExige`). |
| Q13 | 10.1 | Toute communication par la messagerie de la solution doit être sécurisée : entre intervenants d'un même établissement **et avec des intervenants externes**. Aucun échange entre Santé Québec Bas-Saint-Laurent et Santé Québec Gaspésie. | — | ✅ Échanges entre intervenants et partenaires invités (US-581, ADR-0182). ➖ Aucun échange entre les deux établissements. |
| Q14 | 8.2 | Le partenaire autorisé accède à l'information **nécessaire aux services qui lui sont confiés**, selon ses droits, **sans accès à l'ensemble du dossier**. | — | ✅ Portail partenaire borné au mandat, pièces partagées une par une, règles par type de partenaire (ADR-0047, ADR-0080, ADR-0141). |
| Q15 | 11.3, 1.2 | L'établissement fait **de façon autonome** les extractions et produit ses rapports et tableaux de bord, **sans développement du fournisseur**. | QR-07, QR-26 | ✅ Dictionnaire, extractions, constructeur de tableaux, accès BI (ADR-0034). 🟡 inchangé : l'outil BI de l'organisme. |
| Q16 | 16.8 | Les certifications TGV, SOC 1 et SOC 2 sont des **éléments complémentaires**. La preuve doit **démontrer le chiffrement effectif** des données sensibles **au repos et en transit**. | QR-19 | 📄 Joindre l'architecture de chiffrement et ses preuves (chiffrement Azure, TLS, coffre du téléphone), pas seulement une politique. Une attestation SOC ne suffit pas seule. |
| Q21 | 8.2, 8.4 | Un **historique chronologique automatique** des échanges avec les partenaires : **qui** (utilisateur et organisation), **quand**, **quoi** (nature, contenu ou référence), dans les deux sens. Il couvre demandes et modifications, statuts, acceptations ou refus, commentaires, pièces jointes, et les disponibilités si elles s'échangent. Il se consulte **depuis la demande de service**, selon les droits; chaque partenaire ne voit que ce qui le concerne. Conservation selon les calendriers approuvés. | — | 🛠️ Les faits existent mais sont **dispersés** : orientation (proposée, acceptée ou refusée, motif, commentaires), mandat (confié par, messages, signalements, fin), pièces partagées et déposées, journal. Il manque **une vue chronologique unique par demande de service**, qui nomme l'organisation de l'auteur, et son pendant borné au portail. À confirmer : les **modifications** d'une demande déjà orientée y sont-elles tracées? ✅ **Réalisé (US-599, ADR-0196)** : chronologie unique par demande, côté établissement et portail; restent à confirmer les modifications de la demande orientée et les disponibilités (hors demande). |
| Q22 | 8.4 | Aucun échange électronique exigé avec les systèmes des partenaires (p. ex. EÉSAD). Les échanges bidirectionnels **dans la solution** (8.4) restent exigés. | — | ✅ ➖ Portail partenaire; l'API d'échange externe n'est pas exigée. |
| Q23 | 8.5, 19.8 | Aucune réintégration électronique des services dispensés par les partenaires en vue de leur transfert à I-CLSC. 8.5 (confirmation) et 19.8 (transmission) restent inchangés. | — | ✅ ➖ |
| Q24 | 2.1 | 2.1 n'exige **pas** l'identification automatique des demandes réalisables avec les ressources disponibles. Seulement une file filtrable : nouvelles, urgentes, incomplètes, assignées, en attente, échues. | — | ✅ File de travail des demandes (ADR-0029). |
| Q25 | 2.6, 19.8 | Une visite **à plusieurs intervenants** transmet à I-CLSC des statistiques qui reflètent les **actes réalisés et les durées de chacun des intervenants**, selon le cadre normatif. | QR-24 | 🛠️ À vérifier. Un fait I-CLSC porte **un seul intervenant** et une durée (`FaitICLSC.Prestation`, FT1-20). Il faut confirmer qu'une visite à deux produit un fait **par participant**, avec ses actes et sa durée, et non un seul fait. |
| Q26 | 13.14 | L'organisme n'exige pas de contrôler ni de reporter le déploiement des versions. Le fournisseur doit lui permettre de **prendre connaissance des changements, d'en évaluer l'impact et de valider avant la production**. Les correctifs de sécurité et urgents peuvent suivre d'autres modalités. | QR-32 (en partie), QR-33 (13.14) | ✅ 📄 Notes de version, passage par Test/Formation avant la production (`05_processus_de_changement.md`). Il faut y décrire la voie rapide des correctifs de sécurité. 🟡 inchangé : environnements à souscrire. |

## 3. Stories à ouvrir

| Écart | Critère | ADD2 | Proposition |
|---|---|---|---|
| Tâches mises à jour hors ligne sur le téléphone | 5.6, 6.8 | Q10 | Transitions de « Mes tâches » mises en file chiffrée et rejouées au retour du réseau. Refus du serveur rendu à la synchronisation. |
| Remplaçant classé par proximité ou temps de déplacement | 6.5 | Q11 | Ajouter aux remplaçants proposés la distance ou le temps de trajet depuis la visite précédente (moteur de routes, ADR-0062). Le territoire d'intervention devient un critère, et non plus seulement l'équipe. |
| Historique des échanges avec les partenaires, par demande | 8.2, 8.4 | Q21 | Vue chronologique unique : qui (personne et organisation), quand, quoi. Consultable depuis la demande (établissement) et bornée au partenaire (portail). Conservée selon le calendrier. |
| Statistiques I-CLSC d'une visite à plusieurs | 2.6, 19.8 | Q25 | Vérifier le cas, puis produire un fait par participant, avec ses actes et sa durée. |
| Correspondance Clinibase CI et I-CLSC vers l'import de démarrage | 13.13 | Q3 | Gabarits de correspondance et essai à blanc sur 6 000 et 6 600 dossiers. Format des exports à obtenir de l'établissement. |

## 4. Nos questions toujours sans réponse

Ni l'addenda no 1 ni l'addenda no 2 ne répondent à **QM-13** et **QM-32**, transmises avec le premier envoi.
La lettre [questions_sans_reponse_apres_addenda_2.md](questions_sans_reponse_apres_addenda_2.md) (et son PDF)
les reprend.

**Ajouts du 2026-12-07.** Une revue des critères fonctionnels 1.1 à 12.2 encore 🟡 a relevé six points où
la réponse décide si le critère peut être déclaré conforme, ou ce qu'il faut construire. La lettre les
ajoute :

| # | Point | Critères | Question interne |
|---|---|---|---|
| 3 | Engagement d'intégration recevable au dépôt pour les critères qui dépendent des systèmes de l'établissement | 2.6, 3.1, 5.4, 8.4, 11.3 | QR-27 |
| 4 | Spécifications HL7 d'I-CLSC et environnement d'essai Mirth : fournis, et quand | 2.6, 3.1, 5.4, 19.8 à 19.10 | QR-24 |
| 5 | Accès au dossier limité au territoire, en plus de l'équipe — ✅ **réglable** par l'établissement, éteint par défaut (US-600, ADR-0197); la réponse dit seulement s'il faut l'allumer | 1.3, 2.1, 5.10, 18.8 | QR-06 |
| 6 | Route exécutée : position de l'appareil, ou ordre et heures réelles | 6.6 | — |
| 7 | Format d'archivage : PDF/A et données, ou FHIR/CDA | 3.8 | QR-33 |
| 8 | Comptes des partenaires : licences et authentification | 8.2, 8.3 | QR-33 |

**Ajouts du 2026-12-07 (2).** Huit questions qui peuvent changer le prix, la recevabilité ou le périmètre :
signature avec certificat et son prix (9), services tiers facturés à l'usage (10), visioconférence fournie
ou non (11), distribution de l'application mobile au dépôt et en production (12), appareils et
plateformes (13), forme des preuves de démonstration au dépôt (14), place de la reprise des données au
bordereau (15), date d'adjudication prévue (16).

Les autres restes 🟡 ne demandent pas de question avant le dépôt. Ce sont des valeurs que l'établissement
fixera à l'implantation (motifs, libellés, gabarits normés, calendriers de conservation, règles par type de
partenaire), des environnements à souscrire (stockage, antivirus, carte, notifications), ou des
démonstrations sur appareil réel.

**Délai.** La Régie (1.04.01) permet d'ignorer une question reçue **5 jours ouvrables ou moins avant le
dépôt**, soit à partir du **9 décembre 2026**. Le renvoi doit donc partir **au plus tard le 8 décembre**.
