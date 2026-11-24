package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.DepotConsultations;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConsultationTenue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConsultationsTenues;
import java.util.Comparator;
import java.util.List;

/**
 * Adaptateur du port {@link ConsultationsTenues} (critère 5.8, ADR-0076), tenu à la racine de composition : seul le
 * contexte « santé » et elle lisent les agrégats du dossier de santé (AD-36). Les consultations du dossier de santé qui
 * font foi — une consultation rectifiée cède la place à sa rectification — et dont la réalisation tombe sur la période.
 */
public class ConsultationsTenuesDuDossier implements ConsultationsTenues {

    /** Autant que le dossier de santé en montre, et plus : une journée n'en compte jamais autant. */
    static final int CONSULTATIONS_PARCOURUES = 500;

    private final DepotConsultations consultations;

    public ConsultationsTenuesDuDossier(DepotConsultations consultations) {
        this.consultations = consultations;
    }

    @Override
    public List<ConsultationTenue> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             Intervalle periode) {
        return consultations.duDossier(contexte, usager, CONSULTATIONS_PARCOURUES).stream()
                .filter(Consultation::faitFoi)
                .filter(une -> !une.realiseeA().isBefore(periode.debut()) && une.realiseeA().isBefore(periode.fin()))
                .sorted(Comparator.comparing(Consultation::realiseeA))
                .map(une -> new ConsultationTenue(une.identifiant(), une.usager(), une.realiseeA(), une.motif(),
                        une.auteur()))
                .toList();
    }
}
