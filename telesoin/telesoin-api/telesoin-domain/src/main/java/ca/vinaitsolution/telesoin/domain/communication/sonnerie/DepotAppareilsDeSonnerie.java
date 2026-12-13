package ca.vinaitsolution.telesoin.domain.communication.sonnerie;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/** Les appareils inscrits pour sonner aux appels d'un dossier (US-634, ADR-0251, Liquibase 390 / 391). */
public interface DepotAppareilsDeSonnerie {

    /** Inscrit l'appareil; un jeton déjà connu dans l'établissement passe à cette personne, ce dossier et cette date. */
    void enregistrer(AppareilDeSonnerie appareil);

    List<AppareilDeSonnerie> duDossier(IdentifiantEtablissement etablissement, IdentifiantUsager usager);

    /** Retire un jeton que la voie dit périmé. */
    void retirer(IdentifiantEtablissement etablissement, JetonDeSonnerie jeton);

    /** Retire le jeton de cette personne seulement — à sa déconnexion; sans effet sur celui d'une autre. */
    void retirerDe(IdentifiantEtablissement etablissement, String utilisateur, String jeton);
}
