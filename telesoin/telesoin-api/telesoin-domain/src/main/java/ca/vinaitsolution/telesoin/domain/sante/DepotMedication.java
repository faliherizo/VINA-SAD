package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de conservation du profil médicamenteux. */
public interface DepotMedication {

    void enregistrer(LigneDeMedication ligne);

    Optional<LigneDeMedication> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Profil complet — lignes actives et arrêtées, les actives d'abord. */
    List<LigneDeMedication> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager);
}
