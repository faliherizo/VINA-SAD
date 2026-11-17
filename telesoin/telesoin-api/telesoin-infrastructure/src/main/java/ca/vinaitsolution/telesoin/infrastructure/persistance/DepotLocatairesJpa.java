package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotLocataires;
import ca.vinaitsolution.telesoin.domain.identite.Locataire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA de l'inventaire des locataires. */
@Repository
public class DepotLocatairesJpa implements DepotLocataires {

    private final Repositories.LocataireRepository locataires;

    public DepotLocatairesJpa(Repositories.LocataireRepository locataires) {
        this.locataires = locataires;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Locataire> parIdentifiant(IdentifiantEtablissement identifiant) {
        return locataires.findById(identifiant.code()).map(DepotLocatairesJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Locataire> tous() {
        return locataires.findAllByOrderByNomAsc().stream()
                .map(DepotLocatairesJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void enregistrer(Locataire locataire) {
        LocataireJpa entite = locataires.findById(locataire.identifiant().code())
                .orElseGet(LocataireJpa::new);
        entite.setIdentifiant(locataire.identifiant().code());
        entite.setNom(locataire.nom());
        entite.setRegion(locataire.region());
        entite.setRaccordeA(locataire.raccordeA());
        entite.setActif(locataire.estActif());
        locataires.save(entite);
    }

    private static Locataire versDomaine(LocataireJpa entite) {
        return Locataire.reconstituer(new IdentifiantEtablissement(entite.getIdentifiant()),
                entite.getNom(), entite.getRegion(), entite.getRaccordeA(), entite.isActif());
    }
}
