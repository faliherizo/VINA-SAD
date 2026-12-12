# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-643-activation-du-compte-du-portail.md
Fonctionnalité: Activation du compte du portail par l'usager ou son proche (US-643, ADR-0244)
  L'usager, ou le proche invité, ouvre lui-même son compte par le lien reçu, le code de remise et la date de
  naissance de l'usager. Tout écart reçoit le même refus; cinq essais faux révoquent l'invitation. Le compte s'ouvre
  sous un identifiant attribué, et le second facteur est proposé ou imposé selon l'établissement.

  Contexte:
    Étant donné Rita, née le 1948-05-31, qui accorde la finalité « portail »

  Scénario: CE-01 — l'usager ouvre son compte sous un identifiant attribué
    Étant donné l'infirmière qui invite Rita au portail
    Quand Rita active son compte avec le bon code et le 1948-05-31
    Alors un compte d'usager est ouvert sous un identifiant attribué
    Et l'état de l'invitation de Rita est "CONSOMMEE"
    Et le second facteur est "proposé"

  Scénario: CE-02 — tout écart reçoit le même refus
    Étant donné l'infirmière qui invite Rita au portail
    Quand Rita active son compte avec le code "AAAAAAAA" et le 1948-05-31
    Et Rita active son compte avec le bon code et le 1948-05-30
    Et quelqu'un active un compte avec un jeton inconnu
    Alors les 3 refus sont identiques et ne nomment ni le code ni la date seuls

  Scénario: CE-03 — cinq essais faux révoquent l'invitation
    Étant donné l'infirmière qui invite Rita au portail
    Quand Rita se trompe de code 5 fois
    Et Rita active son compte avec le bon code et le 1948-05-31
    Alors l'activation est refusée
    Et l'état de l'invitation de Rita est "REVOQUEE"

  Scénario: CE-04 — l'invitation échue ou consommée ne s'active plus
    Étant donné l'infirmière qui invite Rita au portail
    Quand 73 heures passent avant l'activation
    Et Rita active son compte avec le bon code et le 1948-05-31
    Alors l'activation est refusée
    Étant donné l'infirmière qui invite Rita au portail
    Quand Rita active son compte avec le bon code et le 1948-05-31
    Et Rita active son compte avec le bon code et le 1948-05-31
    Alors l'activation est refusée

  Scénario: CE-05 — l'établissement impose le second facteur à l'usager
    Étant donné l'établissement qui impose le second facteur à l'usager
    Et l'infirmière qui invite Rita au portail
    Quand Rita active son compte avec le bon code et le 1948-05-31
    Alors le second facteur est "imposé"
    Et la connexion du compte ouvert exige le second facteur

  Scénario: CE-06 — le proche ouvre son compte, lié au dossier de Rita
    Étant donné l'infirmière qui invite le proche "Hélène Côté"
    Quand Hélène active son compte avec le bon code et le 1948-05-31
    Alors un compte de proche "Hélène Côté" est ouvert et lié au dossier de Rita

  Scénario: CE-07 — un mot de passe trop court n'use pas l'invitation
    Étant donné l'infirmière qui invite Rita au portail
    Quand Rita active son compte avec le bon code, le 1948-05-31 et le mot de passe "court"
    Alors l'activation est refusée par la politique des mots de passe
    Et l'état de l'invitation de Rita est "ACTIVE", sans essai compté
