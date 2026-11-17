package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.parc.Appareil;
import ca.vinaitsolution.telesoin.domain.parc.DepotParc;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de persistance du parc. Les compteurs de la section 12 sont calculés en base. */
@Repository
public class DepotParcJpa implements DepotParc {

    private final Repositories.AppareilRepository repository;

    public DepotParcJpa(Repositories.AppareilRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void enregistrer(Appareil appareil) {
        AppareilJpa entite = repository.findById(appareil.numeroDeSerie()).orElseGet(AppareilJpa::new);
        entite.setNumeroDeSerie(appareil.numeroDeSerie());
        entite.setEtablissement(appareil.etablissement().code());
        entite.setFamille(appareil.famille());
        entite.setModele(appareil.modele());
        entite.setEntreEnParcA(appareil.entreEnParcA());
        entite.setEtat(appareil.etat());
        entite.setUsagerCourant(appareil.usagerCourant().map(IdentifiantUsager::valeur).orElse(null));
        entite.setAttribueA(appareil.attribueA().orElse(null));
        entite.setMotif(appareil.motifDuDernierChangement().orElse(null));
        entite.setReattributions(appareil.reattributions());
        repository.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Appareil> parNumeroDeSerie(ContexteAutorisation contexte, String numeroDeSerie) {
        return repository.findByNumeroDeSerieAndEtablissement(
                        numeroDeSerie == null ? null : numeroDeSerie.trim().toUpperCase(),
                        contexte.etablissement().code())
                .map(DepotParcJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Appareil> inventaire(ContexteAutorisation contexte, EtatAppareil etat,
                                     FamilleAppareil famille, Pagination pagination) {
        // Valeurs neutres accompagnées d'un drapeau plutôt que des paramètres nuls : PostgreSQL
        // refuse d'inférer le type d'un paramètre nul placé dans une clause.
        var resultat = repository.inventaire(
                contexte.etablissement().code(),
                etat != null, etat == null ? EtatAppareil.EN_STOCK : etat,
                famille != null, famille == null ? FamilleAppareil.BALANCE : famille,
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));

        return Page.de(resultat.getContent().stream().map(DepotParcJpa::versDomaine).toList(),
                pagination, resultat.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Appareil> chezLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return repository.findByUsagerCourantAndEtablissement(usager.valeur(),
                        contexte.etablissement().code())
                .stream().map(DepotParcJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CompteursParc compteurs(ContexteAutorisation contexte) {
        String etablissement = contexte.etablissement().code();
        return new CompteursParc(
                repository.countByEtablissement(etablissement),
                repository.compterChezLesUsagers(etablissement),
                repository.countByEtablissementAndEtat(etablissement, EtatAppareil.EN_STOCK),
                repository.totalDesReattributions(etablissement),
                repository.compterIndisponibles(etablissement));
    }

    private static Appareil versDomaine(AppareilJpa entite) {
        return Appareil.reconstituer(
                entite.getNumeroDeSerie(),
                new IdentifiantEtablissement(entite.getEtablissement()),
                entite.getFamille(),
                entite.getModele(),
                entite.getEntreEnParcA(),
                new Appareil.EtatPersisteAppareil(
                        entite.getEtat(),
                        entite.getUsagerCourant() == null
                                ? null : new IdentifiantUsager(entite.getUsagerCourant()),
                        entite.getAttribueA(),
                        entite.getMotif(),
                        entite.getReattributions()));
    }
}
