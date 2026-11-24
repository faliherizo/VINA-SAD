package ca.vinaitsolution.telesoin.domain.notification;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/** Les appareils mobiles enregistrés pour recevoir les notifications poussées (ADR-0095, Liquibase 136). */
public interface DepotJetonsDAppareil {

    /** Enregistre l'appareil; un jeton déjà connu dans l'établissement passe à cette personne et à cette date. */
    void enregistrer(JetonDAppareil jeton);

    List<JetonDAppareil> deLUtilisateur(IdentifiantEtablissement etablissement, String utilisateur);

    /** Retire un jeton que la passerelle dit périmé. */
    void retirer(IdentifiantEtablissement etablissement, String jeton);
}
