package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;

/**
 * Ce que l'organisme a demandé : la cible, la personne qui l'a demandé pour lui, la date de
 * l'instruction et l'échéance.
 *
 * <p>En cours de contrat, l'échéance est celle que fixe l'organisme — le contrat ne dit que « dans un
 * délai raisonnable » (10.23.06 a). Au terme du contrat, elle ne se négocie pas : l'attestation de
 * destruction est transmise dans les 60 jours suivant la fin du contrat (10.23.06 b) iv)); voir
 * {@link #finDeContrat}.
 *
 * @param donneePar nom et fonction de la personne qui a donné l'instruction pour l'organisme
 */
public record TermesDeLInstruction(CibleDeLaDestruction cible, String donneePar, LocalDate recueLe,
                                   LocalDate echeance) {

    /** Contrat 10.23.06 b) iv) : « dans les SOIXANTE (60) jours suivant la fin du Contrat ». */
    public static final int JOURS_APRES_LA_FIN_DU_CONTRAT = 60;

    public TermesDeLInstruction {
        if (cible == null || recueLe == null || echeance == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.instruction-porte-cible-date-echeance",
                    "Une instruction porte sa cible, sa date et son échéance.");
        }
        if (donneePar == null || donneePar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.donnees.instruction-nomme-personne-qui-donnee-organisme",
                    "Une instruction nomme la personne qui l'a donnée pour l'organisme.");
        }
        // Au terme du contrat, l'échéance est contractuelle : une instruction consignée tard est
        // simplement en retard, elle ne repousse pas le délai.
        if (!cible.toutLEtablissement() && echeance.isBefore(recueLe)) {
            throw new RegleMetierViolee("refus.domaine.donnees.echeance-fixee-organisme-precede-instruction",
                    "L'échéance fixée par l'organisme ne précède pas son instruction.");
        }
        donneePar = donneePar.strip();
    }

    /** Destruction de fin de contrat : l'échéance court de la fin du contrat, non de l'instruction. */
    public static TermesDeLInstruction finDeContrat(String donneePar, LocalDate recueLe, LocalDate finDuContrat) {
        if (finDuContrat == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.fin-contrat-point-depart-delai-60-jours",
                    "La fin du contrat, point de départ du délai de 60 jours, doit être connue.");
        }
        return new TermesDeLInstruction(CibleDeLaDestruction.etablissement(), donneePar, recueLe,
                finDuContrat.plusDays(JOURS_APRES_LA_FIN_DU_CONTRAT));
    }
}
