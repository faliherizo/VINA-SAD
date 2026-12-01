package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.partenaire.PartenairesPourLesAutresModules;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptateur du port {@link RessourcesDesMilieuxDeVie} (ADR-0172), tenu à la racine de composition : le module
 * « usager » ne requiert pas celui des partenaires. Si le module des partenaires n'est pas actif dans l'établissement,
 * aucune ressource n'est connue, et un milieu de vie se déclare sans elle.
 */
public class RessourcesDesMilieuxDeVieAuRepertoire implements RessourcesDesMilieuxDeVie {

    private final PartenairesPourLesAutresModules repertoire;
    private final GardeDesModules garde;

    public RessourcesDesMilieuxDeVieAuRepertoire(PartenairesPourLesAutresModules repertoire, GardeDesModules garde) {
        this.repertoire = repertoire;
        this.garde = garde;
    }

    @Override
    public List<RessourceDuMilieuDeVie> proposees(ContexteAutorisation contexte) {
        if (!garde.estActif(contexte, ConfigurationPartenaires.MODULE)) {
            return List.of();
        }
        return repertoire.ressourcesProposees(contexte);
    }

    @Override
    public Optional<RessourceDuMilieuDeVie> ressource(ContexteAutorisation contexte, UUID identifiant) {
        if (!garde.estActif(contexte, ConfigurationPartenaires.MODULE)) {
            return Optional.empty();
        }
        return repertoire.ressource(contexte, identifiant);
    }
}
