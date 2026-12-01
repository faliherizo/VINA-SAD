package ca.vinaitsolution.telesoin.application.referentiel;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.CatalogueDesReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.DepotReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Charge le référentiel d'un établissement, et le sème à la première lecture (US-201).
 *
 * <p>Semer à la lecture plutôt qu'à l'inscription : un type ajouté par une nouvelle version trouve
 * ainsi ses valeurs de départ dans chaque établissement existant, sans migration. Une valeur ne se
 * supprimant jamais, un référentiel vide n'a jamais été semé — le semer de nouveau est sans risque. De même,
 * une valeur de départ ajoutée à un type existant y est complétée à la lecture suivante (US-564).
 */
public class ChargementDesReferentiels {

    private final CatalogueDesReferentiels catalogue;
    private final DepotReferentiels depot;
    private final Supplier<UUID> identifiants;

    public ChargementDesReferentiels(CatalogueDesReferentiels catalogue, DepotReferentiels depot,
                                     Supplier<UUID> identifiants) {
        this.catalogue = catalogue;
        this.depot = depot;
        this.identifiants = identifiants;
    }

    public CatalogueDesReferentiels catalogue() {
        return catalogue;
    }

    public Referentiel charger(IdentifiantEtablissement etablissement, String cle) {
        TypeDeReferentiel type = catalogue.type(cle);
        List<ValeurDeReferentiel> valeurs = depot.valeurs(etablissement, cle);
        if (!valeurs.isEmpty()) {
            return completer(Referentiel.de(type, etablissement, valeurs));
        }
        Referentiel seme = Referentiel.semer(type, etablissement, identifiants, parents(etablissement, type));
        depot.enregistrer(seme);
        return seme;
    }

    /** Une valeur de départ ajoutée par une version rejoint l'établissement déjà semé, sans migration (US-564). */
    private Referentiel completer(Referentiel existant) {
        if (!existant.manqueDeSemence()) {
            return existant;
        }
        // Le parent est chargé, donc complété lui aussi : la valeur de départ dont il relève y figure désormais.
        Referentiel complete = existant.completerLaSemence(identifiants, parents(existant.etablissement(),
                existant.type()));
        depot.enregistrer(complete);
        return complete;
    }

    public Optional<Referentiel> parents(IdentifiantEtablissement etablissement, TypeDeReferentiel type) {
        return type.parent().map(parent -> charger(etablissement, parent));
    }

    public void enregistrer(Referentiel referentiel) {
        depot.enregistrer(referentiel);
    }

    public UUID nouvelIdentifiant() {
        return identifiants.get();
    }
}
