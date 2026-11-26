package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de conservation des consultations. */
public interface DepotConsultations {

    void enregistrer(Consultation consultation);

    Optional<Consultation> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Consultations du dossier, de la plus récemment réalisée à la plus ancienne. */
    List<Consultation> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager, int limite);

    /**
     * Les consultations de l'usager, page par page, de la plus anciennement réalisée à la plus récente — identifiant en second critère, pour un ordre total :
     * l'export du dossier les lit toutes, sans plafond et sans les tenir toutes dans une seule requête (ADR-0130).
     */
    List<Consultation> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager, Pagination pagination);

}
