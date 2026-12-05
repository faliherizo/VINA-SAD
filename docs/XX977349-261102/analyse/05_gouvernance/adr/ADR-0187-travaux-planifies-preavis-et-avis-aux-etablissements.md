# ADR-0187 — Travaux planifiés : préavis, plafond mensuel et avis aux établissements

- **Statut** : Accepté (2026-12-02)
- **Date** : 2026-12-02
- **Exigences** : Devis 14.8 (avis 20 jours ouvrables avant un travail touchant l'environnement de Test/Formation, 30
  avant la Production); Devis 17.1 (maintenances planifiées exclues du calcul de disponibilité seulement si annoncées
  7 jours civils à l'avance et au plus 4 heures par mois); Devis 13.8 (l'exploitation agit sur les locataires;
  « changements et travaux planifiés » au rapport opérationnel)
- **Story** : US-586
- **S'appuie sur** : ADR-0148 (espace d'exploitation, contacts de l'organisme), ADR-0090 (sécurité au niveau des
  lignes), ADR-0086 (nature d'environnement d'une instance), ADR-0105 (jours ouvrables et jours fériés du soutien),
  ADR-0123 (refus traduisibles)

## Contexte et problème

La politique de préavis (20/30 jours ouvrables) était écrite dans `05_gouvernance/12` § 6, mais rien ne
l'appliquait : l'exploitation annonçait ses travaux hors de la plateforme, sans trace, et rien n'empêchait d'annoncer
trop tard ni de dépasser le plafond de 4 h par mois que le Devis 17.1 met à l'exclusion du calcul de disponibilité.
Les établissements n'avaient aucun moyen de voir, dans l'application, une interruption à venir.

Urgences-santé (`~/project/urgences-sante`) a déjà `/api/soutien/maintenances` (fenêtres annoncées 72 h à l'avance,
préavis par nature de changement, 12 h au plus, calcul de disponibilité par battements) et `/api/saas/maintenance`
(bannière). Le code y est écrit en cartes non typées (`Map<String, Object>`), sans architecture hexagonale, avec des
messages en dur, une seule portée (toute la plateforme) et sans avis aux contacts.

## Options envisagées

1. **Copier tel quel le modèle d'Urgences-santé** (préavis de 72 h ou par nature, bannière globale). Écartée : les
   délais du Devis 14.8 sont différents (20/30 jours ouvrables, par environnement), le plafond mensuel du 17.1 n'y
   existe pas, et la bannière n'a pas de portée par établissement.
2. **Une politique écrite seulement, contrôlée par revue**. Écartée : c'est l'état antérieur, qui ne prouve rien.
3. **Un agrégat `FenetreDeTravaux` et une politique pure dans le domaine; avis consignés; bandeau par environnement et
   par établissement** (retenue).

## Décision

1. **Domaine** (`domain.travaux`, sans dépendance) : `FenetreDeTravaux` (annonce, signature, annulation), `PlageDeTravaux`
   (12 h au plus, reprise d'Urgences-santé), `PorteeDesTravaux` (toute la plateforme ou des établissements nommés, jamais
   vide), `AnnonceDeTravaux` (motif français obligatoire, anglais facultatif; régime « urgente » et « exclue du
   calcul »), `EnvironnementDesTravaux` (`ESSAI_ET_FORMATION` : 20 jours ouvrables; `PRODUCTION` : 30).
