package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Liaisons des identités citoyennes aux comptes (Liquibase 396; US-649, ADR-0264).
 *
 * <p>Lues et écrites avant qu'une session existe, sous le contournement nommé {@code authentification} que pose
 * {@code @HorsCloisonnement} sur les adresses de l'identité numérique et de l'activation; chaque requête nomme son
 * établissement. Deux activations simultanées de la même identité : la clé primaire refuse la seconde, à l'écriture
 * même ({@code saveAndFlush}).
 */
@Repository
public class DepotLiaisonsALIdentiteNumeriqueJpa implements DepotLiaisonsALIdentiteNumerique {

    private final LiaisonsALIdentiteNumeriqueRepository liaisons;

    public DepotLiaisonsALIdentiteNumeriqueJpa(LiaisonsALIdentiteNumeriqueRepository liaisons) {
        this.liaisons = liaisons;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LiaisonALIdentiteNumerique> duSujet(IdentifiantEtablissement etablissement,
                                                        SujetInstitutionnel sujet) {
        return liaisons.findByEtablissementAndEmetteurAndSujet(etablissement.code(), sujet.emetteur(), sujet.sujet())
                .map(LiaisonALIdentiteNumeriqueJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LiaisonALIdentiteNumerique> duCompte(IdentifiantEtablissement etablissement, String emetteur,
                                                         String compte) {
        return liaisons.findByEtablissementAndEmetteurAndCompte(etablissement.code(), emetteur, compte)
                .map(LiaisonALIdentiteNumeriqueJpa::versDomaine);
    }

    @Override
    @Transactional
    public void lier(LiaisonALIdentiteNumerique liaison) {
        liaisons.saveAndFlush(LiaisonALIdentiteNumeriqueJpa.de(liaison));
    }
}
