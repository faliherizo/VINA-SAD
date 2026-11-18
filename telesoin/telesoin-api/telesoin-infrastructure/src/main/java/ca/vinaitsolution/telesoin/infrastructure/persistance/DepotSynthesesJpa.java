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
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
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

    public DepotSynthesesJpa(Repositories.SyntheseRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void enregistrer(SyntheseClinique synthese) {
        repository.save(versJpa(synthese));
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
                .orElseThrow(() -> new RessourceIntrouvable("Synthèse introuvable."));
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
    public List<SyntheseClinique> enAttenteDeRevue(ContexteAutorisation contexte, PorteeDeLecture portee,
                                                   int limite) {
        PorteeEnRequete visible = PorteeEnRequete.de(portee);
        return repository.enAttenteDeRevue(contexte.etablissement().code(), visible.limitee(), visible.equipes(),
                        Limit.of(limite)).stream()
                .map(DepotSynthesesJpa::versDomaine)
                .toList();
    }

    private static SyntheseCliniqueJpa versJpa(SyntheseClinique synthese) {
        SyntheseCliniqueJpa jpa = new SyntheseCliniqueJpa();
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

        List<SyntheseCliniqueJpa.ObservationJpa> observations = new ArrayList<>();
        for (int rang = 0; rang < synthese.observations().size(); rang++) {
            Observation observation = synthese.observations().get(rang);
            SyntheseCliniqueJpa.ObservationJpa ligne = new SyntheseCliniqueJpa.ObservationJpa();
            ligne.setIdentifiant(UUID.randomUUID());
            ligne.setSynthese(jpa);
            ligne.setRang(rang);
            ligne.setSujet(observation.sujet());
            ligne.setConstat(observation.constat());
            ligne.setAppui(observation.appui());
            observations.add(ligne);
        }
        jpa.setObservations(observations);

        List<SyntheseCliniqueJpa.PisteJpa> pistes = new ArrayList<>();
        for (int rang = 0; rang < synthese.pistes().size(); rang++) {
            PisteClinique piste = synthese.pistes().get(rang);
            SyntheseCliniqueJpa.PisteJpa ligne = new SyntheseCliniqueJpa.PisteJpa();
            ligne.setIdentifiant(UUID.randomUUID());
            ligne.setSynthese(jpa);
            ligne.setRang(rang);
            ligne.setIntitule(piste.intitule());
            ligne.setRaisonnement(piste.raisonnement());
            ligne.setCertitude(piste.certitude());
            ligne.setElementsAVerifier(new ArrayList<>(piste.elementsAVerifier()));
            pistes.add(ligne);
        }
        jpa.setPistes(pistes);

        List<SyntheseCliniqueJpa.RecommandationJpa> recommandations = new ArrayList<>();
        for (int rang = 0; rang < synthese.recommandations().size(); rang++) {
            Recommandation recommandation = synthese.recommandations().get(rang);
            SyntheseCliniqueJpa.RecommandationJpa ligne = new SyntheseCliniqueJpa.RecommandationJpa();
            ligne.setIdentifiant(UUID.randomUUID());
            ligne.setSynthese(jpa);
            ligne.setRang(rang);
            ligne.setLibelle(recommandation.libelle());
            ligne.setDelaiHeures((int) recommandation.delaiEnHeures());
            ligne.setJustification(recommandation.justification());
            recommandations.add(ligne);
        }
        jpa.setRecommandations(recommandations);
        return jpa;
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
