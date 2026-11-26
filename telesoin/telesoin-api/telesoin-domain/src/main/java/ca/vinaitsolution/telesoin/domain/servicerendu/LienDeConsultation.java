package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Le lien entre une occurrence planifiée et la consultation consignée qui l'a réalisée (critère 5.8, ADR-0076). En
 * ajout seul.
 */
public record LienDeConsultation(UUID occurrence, UUID consultation, IdentifiantEtablissement etablissement,
                                 String par, Instant le) {

    public LienDeConsultation {
        if (occurrence == null || consultation == null || etablissement == null || par == null || par.isBlank()
                || le == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.lien-consultation-nomme-son-occurrence-sa",
                    "Un lien de consultation nomme son occurrence, sa consultation, son auteur et "
                    + "sa date.");
        }
    }

    /**
     * Une consultation ne réalise une occurrence que si elle a été tenue avec son usager, le jour de l'occurrence.
     *
     * @param jourDeLaConsultation le jour, au calendrier de l'établissement, où la consultation a été réalisée
     */
    public static void exigerCompatible(OccurrencePrevue prevue, ConsultationTenue consultation,
                                        LocalDate jourDeLaConsultation) {
        if (prevue.usager().filter(consultation.usager()::equals).isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.consultation-ete-tenue-avec-usager-occurrence",
                    "Cette consultation n'a pas été tenue avec l'usager de l'occurrence.");
        }
        if (!jourDeLaConsultation.equals(prevue.jour())) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.consultation-eu-lieu-jour-occurrence",
                    "Cette consultation n'a pas eu lieu le jour de l'occurrence.");
        }
    }
}
