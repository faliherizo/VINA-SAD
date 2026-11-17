package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des seconds facteurs d'authentification. */
@Repository
public class DepotSecondsFacteursJpa implements DepotSecondsFacteurs {

    private final Repositories.SecondFacteurRepository facteurs;

    public DepotSecondsFacteursJpa(Repositories.SecondFacteurRepository facteurs) {
        this.facteurs = facteurs;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SecondFacteur> parCompte(String identifiantCompte) {
        return facteurs.findById(identifiantCompte == null ? "" : identifiantCompte)
                .map(DepotSecondsFacteursJpa::versDomaine);
    }

    @Override
    @Transactional
    public void enregistrer(SecondFacteur facteur) {
        SecondFacteur.EtatPersiste etat = facteur.etatPersiste();
        facteurs.save(new SecondFacteurJpa(facteur.identifiantCompte(), facteur.secret(),
                etat.etat().name(), etat.dernierPasAccepte(), etat.echecsConsecutifs(),
                etat.verrouilleJusqua(), etat.empreintesDeSecours()));
    }

    @Override
    @Transactional
    public void retirer(String identifiantCompte) {
        facteurs.deleteById(identifiantCompte);
    }

    private static SecondFacteur versDomaine(SecondFacteurJpa ligne) {
        return SecondFacteur.reconstituer(ligne.compte(), ligne.secret(),
                new SecondFacteur.EtatPersiste(SecondFacteur.Etat.valueOf(ligne.etat()),
                        ligne.empreintesDeSecours(), ligne.dernierPas(), ligne.echecsConsecutifs(),
                        ligne.verrouilleJusqua()));
    }
}
