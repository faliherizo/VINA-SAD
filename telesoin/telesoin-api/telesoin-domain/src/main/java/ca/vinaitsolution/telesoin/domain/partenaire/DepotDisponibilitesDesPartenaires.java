package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Les disponibilités déclarées par les partenaires (critère 8.4, ADR-0077), en ajout seul. */
public interface DepotDisponibilitesDesPartenaires {

    void ajouter(DisponibiliteDuPartenaire disponibilite);

    /** Les déclarations du partenaire qui finissent ce jour-là ou après, de la plus récente à la plus ancienne. */
    List<DisponibiliteDuPartenaire> depuis(ContexteAutorisation contexte, UUID partenaire, LocalDate jour);
}
