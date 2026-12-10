# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-413-dictionnaire-des-interventions.md
Fonctionnalité: Dictionnaire des interventions et des services (US-413, Devis 11.4)
  La fiche du dictionnaire complète une valeur de référentiel — définition, unité, durée normée, validité — et la
  rattache, par des correspondances datées, aux nomenclatures de l'établissement : un seul code par nomenclature à un
  moment donné; une correspondance se ferme, elle ne s'efface pas.

  Scénario: CE-01 — une fiche sans définition est refusée
    Quand on documente le service offert "Soins infirmiers" de la définition "   "
    Alors la fiche est refusée : "Une fiche du dictionnaire porte une définition."

  Scénario: CE-02 — la fiche complète la valeur sans la dupliquer
    Quand on documente le service offert "Soins infirmiers" de la définition "  Soins infirmiers à domicile  ", 45 minutes, depuis le "2026-01-01"
    Alors la fiche dit "Soins infirmiers à domicile", 45 minutes normées
    Et elle n'a aucune correspondance

  Plan du scénario: CE-03 — une durée normée tient dans une journée
    Quand on documente le service offert "Soins infirmiers" de la définition "Soins à domicile", <minutes> minutes, depuis le "2026-01-01"
    Alors la fiche est refusée : "Une durée normée va de 1 à 1440 minutes."

    Exemples:
      | minutes |
      | 0       |
      | 1441    |

  Scénario: CE-04 — seuls les référentiels lus par les rapports d'activité se documentent
    Quand on documente une valeur du référentiel "programme"
    Alors la fiche est refusée : "Le dictionnaire documente"

  Scénario: CE-05 — une correspondance I-CLSC harmonise le service
    Étant donné le service offert "Soins infirmiers" documenté depuis le "2026-01-01"
    Quand on ajoute la correspondance "SI-01" de la nomenclature "I-CLSC" depuis le "2026-01-01"
    Alors les codes en vigueur le "2026-06-01" sont "SI-01"

  Scénario: CE-06 — un second code de la même nomenclature sur la même période est refusé
    Étant donné le service offert "Soins infirmiers" documenté depuis le "2026-01-01"
    Et la correspondance "SI-01" de la nomenclature "I-CLSC" depuis le "2026-01-01"
    Quand on ajoute la correspondance "SI-02" de la nomenclature "I-CLSC" depuis le "2026-07-01"
    Alors la fiche est refusée : "La nomenclature a déjà le code « SI-01 » sur cette période : fermez-le avant d'en ajouter un autre."

  Scénario: CE-07 — deux nomenclatures coexistent
    Étant donné le service offert "Soins infirmiers" documenté depuis le "2026-01-01"
    Et la correspondance "SI-01" de la nomenclature "I-CLSC" depuis le "2026-01-01"
    Quand on ajoute la correspondance "1234" de la nomenclature "locale" depuis le "2026-01-01"
    Alors les codes en vigueur le "2026-06-01" sont "SI-01, 1234"

  Scénario: CE-08 — une correspondance fermée laisse la place à la suivante, et reste lisible avant sa fin
    Étant donné le service offert "Soins infirmiers" documenté depuis le "2026-01-01"
    Et la correspondance "SI-01" de la nomenclature "I-CLSC" depuis le "2026-01-01"
    Quand on ferme la correspondance "SI-01" le "2026-07-01"
    Et on ajoute la correspondance "SI-02" de la nomenclature "I-CLSC" depuis le "2026-07-01"
    Alors les codes en vigueur le "2026-06-30" sont "SI-01"
    Et les codes en vigueur le "2026-07-01" sont "SI-02"

  Scénario: CE-09 — une fermeture ne se repousse pas
    Étant donné le service offert "Soins infirmiers" documenté depuis le "2026-01-01"
    Et la correspondance "SI-01" de la nomenclature "I-CLSC" depuis le "2026-01-01"
    Et la correspondance "SI-01" fermée le "2026-07-01"
    Quand on ferme la correspondance "SI-01" le "2026-08-01"
    Alors la fiche est refusée : "Cette période est déjà close le 2026-07-01."

  Scénario: CE-10 — redéfinir ne touche pas les correspondances
    Étant donné le service offert "Soins infirmiers" documenté depuis le "2026-01-01"
    Et la correspondance "SI-01" de la nomenclature "I-CLSC" depuis le "2026-01-01"
    Quand on redéfinit la fiche : "Soins infirmiers à domicile et en clinique"
    Alors la fiche dit "Soins infirmiers à domicile et en clinique"
    Et les codes en vigueur le "2026-06-01" sont "SI-01"

  Scénario: CE-11 — un code saisi par erreur se retire le jour même, et le bon le remplace aussitôt
    Étant donné le service offert "Soins infirmiers" documenté depuis le "2026-01-01"
    Et la correspondance "SI-0I" de la nomenclature "I-CLSC" depuis le "2026-07-01"
    Quand on retire la correspondance "SI-0I" le "2026-07-01"
    Et on ajoute la correspondance "SI-01" de la nomenclature "I-CLSC" depuis le "2026-07-01"
    Alors les codes en vigueur le "2026-07-01" sont "SI-01"
    Et la correspondance "SI-0I" reste à la fiche, retirée

  Scénario: CE-12 — un code qui a déjà valu ne se retire pas, il se ferme
    Étant donné le service offert "Soins infirmiers" documenté depuis le "2026-01-01"
    Et la correspondance "SI-01" de la nomenclature "I-CLSC" depuis le "2026-01-01"
    Quand on retire la correspondance "SI-01" le "2026-07-01"
    Alors la fiche est refusée : "Le code « SI-01 » vaut depuis le 2026-01-01 : fermez-le plutôt, il a pu être transmis."
