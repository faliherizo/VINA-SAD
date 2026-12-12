# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-407-synchronisation-des-saisies-de-terrain.md
Fonctionnalité: Paquet de tournée et synchronisation des saisies de terrain (Devis 6.4, 6.8, 6.9, US-406, US-407)
  L'intervenante emporte sa tournée et ce que chaque visite exige; ce qu'elle saisit sans réseau se rejoue une
  fois, n'écrase jamais ce qui a changé entre-temps, et ne se perd pas.

  Contexte:
    Étant donné une tournée avec une visite chez Jeanne et une visite annulée chez Paul

  Scénario: CE-01 — le paquet n'emporte rien de l'usager d'une visite annulée
    Quand l'intervenante télécharge sa tournée
    Alors le paquet compte 2 visites et le seul dossier de "Jeanne"

  Scénario: CE-02 — sans la permission, pas de tournée
    Quand une intervenante sans la permission télécharge sa tournée
    Alors la tournée est refusée

  Scénario: CE-03 — un lot renvoyé ne rejoue rien
    Quand l'intervenante synchronise deux fois la confirmation de la visite chez Jeanne
    Alors la première issue est "APPLIQUEE" et la seconde est déjà reçue
    Et la confirmation a été rejouée 1 fois

  Scénario: CE-04 — une confirmation devancée devient un conflit à réconcilier
    Étant donné le service de la visite chez Jeanne confirmé par un autre depuis le téléchargement
    Quand l'intervenante synchronise la confirmation de la visite chez Jeanne
    Alors l'issue est "EN_CONFLIT" avec une tâche de réconciliation et la saisie conservée

  Scénario: CE-05 — une saisie hors de la tournée est refusée sans rien garder
    Quand l'intervenante synchronise une confirmation d'une visite qui n'est pas la sienne
    Alors l'issue est "REFUSEE" sans rien de conservé

  Scénario: CE-06 — un identifiant réemployé pour une autre saisie refuse le lot entier
    Étant donné la confirmation de la visite chez Jeanne déjà reçue
    Quand l'intervenante réemploie son identifiant pour une autre visite
    Alors le lot est refusé et rien n'est rejoué de plus

  Scénario: CE-07 — la confirmation hors ligne dit le service, le lieu et les tâches réalisées (US-620, critère 7.1)
    Quand l'intervenante synchronise la confirmation de la visite chez Jeanne avec le service "Aide à domicile", le lieu "Chez sa fille" et 2 tâches réalisées
    Alors la confirmation a été rejouée 1 fois
    Et les services rendus reçoivent le service "Aide à domicile", le lieu "Chez sa fille" et 2 tâches réalisées

  Scénario: CE-08 — sans service, lieu ni tâches, la confirmation garde ceux du planifié
    Quand l'intervenante synchronise la confirmation de la visite chez Jeanne
    Alors les services rendus ne reçoivent ni service, ni lieu, ni tâche

  Scénario: CE-09 — la confirmation hors ligne dit le mode de réalisation (US-623, addenda 3 Q19)
    Quand l'intervenante synchronise la confirmation de la visite chez Jeanne en mode de réalisation "En visioconférence"
    Alors la confirmation a été rejouée 1 fois
    Et les services rendus reçoivent le mode de réalisation "En visioconférence"
