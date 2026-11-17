package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des contrats d'établissement. */
@Repository
public class DepotContratsJpa implements DepotContrats {

    private final Repositories.ContratEtablissementRepository lignes;

    public DepotContratsJpa(Repositories.ContratEtablissementRepository lignes) {
        this.lignes = lignes;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ContratDeLicence> de(IdentifiantEtablissement etablissement) {
        return lignes.findById(etablissement.code()).map(ligne -> new ContratDeLicence(etablissement, ligne.lot(),
                ligne.debut(), ligne.fin(), ligne.optionsPrevues(), ligne.optionsExercees(), ligne.plafondDeLicences(),
                ligne.seuilDAlerte(), ligne.regionDHebergement()));
    }

    @Override
    @Transactional
    public void enregistrer(ContratDeLicence contrat) {
        ContratEtablissementJpa ligne = lignes.findById(contrat.etablissement().code())
                .orElseGet(() -> new ContratEtablissementJpa(contrat.etablissement().code()));
        ligne.actualiser(contrat);
        lignes.save(ligne);
    }
}
