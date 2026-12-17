# ADR-0275 — Une question renvoyée à l'équipe part dans les mots de la personne

- **Statut** : Accepté
- **Date** : 2026-12-17
- **Exigences** : Contrat 10.26 (intelligence artificielle), Devis 18.4 (journalisation), 9.x (communication avec l'équipe)
- **S'appuie sur** : ADR-0020 (qualification de l'aide automatisée), ADR-0027 (moteur d'IA par établissement)
- **Story** : US-628 · **Migration** : aucune

## Contexte et problème

Quand une question touche l'état de santé, l'assistant la renvoie à l'équipe et propose le message que la personne
enverra d'un clic (« Transmettre à mon équipe »). Ce message était rédigé par le modèle. La consigne lui demandait
d'écrire « dans les mots de la personne, sans rien ajouter de clinique », mais seule la consigne l'en empêchait.

En répétant l'acte 15 du film le 2026-12-17, avec un petit modèle ouvert hébergé avec Télésoin, la question « Je suis
essoufflée depuis ce matin, est-ce normal ? » est arrivée à l'infirmière sous la forme d'une réassurance clinique
inventée (« vous n'êtes pas en danger »). Le message était présenté comme écrit par l'usagère.

## Options envisagées

1. **Renforcer la consigne.** Écartée : la protection dépendrait encore de la qualité du modèle, qui change avec le
   moteur que l'établissement retient.
2. **Filtrer le brouillon par mots clés.** Écartée : un filtre laisse toujours passer une tournure qu'il ne connaît pas.
3. **Transmettre la question telle que la personne l'a écrite (retenue).** Le modèle ne rédige plus rien en son nom.

## Décision

- `PoserUneQuestion` remplit `messageProposeALEquipe` avec la question posée lorsque la réponse oriente vers l'équipe,
  et le laisse vide sinon. Le brouillon du modèle est ignoré, quel que soit le moteur (Claude, ouvert, local).
- La règle 2 de la consigne demande `null` dans ce champ. Le schéma de sortie ne change pas.

## Conséquences

- **Positives** : l'équipe lit ce que la personne a écrit, et seulement cela. La garantie ne dépend plus du modèle.
- **Négatives** : une question mal formulée part telle quelle. La personne peut toujours écrire à son équipe par la messagerie.
- **Risque résiduel** : le texte d'orientation affiché à la personne vient toujours du modèle. Seule la consigne lui
  interdit d'y rassurer ou d'alarmer.

## Vérification

`PoserUneQuestionTest` (`messageALEquipeDeLaPersonne`, `aucunMessageSansOrientation`), les essais des assistants, et la
diapositive DEMO-SEC-11 du film, qui retrouve la question mot pour mot dans le fil de l'infirmière.
