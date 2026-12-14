package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.consentement.SeuilDAge;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Ce que l'établissement retient de la représentation (US-646, ADR-0263), en paramètres DYN-05 du module « usager ».
 * Les valeurs par défaut sont documentées et modifiables; les réponses de l'organisme aux questions Q-638b (accès du
 * parent après le seuil) et Q-638c (preuves, fréquence de revue) sont attendues.
 *
 * @param seuil                     l'âge du compte propre de l'usager (14 ans, CCQ art. 14)
 * @param delaiDeRevueEnMois        l'échéance de revue proposée à la désignation (12 mois, de 1 à 60)
 * @param preavisDeRevueEnJours     l'avance avec laquelle l'équipe est avisée de la revue (30 jours, de 1 à 180)
 * @param accesDuParentApresLeSeuil la représentation liée à la minorité est maintenue au seuil (vrai : l'équipe est
 *                                  avisée et décide, sans basculement automatique)
 * @param retraitALEcheance         une représentation dont l'échéance est passée sans revue prend fin (vrai)
 */
public record PolitiqueDeRepresentation(SeuilDAge seuil, int delaiDeRevueEnMois, int preavisDeRevueEnJours,
                                        boolean accesDuParentApresLeSeuil, boolean retraitALEcheance) {

    public static final int MOIS_MINIMUM = 1;
    public static final int MOIS_MAXIMUM = 60;
    public static final int MOIS_PAR_DEFAUT = 12;
    public static final int PREAVIS_MINIMUM = 1;
    public static final int PREAVIS_MAXIMUM = 180;
    public static final int PREAVIS_PAR_DEFAUT = 30;

    public PolitiqueDeRepresentation {
        Objects.requireNonNull(seuil, "seuil");
        if (delaiDeRevueEnMois < MOIS_MINIMUM || delaiDeRevueEnMois > MOIS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.usager.delai-de-revue-hors-bornes",
                    "Le délai de revue d'une représentation va de 1 à 60 mois.");
        }
        if (preavisDeRevueEnJours < PREAVIS_MINIMUM || preavisDeRevueEnJours > PREAVIS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.usager.preavis-de-revue-hors-bornes",
                    "Le préavis de revue d'une représentation va de 1 à 180 jours.");
        }
    }

    public static PolitiqueDeRepresentation parDefaut() {
        return new PolitiqueDeRepresentation(SeuilDAge.parDefaut(), MOIS_PAR_DEFAUT, PREAVIS_PAR_DEFAUT, true, true);
    }

    /** L'échéance de revue proposée pour une désignation faite ce jour. */
    public LocalDate echeanceProposee(LocalDate jour) {
        return jour.plusMonths(delaiDeRevueEnMois);
    }
}
