package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.PisteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.Recommandation;
import ca.vinaitsolution.telesoin.domain.interpretation.RevueProfessionnelle;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur de persistance des synthèses d'aide à l'interprétation.
 *
 * <p>Comme partout, chaque lecture est filtrée par l'établissement du contexte : une synthèse de la
 * Capitale-Nationale n'est jamais visible depuis l'Abitibi-Témiscamingue, quelle que soit la
 * connaissance qu'on a de son identifiant.
 */
@Repository
public class DepotSynthesesJpa implements DepotSyntheses {

    private final Repositories.SyntheseRepository repository;
    private final Repositories.ObservationDeSyntheseRepository observations;
    private final Repositories.PisteDeSyntheseRepository pistes;
    private final Repositories.RecommandationDeSyntheseRepository recommandations;

    public DepotSynthesesJpa(Repositories.SyntheseRepository repository,
                             Repositories.ObservationDeSyntheseRepository observations,
                             Repositories.PisteDeSyntheseRepository pistes,
                             Repositories.RecommandationDeSyntheseRepository recommandations) {
        this.repository = repository;
        this.observations = observations;
        this.pistes = pistes;
        this.recommandations = recommandations;
    }

    /**
     * Enregistre l'en-tête, puis les seuls éléments qui ne sont pas encore en base (FONC-T02) : les
     * observations, pistes et recommandations déjà écrites ne sont ni réécrites ni effacées. Une
     * synthèse n'en reçoit qu'à sa rédaction; les réenregistrer les laisserait intacts.
     */
    @Override
    @Transactional
    public void enregistrer(SyntheseClinique synthese) {
        SyntheseCliniqueJpa entete = repository.findById(synthese.identifiant())
                .orElseGet(SyntheseCliniqueJpa::new);
        copierEntete(synthese, entete);
        SyntheseCliniqueJpa enregistree = repository.save(entete);
        ajouterLesObservations(synthese, enregistree);
        ajouterLesPistes(synthese, enregistree);
        ajouterLesRecommandations(synthese, enregistree);
    }

