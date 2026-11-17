package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.education.DepotEducation;
import ca.vinaitsolution.telesoin.domain.education.FicheEducative;
import ca.vinaitsolution.telesoin.domain.education.RemiseFiche;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de la bibliothèque éducative et des remises. */
@Repository
public class DepotEducationJpa implements DepotEducation {

    private final Repositories.FicheEducativeRepository fiches;
    private final Repositories.RemiseFicheRepository remises;

    public DepotEducationJpa(Repositories.FicheEducativeRepository fiches,
                             Repositories.RemiseFicheRepository remises) {
        this.fiches = fiches;
        this.remises = remises;
    }

    @Override
    @Transactional
    public void publierFiche(FicheEducative fiche) {
        FicheEducativeJpa entite = new FicheEducativeJpa();
        entite.setCode(fiche.code());
        entite.setNumeroVersion(fiche.numeroVersion());
        entite.setEtablissement(fiche.etablissement().code());
        entite.setTitre(fiche.titre());
        entite.setResume(fiche.resume());
        entite.setContenu(fiche.contenu());
        entite.setLangue(fiche.langue());
        entite.setPublieeA(fiche.publieeA());
        entite.setPublieePar(fiche.publieePar());
        fiches.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FicheEducative> ficheCourante(ContexteAutorisation contexte, String code) {
        return fiches.versionsDescendantes(normaliser(code), contexte.etablissement().code(),
                Limit.of(1)).stream().findFirst().map(DepotEducationJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FicheEducative> fiche(ContexteAutorisation contexte, String code,
                                          int numeroVersion) {
        return fiches.findByCodeAndNumeroVersionAndEtablissement(normaliser(code), numeroVersion,
                contexte.etablissement().code()).map(DepotEducationJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FicheEducative> bibliotheque(ContexteAutorisation contexte, Pagination pagination) {
        var resultat = fiches.versionsCourantes(contexte.etablissement().code(),
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));
        return Page.de(resultat.getContent().stream().map(DepotEducationJpa::versDomaine).toList(),
                pagination, resultat.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public int prochainNumeroDeVersion(ContexteAutorisation contexte, String code) {
        return fiches.versionsDescendantes(normaliser(code), contexte.etablissement().code(),
                        Limit.of(1)).stream()
                .findFirst().map(entite -> entite.getNumeroVersion() + 1).orElse(1);
    }

    @Override
    @Transactional
    public void enregistrerRemise(RemiseFiche remise) {
        RemiseFicheJpa entite = remises.findById(remise.identifiant()).orElseGet(RemiseFicheJpa::new);
        entite.setIdentifiant(remise.identifiant());
        entite.setUsagerId(remise.usager().valeur());
        entite.setEtablissement(remise.etablissement().code());
        entite.setCodeFiche(remise.codeFiche());
        entite.setNumeroVersion(remise.numeroVersion());
        entite.setRemisePar(remise.remisePar());
        entite.setRemiseA(remise.remiseA());
        entite.setLueA(remise.lueA());
        remises.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RemiseFiche> remise(ContexteAutorisation contexte, UUID identifiant) {
        return remises.findByIdentifiantAndEtablissement(identifiant,
                contexte.etablissement().code()).map(DepotEducationJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RemiseFiche> remisesDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return remises.findByUsagerIdAndEtablissementOrderByRemiseADesc(usager.valeur(),
                contexte.etablissement().code()).stream().map(DepotEducationJpa::versDomaine).toList();
    }

    private static String normaliser(String code) {
        return code == null ? null : code.trim().toUpperCase();
    }

    private static FicheEducative versDomaine(FicheEducativeJpa entite) {
        return new FicheEducative(entite.getCode(), entite.getNumeroVersion(),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getTitre(),
                entite.getResume(), entite.getContenu(), entite.getLangue(), entite.getPublieeA(),
                entite.getPublieePar());
    }

    private static RemiseFiche versDomaine(RemiseFicheJpa entite) {
        return new RemiseFiche(entite.getIdentifiant(), new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getCodeFiche(),
                entite.getNumeroVersion(), entite.getRemisePar(), entite.getRemiseA(),
                entite.getLueA());
    }
}
