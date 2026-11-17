package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de conservation des allergies et du statut allergique du dossier. */
public interface DepotAllergies {

    void enregistrer(AllergieOuIntolerance allergie);

    Optional<AllergieOuIntolerance> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Allergies du dossier, de la plus grave à la moins grave. */
    List<AllergieOuIntolerance> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager);

    void enregistrerLeStatut(StatutAllergiqueDuDossier statut);

    /**
     * Statut allergique consigné, s'il l'a été.
     *
     * <p>Un {@link Optional} vide signifie « la question n'a jamais été posée » — c'est une
     * information clinique, et le cas d'utilisation la traduit en
     * {@link StatutAllergiqueDuDossier#nonDocumente}.
     */
    Optional<StatutAllergiqueDuDossier> statut(ContexteAutorisation contexte,
                                               IdentifiantUsager usager);
}
