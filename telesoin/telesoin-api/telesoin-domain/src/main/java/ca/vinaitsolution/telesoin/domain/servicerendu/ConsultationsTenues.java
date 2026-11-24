package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/** Port de lecture des consultations consignées (critère 5.8, ADR-0076), offert par le dossier de santé. */
public interface ConsultationsTenues {

    /** Les consultations de l'usager réalisées sur la période et qui font foi, de la plus ancienne à la plus récente. */
    List<ConsultationTenue> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager, Intervalle periode);
}
