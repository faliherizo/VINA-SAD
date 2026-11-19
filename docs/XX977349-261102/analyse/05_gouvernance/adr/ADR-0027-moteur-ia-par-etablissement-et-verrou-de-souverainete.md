# ADR-0027 — Moteur d'IA retenu par l'établissement, verrou de souveraineté et inventaire exporté

- **Statut** : Proposé (réalisé le 2026-11-19, lot TI 15; à faire valider par l'organisme)
- **Date** : 2026-11-19
- **Exigences** : Devis 20.3, 21.1, 21.2, 21.4 (et 21.6, 21.7, 21.8 par ricochet); Contrat 10.26
- **Complète** : [ADR-0016](ADR-0016-ia-desactivee-par-defaut.md), [ADR-0020](ADR-0020-qualification-aide-interpretation-ia.md)

## Contexte et problème

Le Devis exige que « toutes les données de l'organisme, incluant […] traitements d'IA, sont stockées et
traitées au Canada » (20.3), que le soumissionnaire déclare toute fonctionnalité d'IA ou de « mécanisme
de décision automatisée » (21.1), en documente finalité, données, résultats, limites, fournisseur et
décisions influencées (21.2), et identifie tous les tiers participant au traitement (21.4).

Avant ce lot, trois écarts (10_exigences_du_devis.md, lot 15) :

1. **Moteur choisi par variable d'environnement de plateforme.** `telesoin.assistant.moteur`,
   `telesoin.guide.moteur` et `telesoin.interpretation.redacteur` désignaient un moteur pour **tous**
   les établissements servis. Deux établissements (lots 1 et 2) ne pouvaient pas faire des choix
   différents, et un redéploiement suffisait à faire rédiger un modèle pour tous.
2. **Aucun verrou sur le lieu de traitement.** Un moteur distant (Anthropic, protocole ouvert)
   démarrait sans que personne ait déclaré où il traite les données.
3. **Aucune fiche exportable.** Le registre des usages donnait finalité, sources et signature; ni
   résultats, ni limites, ni décisions influencées, ni supervision, ni tiers; et rien ne s'exportait.

## Facteurs de décision

- Les secrets d'accès aux fournisseurs sont de l'exploitation; la décision de confier des données à un
  fournisseur est de l'organisme (Contrat 10.26).
- Aucun usage d'un modèle sans autorisation écrite en vigueur (ADR-0016, ADR-0020) — règle conservée.
- Rien ne doit démarrer en affirmant un lieu que personne n'a déclaré; aucune valeur par défaut.
- Revenir aux règles locales doit rester possible sans attendre un redéploiement (21.6).
- L'inventaire doit être tiré de ce qui tourne, non rédigé à côté.

## Options envisagées

1. **La plateforme _offre_ des moteurs, l'établissement _retient_ le sien** : la configuration construit
   les moteurs disponibles (règles locales toujours, moteur distant s'il est configuré), chacun déclarant
   son fournisseur et son lieu; l'établissement retient un moteur par système, donnée datée, motivée,
   en ajout seul et journalisée; un modèle n'est retenu, puis sollicité, que sous autorisation en
   vigueur; tout moteur hors du Canada fait échouer le démarrage (**retenue**).
2. Une configuration par établissement (fichier ou variables préfixées par code) : choix toujours
   tenu par l'exploitation, invisible à l'organisme, et exige un redéploiement pour chaque changement.
3. Secrets d'accès saisis par l'établissement dans l'application : déplace des secrets de fournisseur
   dans la base de l'établissement (export, destruction, rotation), sans bénéfice pour le choix lui-même.
4. Statu quo avec une liste blanche de régions à l'exploitation : ne règle ni le choix par
   établissement ni l'inventaire.

## Décision

Option 1.

- **Domaine** (`domain/plateforme`) : `LieuDeTraitement` (pays ISO, région, déclarés), `MoteurDIa`
  (clé, signature, fournisseur, lieu, modèle ou règles, sortie du parc) avec deux verrous —
  `exigerAuCanada()` (`MoteurHorsDuCanada`) et, pour un modèle, le registre des autorisations
  (`AutorisationIaRequise`, sans règle de continuité, comme ADR-0020); `ChoixDeMoteurIa` et
  `ChoixDesMoteursIa` (historique en ajout seul, jamais rétroactif, le dernier entré en effet gouverne).
  Les ports `AssistantConversationnel` et `GuideDeLApplication` déclarent désormais
  `estFondeSurUnModele()`, comme `InterpreteClinique` (ADR-0020).
- **Application** : `MoteursDIa<P>` — moteurs offerts pour un système (le premier sert à défaut de
  choix : les règles locales), vérifiés à la construction (verrou au démarrage), résolus à chaque
  usage au jour de l'établissement (verrou à l'invocation). `PoserUneQuestion`,
  `PoserUneQuestionDUsage` et `RedacteurSousAutorisation` sollicitent le moteur retenu, jamais un
  bean de plateforme. `ChoisirLeMoteurIa` (permission `plateforme.gouvernance-ia.choisir-moteur`,
  modèle de rôle « Administration de l'établissement », acte `CHOISIR_LE_MOTEUR_IA`);
  `ExporterLInventaireDeLIa` (acte `EXPORTER_L_INVENTAIRE_IA`). `PerimetreDeLIa` décrit chaque système
  avec son nom, sa fiche (résultats, limites, décisions influencées, supervision, évaluation — libellés
  exigés au démarrage) et ses moteurs.
- **Systèmes déclarés** : assistant du domicile, guide de l'application, aide à l'interprétation, et
  **alertes de télésurveillance** — déclarées comme « mécanisme de décision automatisée » (21.1),
  règles déterministes, hors du champ de 10.26 (ADR-0020), sans choix de moteur.
- **Configuration** : `telesoin.{assistant,guide,interpretation}.hebergement.{pays,region}` exigés dès
  qu'un moteur distant est configuré (sans valeur par défaut), et `telesoin.{assistant,guide}.fournisseur`
  pour le protocole ouvert; Anthropic est nommé par l'adaptateur. Un moteur intégré déclare le lieu de
  la plateforme (`LieuDeTraitement.dansLaPlateforme()`).
- **Persistance** : Liquibase 074, table `choix_moteur_ia` portant l'établissement (export et destruction
  la couvrent sans classement particulier), commentée.
- **Interfaces** : `POST /api/gouvernance-ia/systemes/{systeme}/moteur`, `GET /api/gouvernance-ia/inventaire`
  (JSON en pièce jointe); écran « Gouvernance de l'IA » de l'établissement (choix et export), registre
  partagé avec l'exploitation (moteur retenu, offerts, historique, fiche).

**Qui choisit.** L'administration de l'établissement, non l'exploitation : le choix d'un moteur dit à qui
les données de l'organisme sont confiées. ADR-0016 avait écarté l'activation de l'IA par l'établissement
parce que le fournisseur doit vérifier l'autorisation : cette vérification demeure, puisqu'un modèle n'est
retenu que sous une autorisation inscrite au registre que tient l'exploitation.

**Ce qui n'est pas affirmé.** La plateforme ne vérifie pas où un fournisseur traite réellement les
données : elle exige une **déclaration**, qui engage et se vérifie contre le contrat du fournisseur.
Aucun fournisseur ni région n'est inscrit par défaut. En particulier, rien dans le dépôt n'établit que
l'API Anthropic traite au Canada : la configurer exige de déclarer un lieu canadien, ce qui n'est
possible que si le contrat du fournisseur le garantit. Le lieu « plateforme » des moteurs intégrés
renvoie à l'hébergement de la plateforme, lui-même 🏗️ (20.3, 20.4).

## Conséquences

**Positives** : deux établissements servis par la même plateforme font des choix différents; revenir aux
règles locales est immédiat et tracé; un moteur hors du Canada ne démarre pas; l'inventaire et les fiches
se remettent tels quels à l'organisme; les tiers (21.4) sont ceux qui reçoivent réellement des données.

**Négatives** : un déploiement qui avait configuré un moteur distant le voit désormais **offert, non
servi** : chaque établissement doit le retenir, sous autorisation, après la mise à jour (à annoncer);
un déploiement distant sans lieu ou sans fournisseur déclaré ne démarre plus. L'inventaire est en JSON :
la mise en forme pour la soumission reste un livrable documentaire. L'EFVP (21.7) n'est pas consignée
dans la plateforme : la fiche le dit.

**À faire valider par l'organisme** : la qualification des alertes comme « mécanisme de décision
automatisée » déclaré mais non soumis à l'autorisation (QR-17); le choix confié à l'administration de
l'établissement plutôt qu'à l'exploitation; la suffisance d'une déclaration de lieu (plutôt qu'une preuve
contractuelle versée au registre).

## Conformité

- Domaine : `MoteurDIaTest` (lieu, déclaration, verrous, choix non rétroactif, régime selon le moteur).
- Application : `MoteursIaApplicationTest` (verrou au démarrage, moteur par défaut, modèle sous
  autorisation et retrait, choix non offert, refus, fiches, inventaire, tiers);
  `PoserUneQuestionTest#modeleSansAutorisation`; `GouvernanceIaApplicationTest`; `AideALInterpretationTest`.
- Démarrage : `VerrouDeSouveraineteTest` (lieu et fournisseur exigés, hors du Canada refusé, moteur
  distant offert mais non retenu).
- PostgreSQL : `MoteursIaSurPostgresTest` (historique relu, registre réel, systèmes déployés, HTTP,
  inventaire journalisé); `DonneesDeLEtablissementSurPostgresTest`, `DestructionSurPostgresTest`
  (table 074 exportée et effacée).
- E2E : `exigences/gouvernance-ia.spec.ts` (choix, export, quatre largeurs, axe-core).

## Liens

ADR-0016 · ADR-0020 · QR-17 · Devis 20.3, 21.1-21.4 · Contrat 10.26.
