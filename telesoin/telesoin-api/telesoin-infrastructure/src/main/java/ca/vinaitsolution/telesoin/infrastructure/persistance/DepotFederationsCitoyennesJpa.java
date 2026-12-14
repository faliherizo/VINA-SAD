package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotFederationsCitoyennes;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fournisseurs d'identité citoyenne des établissements (Liquibase 396; US-649, ADR-0264).
 *
 * <p>Mise à jour en place plutôt que suppression puis insertion, comme pour le personnel : aucune ligne ne s'efface
 * hors destruction sur instruction (FONC-T02), et l'auteur de chaque modification est au journal
 * ({@code ADMINISTRER_LA_FEDERATION}).
 */
@Repository
public class DepotFederationsCitoyennesJpa implements DepotFederationsCitoyennes {

    private final FederationsCitoyennesRepository federations;

    public DepotFederationsCitoyennesJpa(FederationsCitoyennesRepository federations) {
        this.federations = federations;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FederationCitoyenne> de(IdentifiantEtablissement etablissement) {
        return federations.findById(etablissement.code()).map(FederationCitoyenneJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FederationCitoyenne> actives() {
        return federations.findByActiveTrueOrderByEtablissementAsc().stream()
                .map(FederationCitoyenneJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void enregistrer(FederationCitoyenne federation) {
        FederationCitoyenneJpa ligne = federations.findById(federation.etablissement().code())
                .orElseGet(() -> FederationCitoyenneJpa.de(federation.etablissement()));
        federations.save(ligne.decrire(federation));
    }
}
