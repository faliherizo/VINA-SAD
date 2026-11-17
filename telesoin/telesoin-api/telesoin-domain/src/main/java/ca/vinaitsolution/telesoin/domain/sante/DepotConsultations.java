package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de conservation des consultations. */
public interface DepotConsultations {

    void enregistrer(Consultation consultation);

    Optional<Consultation> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Consultations du dossier, de la plus récemment réalisée à la plus ancienne. */
    List<Consultation> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager, int limite);
}
