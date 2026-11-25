package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import java.util.List;
import java.util.StringJoiner;

/**
 * Le récapitulatif du service que l'usager signe (ADR-0103) : en toutes lettres, libellés de l'établissement et heures
 * locales, pour qu'il sache ce qu'il atteste. Il est conservé avec la preuve, tel que signé : un libellé renommé plus
 * tard ne change pas ce qui a été signé.
 */
final class RecapitulatifDuService {

    private RecapitulatifDuService() {
    }

    static String de(DemandeDePreuve demande) {
        OccurrencePrevue prevue = demande.prevue();
        ConstatDuService constat = demande.constat();
        LectureDesServicesRendus lecture = LectureDesServicesRendus.pour(demande.acces(), demande.contexte(),
                List.of(prevue));
        StringJoiner lignes = new StringJoiner("\n");
        lignes.add("Occurrence : " + prevue.identifiant() + " du " + prevue.jour());
        lignes.add("Usager : " + lecture.usager(prevue));
        lignes.add("Service : " + lecture.libelle(ReferentielsDeLOrganisation.SERVICE_OFFERT, constat.service()));
        lignes.add("Statut : " + lecture.libelle(ReferentielsDesServicesRendus.STATUT, constat.statut().valeur()));
        constat.realisation().ifPresent(rendu -> {
            lignes.add("Période : de " + lecture.local(rendu.periode().debut()) + " à "
                    + lecture.local(rendu.periode().fin()) + " (" + rendu.duree().toMinutes() + " min)");
            lignes.add("Lieu : " + rendu.lieu());
        });
        constat.justification().ifPresent(motif -> lignes.add("Motif : "
                + lecture.libelle(ReferentielsDesServicesRendus.MOTIF, motif.motif())
                + motif.precision().map(precision -> " — " + precision).orElse("")));
        lignes.add("Intervenant : " + demande.contexte().identifiantUtilisateur());
        return lignes.toString();
    }
}