    /**
     * Applique la revue sans toucher au contenu rédigé.
     *
     * <p>Seules les quatre colonnes de revue sont écrites. Réenregistrer l'agrégat entier
     * fonctionnerait aussi, mais rien n'empêcherait alors qu'un contenu subtilement différent
     * remplace l'original — et le dossier ne dirait plus ce que le rédacteur avait écrit.
     */
    @Override
    @Transactional
    public void statuer(SyntheseClinique synthese) {
        SyntheseCliniqueJpa persistee = repository.findById(synthese.identifiant())
                .orElseThrow(() -> new RessourceIntrouvable("refus.infrastructure.persistance.synthese-introuvable",
                        "Synthèse introuvable."));
        RevueProfessionnelle revue = synthese.revueEventuelle()
                .orElseThrow(() -> new IllegalStateException(
                        "statuer() appelé sur une synthèse sans revue."));
        persistee.setRevueAuteur(revue.auteur());
        persistee.setRevueStatut(revue.statut());
        persistee.setRevueCommentaire(revue.commentaire());
        persistee.setRevueFaiteA(revue.faiteA());
        repository.save(persistee);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SyntheseClinique> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return repository.findByIdentifiantAndEtablissement(identifiant,
                        contexte.etablissement().code())
                .map(DepotSynthesesJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SyntheseClinique> parUsager(ContexteAutorisation contexte, IdentifiantUsager usager,
                                            int limite) {
        return repository.findByEtablissementAndUsagerIdOrderByRedigeeADesc(
                        contexte.etablissement().code(), usager.valeur(), Limit.of(limite)).stream()
                .map(DepotSynthesesJpa::versDomaine)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SyntheseClinique> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                   Pagination pagination) {
        return repository.findByEtablissementAndUsagerIdOrderByRedigeeAAscIdentifiantAsc(
                        contexte.etablissement().code(), usager.valeur(),
                        PageRequest.of(pagination.numeroPage(), pagination.taillePage())).stream()
                .map(DepotSynthesesJpa::versDomaine)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SyntheseClinique> enAttenteDeRevue(ContexteAutorisation contexte, PorteeDeLecture portee,
                                                   int limite) {
        PorteeEnRequete visible = PorteeEnRequete.de(portee);
        return repository.enAttenteDeRevue(contexte.etablissement().code(), visible.limitee(), visible.equipes(),
                        Limit.of(limite)).stream()
                .map(DepotSynthesesJpa::versDomaine)
                .toList();
    }

    private static void copierEntete(SyntheseClinique synthese, SyntheseCliniqueJpa jpa) {
        jpa.setIdentifiant(synthese.identifiant());
        jpa.setUsagerId(synthese.usager().valeur());
        jpa.setEtablissement(synthese.etablissement().code());
        jpa.setDeclencheur(synthese.declencheur());
        jpa.setRedigeeA(synthese.redigeeA());
        jpa.setFenetreDebut(synthese.fenetreDebut());
        jpa.setFenetreFin(synthese.fenetreFin());
        jpa.setSourcesLues(synthese.sourcesLues());
        jpa.setNiveau(synthese.niveau());
        jpa.setResume(synthese.resume());
        jpa.setResumeUsager(synthese.resumePourLUsager());
        jpa.setSignature(synthese.signature());
        synthese.revueEventuelle().ifPresent(revue -> {
            jpa.setRevueAuteur(revue.auteur());
            jpa.setRevueStatut(revue.statut());
            jpa.setRevueCommentaire(revue.commentaire());
            jpa.setRevueFaiteA(revue.faiteA());
        });
    }

    /* Le rang d'un élément est sa position dans la synthèse : les nouveaux suivent ceux en base. */
    private void ajouterLesObservations(SyntheseClinique synthese, SyntheseCliniqueJpa jpa) {
        int rang = jpa.getObservations().size();
        for (Observation observation : HistoriqueEnAjoutSeul.aAjouter(synthese.observations(), rang)) {
            SyntheseCliniqueJpa.ObservationJpa ligne = new SyntheseCliniqueJpa.ObservationJpa();
            ligne.setIdentifiant(UUID.randomUUID());
            ligne.setSynthese(jpa);
            ligne.setRang(rang++);
            ligne.setSujet(observation.sujet());
            ligne.setConstat(observation.constat());
            ligne.setAppui(observation.appui());
            jpa.getObservations().add(observations.save(ligne));
        }
    }

    private void ajouterLesPistes(SyntheseClinique synthese, SyntheseCliniqueJpa jpa) {
        int rang = jpa.getPistes().size();
        for (PisteClinique piste : HistoriqueEnAjoutSeul.aAjouter(synthese.pistes(), rang)) {
            SyntheseCliniqueJpa.PisteJpa ligne = new SyntheseCliniqueJpa.PisteJpa();
            ligne.setIdentifiant(UUID.randomUUID());
            ligne.setSynthese(jpa);
            ligne.setRang(rang++);
            ligne.setIntitule(piste.intitule());
            ligne.setRaisonnement(piste.raisonnement());
            ligne.setCertitude(piste.certitude());
            ligne.setElementsAVerifier(new ArrayList<>(piste.elementsAVerifier()));
            jpa.getPistes().add(pistes.save(ligne));
        }
    }

    private void ajouterLesRecommandations(SyntheseClinique synthese, SyntheseCliniqueJpa jpa) {
        int rang = jpa.getRecommandations().size();
        for (Recommandation recommandation : HistoriqueEnAjoutSeul.aAjouter(synthese.recommandations(), rang)) {
            SyntheseCliniqueJpa.RecommandationJpa ligne = new SyntheseCliniqueJpa.RecommandationJpa();
            ligne.setIdentifiant(UUID.randomUUID());
            ligne.setSynthese(jpa);
            ligne.setRang(rang++);
            ligne.setLibelle(recommandation.libelle());
            ligne.setDelaiHeures((int) recommandation.delaiEnHeures());
            ligne.setJustification(recommandation.justification());
            jpa.getRecommandations().add(recommandations.save(ligne));
        }
    }

    private static SyntheseClinique versDomaine(SyntheseCliniqueJpa jpa) {
        RevueProfessionnelle revue = jpa.getRevueStatut() == null ? null
                : new RevueProfessionnelle(jpa.getRevueAuteur(), jpa.getRevueStatut(),
                        jpa.getRevueCommentaire(), jpa.getRevueFaiteA());
        return new SyntheseClinique(
                jpa.getIdentifiant(),
                new IdentifiantUsager(jpa.getUsagerId()),
                new IdentifiantEtablissement(jpa.getEtablissement()),
                jpa.getDeclencheur(),
                jpa.getRedigeeA(),
                jpa.getFenetreDebut(),
                jpa.getFenetreFin(),
                jpa.getSourcesLues(),
                jpa.getNiveau(),
                jpa.getResume(),
                jpa.getResumeUsager(),
                jpa.getObservations().stream()
                        .map(ligne -> new Observation(ligne.getSujet(), ligne.getConstat(),
                                ligne.getAppui()))
                        .toList(),
                jpa.getPistes().stream()
                        .map(ligne -> new PisteClinique(ligne.getIntitule(), ligne.getRaisonnement(),
                                ligne.getCertitude(), ligne.getElementsAVerifier()))
                        .toList(),
                jpa.getRecommandations().stream()
                        .map(ligne -> new Recommandation(ligne.getLibelle(),
                                Duration.ofHours(ligne.getDelaiHeures()), ligne.getJustification()))
                        .toList(),
                jpa.getSignature(),
                revue);
    }
}
