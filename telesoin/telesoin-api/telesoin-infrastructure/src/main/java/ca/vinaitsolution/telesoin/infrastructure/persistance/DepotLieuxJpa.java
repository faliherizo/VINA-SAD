package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lieux déjà localisés (ADR-0062, Liquibase 106; ADR-0229) : une adresse ne se géocode qu'une fois par établissement,
 * et la première localisation retenue fait foi.
 */
@Repository
public class DepotLieuxJpa implements DepotLieux {

    private final LieuxLocalisesRepository lieux;

    public DepotLieuxJpa(LieuxLocalisesRepository lieux) {
        this.lieux = lieux;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Coordonnees> lieu(IdentifiantEtablissement etablissement, AdresseNormalisee adresse) {
        return lieux.findByEtablissementAndAdresse(etablissement.code(), adresse.valeur())
                .map(LieuLocaliseJpa::versDomaine);
    }

    @Override
    @Transactional
    public void retenir(IdentifiantEtablissement etablissement, AdresseNormalisee adresse, Coordonnees coordonnees,
                        Instant le) {
        lieux.retenir(etablissement.code(), adresse.valeur(), coordonnees, le);
    }
}