2. **Politique** (`PolitiqueDesTravaux`) : (a) des travaux s'annoncent avant leur début; (b) hors urgence, le jour des
   travaux suit d'au moins N jours ouvrables entiers le jour de l'avis — les deux jours exclus, au calendrier du fuseau
   de la plateforme, hors samedis, dimanches et jours fériés du contrat (d'abord
   `telesoin.travaux.jours-feries`; depuis ADR-0192, la liste tenue par l'exploitation, commune au soutien); (c) une fenêtre exclue du calcul s'annonce au moins 7 jours civils à l'avance; (d) les
   fenêtres exclues, non annulées, d'un même environnement ne dépassent pas 240 minutes par mois civil du fuseau; une
   fenêtre à cheval compte dans chaque mois pour sa part. Les deux refus métier sont typés (`AvisTropTardif`,
   `PlafondMensuelDepasse`, réponse 422), les fautes de forme sont des `RegleMetierViolee`; tous portent leur clé
   traduisible (ADR-0123), et l'avis trop tardif dit le premier jour admis.
3. **Urgence** : une fenêtre « urgente » (correctif de sécurité urgent) se passe du préavis 14.8 — l'articulation avec
   l'organisme reste à trancher (QR-32) —, mais pour être exclue du calcul elle respecte les 7 jours et le plafond.
4. **Le plafond ne vise que les fenêtres exclues** : une fenêtre non exclue est une interruption comptée dans la
   disponibilité; la plafonner n'aurait aucun effet sur l'engagement de 99,9 %.
5. **Une fenêtre ne se modifie pas** : on l'annule (avant son début, une seule fois) et on en annonce une autre — le
   préavis court depuis l'avis donné. Sur PostgreSQL, un déclencheur refuse tout autre changement et tout retrait
   (Liquibase 231).
6. **Avis** : à l'annonce et à l'annulation, chaque contact (ADR-0148) des établissements touchés — non clôturés —
   reçoit un courriel bilingue (français puis anglais; textes dans `i18n/courriels_*.properties`) par le relais des
   notifications. Chaque envoi est consigné (`avis_de_travaux`, en ajout seul, cloisonné) avec son issue : `REMIS`,
   `NON_REMIS`, `SANS_RELAIS`, ou `SANS_CONTACT` pour un établissement qui n'a déclaré aucun contact. L'écran le montre
   à l'exploitation, qui sait qui prévenir autrement.
7. **Bandeau** : `GET /api/travaux-annonces`, ouvert à toute personne connectée, rend les fenêtres non annulées et non
   terminées de l'environnement servi par l'instance (`telesoin.environnement.nature` : production ou non), qui
   touchent l'établissement de la personne, débutant dans les 30 jours. La portée est cloisonnée par la sécurité au
   niveau des lignes : une session ne voit pas les établissements des autres.
8. **Disponibilité** : aucun rapport de disponibilité n'existe encore (aucune mesure en service, 17.1 🏗️). La plateforme
   fournit sa rubrique : `GET /api/exploitation/travaux-planifies/exclusions?environnement=&mois=` rend, fenêtre par
   fenêtre, les minutes que le calcul du mois exclut. Les seules fenêtres qui y figurent ont été admises à temps et
   sous le plafond.
9. **Accès** : tout sous `/api/exploitation/travaux-planifies`, réservé au super-administrateur par la chaîne de
   sécurité et par le cas d'utilisation; inscription et annulation journalisées (`PLANIFIER_DES_TRAVAUX`,
   `ANNULER_DES_TRAVAUX`).

## Conséquences

- Le préavis du Devis 14.8 et les conditions d'exclusion du 17.1 sont appliqués par le code et prouvés par les essais
  (domaine, BDD, PostgreSQL), non plus seulement écrits.
- La fenêtre hebdomadaire de 4 h prévue par `08 §8.5` (dimanche 1 h-5 h) ne peut plus être exclue du calcul chaque
  semaine : la plateforme refuse la deuxième fenêtre exclue du mois au-delà de 240 minutes.
- Les jours fériés doivent être tenus à jour (liste du contrat), comme pour le soutien : depuis ADR-0192, à l'écran
  « Jours fériés du contrat », sans redéploiement; la propriété `telesoin.travaux.jours-feries` est retirée.
- Le rapport de disponibilité, quand la mesure sera en service, lira la rubrique des exclusions sans la recalculer.
- Écarts avec Urgences-santé : délais et plafond du Devis plutôt que 72 h ou nature du changement; portée par
  établissement; avis aux contacts avec trace; bandeau filtré par environnement et par établissement; pas de message
  libre « actif/inactif » saisi à la main (le bandeau naît des fenêtres annoncées); pas de calcul par battements
  (la mesure de disponibilité relève des sondes, ADR-0133).
