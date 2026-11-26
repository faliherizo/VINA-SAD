/**
 * Libellés de `index-patient.ts`, par clé du fichier de référence `i18n/interface_fr.properties` (critère 1.2,
 * ADR-0108).
 */
export const LIBELLES_INDEX_PATIENT = {
  'ecran.index-patient.nam':
    'Numéro d’assurance maladie',
  'ecran.index-patient.nom':
    'Nom de famille',
  'ecran.index-patient.prenom':
    'Prénom',
  'ecran.index-patient.naissance':
    'Date de naissance',
  'ecran.index-patient.interroger':
    'Interroger l’index',
  'ecran.index-patient.aide':
    'Par numéro d’assurance maladie, ou par nom et prénom. L’index propose; vous choisissez. Rien n’est fusionné ni écrasé.',
  'ecran.index-patient.personne':
    'L’index patient ne connaît personne qui corresponde.',
  'ecran.index-patient.reponses':
    '{{nombre}} personne(s) proposée(s) par l’index patient.',
  'ecran.index-patient.limite':
    'L’index limite ses réponses : précisez la recherche pour être sûr de voir la bonne personne.',
  'ecran.index-patient.illisibles':
    '{{nombre}} réponse(s) à l’identité invalide ne sont pas montrées.',
  'ecran.index-patient.sans-nam':
    'Numéro non communiqué',
  'ecran.index-patient.sans-naissance':
    'Naissance non communiquée',
  'ecran.index-patient.issue-nouveau':
    'Pas encore au registre.',
  'ecran.index-patient.issue-identique':
    'Déjà au registre, sans écart.',
  'ecran.index-patient.issue-divergent':
    'Déjà au registre, avec des écarts à corriger avant de rattacher.',
  'ecran.index-patient.issue-incomplet':
    'Identité incomplète : inscrivez la personne à la main.',
  'ecran.index-patient.ecart':
    '{{champ}} — index : {{index}}; registre : {{registre}}',
  'ecran.index-patient.inscrire':
    'Inscrire',
  'ecran.index-patient.rattacher':
    'Rattacher à la fiche',
  'ecran.index-patient.fiche-creee':
    'Fiche créée depuis l’index patient.',
  'ecran.index-patient.fiche-rattachee':
    'Fiche rattachée à l’index patient.',
  'ecran.index-patient.sans-reponse':
    'L’index patient n’a pas répondu.',
} as const;
