package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.stream.Collectors;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de persistance de la structure organisationnelle. */
@Repository
public class DepotOrganisationJpa implements DepotOrganisation {

    private final Repositories.TerritoireRepository territoires;
    private final Repositories.PointDeServiceRepository points;
    private final Repositories.EquipeRepository equipes;

    public DepotOrganisationJpa(Repositories.TerritoireRepository territoires,
                                Repositories.PointDeServiceRepository points,
                                Repositories.EquipeRepository equipes) {
        this.territoires = territoires;
        this.points = points;
        this.equipes = equipes;
    }

    @Override
    @Transactional
    public void enregistrerTerritoire(Territoire territoire) {
        TerritoireJpa entite = territoires
                .findByCodeAndEtablissement(territoire.code(), territoire.etablissement().code())
                .orElseGet(TerritoireJpa::new);
        entite.setCode(territoire.code());
        entite.setEtablissement(territoire.etablissement().code());
        entite.setLibelle(territoire.libelle());
        entite.setActif(territoire.actif());
        territoires.save(entite);
    }

    @Override
    @Transactional
    public void enregistrerPointDeService(PointDeService pointDeService) {
        PointDeServiceJpa entite = points
                .findByCodeAndEtablissement(pointDeService.code(),
                        pointDeService.etablissement().code())
                .orElseGet(PointDeServiceJpa::new);
        entite.setCode(pointDeService.code());
        entite.setEtablissement(pointDeService.etablissement().code());
        entite.setCodeTerritoire(pointDeService.codeTerritoire());
        entite.setLibelle(pointDeService.libelle());
        entite.setAdresse(pointDeService.adresse());
        entite.setActif(pointDeService.actif());
        entite.setType(pointDeService.type().map(IdentifiantValeur::valeur).orElse(null));
        entite.getServices().clear();
        pointDeService.services().forEach(service -> entite.getServices().add(service.valeur()));
        points.save(entite);
    }

    @Override
    @Transactional
    public void enregistrerEquipe(Equipe equipe) {
        EquipeJpa entite = equipes.findById(equipe.identifiant().valeur()).orElseGet(EquipeJpa::new);
        entite.setIdentifiant(equipe.identifiant().valeur());
        entite.setEtablissement(equipe.etablissement().code());
        entite.setCodePointDeService(equipe.codePointDeService());
        entite.setLibelle(equipe.libelle());
        entite.setActive(equipe.estActive());
        entite.getMembres().clear();
        entite.getMembres().addAll(equipe.membres());
        equipes.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Territoire> territoires(ContexteAutorisation contexte) {
        return territoires.findByEtablissementOrderByLibelleAsc(contexte.etablissement().code())
                .stream().map(DepotOrganisationJpa::versTerritoire).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PointDeService> pointsDeService(ContexteAutorisation contexte, String codeTerritoire) {
        String etablissement = contexte.etablissement().code();
        List<PointDeServiceJpa> entites = codeTerritoire == null || codeTerritoire.isBlank()
                ? points.findByEtablissementOrderByLibelleAsc(etablissement)
                : points.findByEtablissementAndCodeTerritoireOrderByLibelleAsc(etablissement,
                        codeTerritoire.trim().toUpperCase());
        return entites.stream().map(DepotOrganisationJpa::versPoint).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Equipe> equipes(ContexteAutorisation contexte, String codePointDeService) {
        String etablissement = contexte.etablissement().code();
        List<EquipeJpa> entites = codePointDeService == null || codePointDeService.isBlank()
                ? equipes.findByEtablissementOrderByLibelleAsc(etablissement)
                : equipes.findByEtablissementAndCodePointDeServiceOrderByLibelleAsc(etablissement,
                        codePointDeService.trim().toUpperCase());
        return entites.stream().map(DepotOrganisationJpa::versEquipe).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Equipe> equipesDe(ContexteAutorisation contexte, String identifiantUtilisateur) {
        return equipes.desMembres(contexte.etablissement().code(), identifiantUtilisateur).stream()
                .map(DepotOrganisationJpa::versEquipe).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Equipe> equipe(ContexteAutorisation contexte, IdentifiantEquipe identifiant) {
        return equipes.findByIdentifiantAndEtablissement(identifiant.valeur(),
                contexte.etablissement().code()).map(DepotOrganisationJpa::versEquipe);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Territoire> territoire(ContexteAutorisation contexte, String code) {
        return territoires.findByCodeAndEtablissement(normaliser(code),
                contexte.etablissement().code()).map(DepotOrganisationJpa::versTerritoire);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PointDeService> pointDeService(ContexteAutorisation contexte, String code) {
        return points.findByCodeAndEtablissement(normaliser(code), contexte.etablissement().code())
                .map(DepotOrganisationJpa::versPoint);
    }

    private static String normaliser(String code) {
        return code == null ? null : code.trim().toUpperCase();
    }

    private static Territoire versTerritoire(TerritoireJpa entite) {
        return new Territoire(entite.getCode(),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getLibelle(), entite.isActif());
    }

    private static PointDeService versPoint(PointDeServiceJpa entite) {
        return new PointDeService(entite.getCode(),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getCodeTerritoire(),
                entite.getLibelle(), entite.getAdresse(),
                Optional.ofNullable(entite.getType()).map(IdentifiantValeur::new),
                entite.getServices().stream().map(IdentifiantValeur::new).collect(Collectors.toSet()),
                entite.isActif());
    }

    private static Equipe versEquipe(EquipeJpa entite) {
        return Equipe.reconstituer(new IdentifiantEquipe(entite.getIdentifiant()),
                new IdentifiantEtablissement(entite.getEtablissement()),
                entite.getCodePointDeService(), entite.getLibelle(), entite.getMembres(),
                entite.isActive());
    }
}
