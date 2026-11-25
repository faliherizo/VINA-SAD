# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-480-composition-des-routes.md
Fonctionnalité: Professions et prestataires externes dans les routes (US-480, critère 6.1)
  L'établissement règle si un service se réserve à des professions et si les prestataires externes entrent aux routes.
  Éteints par défaut, ces réglages laissent les compétences seules décider, comme avant.

  Contexte:
    Étant donné une infirmière interne, une auxiliaire interne et une prestataire externe

  Scénario: CE-01 — éteints, les réglages ne changent rien
    Quand les routes se composent sans réglage
    Alors "l'infirmière, l'auxiliaire, la prestataire" peuvent tenir les soins infirmiers

  Scénario: CE-02 — un service réservé à une profession
    Quand les soins infirmiers sont réservés aux infirmières
    Alors "l'infirmière" peuvent tenir les soins infirmiers

  Scénario: CE-03 — les prestataires externes écartés
    Quand les prestataires externes sont écartés des routes
    Alors "l'infirmière, l'auxiliaire" entrent aux routes
