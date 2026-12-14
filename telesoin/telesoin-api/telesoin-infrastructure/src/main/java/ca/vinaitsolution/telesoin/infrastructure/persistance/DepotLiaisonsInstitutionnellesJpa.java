package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonInstitutionnelle;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Liaisons des sujets institutionnels aux comptes (Liquibase 202; ADR-0158, ADR-0249, ADR-0229).
 *
 * <p>Lues et écrites pendant la connexion, sous le contournement nommé {@code authentification} que pose
 * {@code @HorsCloisonnement} sur les adresses de la fédération; chaque requête nomme elle-même son établissement. Deux
 * premières connexions simultanées du même sujet : la base refuse la seconde liaison, à l'écriture même.
 */
@Repository
public class DepotLiaisonsInstitutionnellesJpa implements DepotLiaisonsInstitutionnelles {

    private final LiaisonsInstitutionnellesRepository liaisons;

    public DepotLiaisonsInstitutionnellesJpa(LiaisonsInstitutionnellesRepository liaisons) {
        this.liaisons = liaisons;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LiaisonInstitutionnelle> duSujet(IdentifiantEtablissement etablissement,
                                                     SujetInstitutionnel sujet) {
        return liaisons.findByEtablissementAndEmetteurAndSujetAndRetireeLeIsNull(etablissement.code(),
                sujet.emetteur(), sujet.sujet()).map(LiaisonInstitutionnelleJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LiaisonInstitutionnelle> duCompte(IdentifiantEtablissement etablissement, String emetteur,
                                                      String compte) {
        return liaisons.findByEtablissementAndEmetteurAndCompteAndRetireeLeIsNull(etablissement.code(), emetteur,
                compte).map(LiaisonInstitutionnelleJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LiaisonInstitutionnelle> deLObjet(IdentifiantEtablissement etablissement, String emetteur,
                                                      String objet) {
        return liaisons.findFirstByEtablissementAndEmetteurAndObjetAndRetireeLeIsNullOrderByLieeAAsc(
                etablissement.code(), emetteur, objet).map(LiaisonInstitutionnelleJpa::versDomaine);
    }

    @Override
    @Transactional
    public void lier(LiaisonInstitutionnelle liaison) {
        liaisons.saveAndFlush(LiaisonInstitutionnelleJpa.de(liaison));
    }
}
