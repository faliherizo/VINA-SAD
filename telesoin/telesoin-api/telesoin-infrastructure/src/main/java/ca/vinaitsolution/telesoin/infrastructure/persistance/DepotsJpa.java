package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.suivi.CritereCohorte;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.DepotProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateurs de persistance : implémentations JPA des ports définis par le domaine.
 *
 * <p>Chaque lecture est filtrée par l'établissement du {@link ContexteAutorisation} reçu. C'est la
 * deuxième barrière de cloisonnement (décision d'architecture AD-05) ; la troisième est la sécurité
 * au niveau des lignes appliquée en base, et la première la signature même des cas d'utilisation.
 */
public final class DepotsJpa {

    private DepotsJpa() {
    }

    @Repository
    public static class Mesures implements DepotMesures {

        private final Repositories.MesureRepository repository;

        public Mesures(Repositories.MesureRepository repository) {
            this.repository = repository;
        }

        @Override
        @Transactional
        public void enregistrer(Mesure mesure) {
            repository.save(MappeursJpa.versJpa(mesure));
        }

        @Override
        @Transactional(readOnly = true)
        public List<Mesure> historique(ContexteAutorisation contexte, IdentifiantUsager usager,
                                       Parametre parametre, Instant depuis, Instant jusqua) {
            return repository.historique(usager.valeur(), contexte.etablissement().code(),
                            parametre, depuis, jusqua)
                    .stream().map(MappeursJpa::versDomaine).toList();
        }

        @Override
        @Transactional(readOnly = true)
        public List<Mesure> dernieresMesures(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             int limite) {
            return repository.findByUsagerIdAndEtablissementOrderByPriseADesc(
                            usager.valeur(), contexte.etablissement().code(), Limit.of(limite))
                    .stream().map(MappeursJpa::versDomaine).toList();
        }

        @Override
        @Transactional(readOnly = true)
        public List<Mesure> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             Pagination pagination) {
            return repository.findByUsagerIdAndEtablissementOrderByPriseAAscIdAsc(usager.valeur(),
                            contexte.etablissement().code(), PageRequest.of(pagination.numeroPage(),
                                    pagination.taillePage()))
                    .stream().map(MappeursJpa::versDomaine).toList();
        }
    }

    @Repository
    public static class MesuresAttendues implements DepotMesuresAttendues {

        private final Repositories.MesureAttendueRepository repository;

        public MesuresAttendues(Repositories.MesureAttendueRepository repository) {
            this.repository = repository;
        }

        @Override
        @Transactional
        public void enregistrer(MesureAttendue attendue) {
            repository.save(MappeursJpa.versJpa(attendue));
        }

        @Override
        @Transactional
        public void enregistrerToutes(List<MesureAttendue> attendues) {
            repository.saveAll(attendues.stream().map(MappeursJpa::versJpa).toList());
        }

        @Override
        @Transactional(readOnly = true)
        public List<MesureAttendue> candidatesPourRapprochement(IdentifiantUsager usager,
                                                                Parametre parametre, Instant prisA) {
            // Les deux statuts encore rattachables : PLANIFIEE (mesure à l'heure) et NON_PRISE
            // (bascule rétroactive vers PRISE_NON_TRANSMISE — question 5 de l'avis).
            return repository.ouvertes(usager.valeur(), parametre,
                            List.of(StatutMesureAttendue.PLANIFIEE, StatutMesureAttendue.NON_PRISE))
                    .stream()
                    .map(MappeursJpa::versDomaine)
                    .filter(occurrence -> occurrence.fenetre().contient(prisA))
                    .toList();
        }

        @Override
        @Transactional(readOnly = true)
        public List<MesureAttendue> echuesNonResolues(Instant maintenant, int limite) {
            return repository.parStatut(StatutMesureAttendue.PLANIFIEE, Limit.of(limite))
                    .stream()
                    .map(MappeursJpa::versDomaine)
                    .filter(occurrence -> maintenant.isAfter(occurrence.fenetre().fin()))
                    .toList();
        }

        @Override
        @Transactional(readOnly = true)
        public List<MesureAttendue> recentes(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             Parametre parametre, int limite) {
            return repository.findByUsagerIdAndEtablissementAndParametreOrderByEcheanceDesc(
                            usager.valeur(), contexte.etablissement().code(), parametre, Limit.of(limite))
                    .stream().map(MappeursJpa::versDomaine).toList();
        }

        @Override
        @Transactional(readOnly = true)
        public List<MesureAttendue> recentesDe(ContexteAutorisation contexte, IdentifiantUsager usager,
                                               int limite) {
            return repository.findByUsagerIdAndEtablissementOrderByEcheanceDesc(
                            usager.valeur(), contexte.etablissement().code(), Limit.of(limite))
                    .stream().map(MappeursJpa::versDomaine).toList();
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<MesureAttendue> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return repository.findByIdAndEtablissement(identifiant, contexte.etablissement().code())
                    .map(MappeursJpa::versDomaine);
        }
    }

    @Repository
    public static class Alertes implements DepotAlertes {

        private final Repositories.AlerteRepository repository;
        private final Repositories.TransitionAlerteRepository transitions;

        public Alertes(Repositories.AlerteRepository repository,
                       Repositories.TransitionAlerteRepository transitions) {
            this.repository = repository;
            this.transitions = transitions;
        }

        /**
         * L'état courant de l'alerte est mis à jour; ses transitions, historique en ajout seul, ne
         * reçoivent que les nouvelles lignes (FONC-T02) — celles déjà en base ne sont ni réécrites
         * ni effacées, et gardent leur identifiant.
         */
        @Override
        @Transactional
        public void enregistrer(Alerte alerte) {
            AlerteJpa entite = repository.findById(alerte.identifiant()).orElseGet(AlerteJpa::new);
            MappeursJpa.copierEtat(alerte, entite);
            AlerteJpa enregistree = repository.save(entite);
            HistoriqueEnAjoutSeul.aAjouter(alerte.transitions(), enregistree.getTransitions().size())
                    .forEach(transition -> enregistree.getTransitions()
                            .add(transitions.save(MappeursJpa.versJpa(transition, enregistree))));
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<Alerte> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return repository.findByIdAndEtablissement(identifiant, contexte.etablissement().code())
                    .map(MappeursJpa::versDomaine);
        }

        @Override
        @Transactional(readOnly = true)
        public Page<Alerte> fileOuverte(ContexteAutorisation contexte,
                                        java.util.Set<ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte> niveaux,
                                        PorteeDeLecture portee, Pagination pagination) {
            boolean filtrer = niveaux != null && !niveaux.isEmpty();
            PorteeEnRequete visible = PorteeEnRequete.de(portee);
            var resultat = repository.fileOuverte(
                    contexte.etablissement().code(),
                    filtrer,
                    // Collection non vide exigée par la clause « in », neutralisée par le drapeau.
                    filtrer ? niveaux
                            : java.util.Set.of(ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte.CRITIQUE),
                    visible.limitee(), visible.equipes(),
                    PageRequest.of(pagination.numeroPage(), pagination.taillePage()));

            return Page.de(resultat.getContent().stream().map(MappeursJpa::versDomaine).toList(),
                    pagination, resultat.getTotalElements());
        }

        @Override
        @Transactional(readOnly = true)
        public CompteursAlertes compteurs(ContexteAutorisation contexte, PorteeDeLecture portee) {
            String etablissement = contexte.etablissement().code();
            PorteeEnRequete visible = PorteeEnRequete.de(portee);
            return new CompteursAlertes(
                    repository.compterOuvertes(etablissement, visible.limitee(), visible.equipes()),
                    repository.compterPrioritaires(etablissement, visible.limitee(), visible.equipes()),
                    repository.compterNonConsultees(etablissement, visible.limitee(), visible.equipes()),
                    repository.plusAnciennementGenereeA(etablissement, visible.limitee(), visible.equipes()));
        }

        @Override
        @Transactional(readOnly = true)
        public List<Alerte> parUsager(ContexteAutorisation contexte, IdentifiantUsager usager, int limite) {
            return repository.findByUsagerIdAndEtablissementOrderByGenereeADesc(
                            usager.valeur(), contexte.etablissement().code(), Limit.of(limite))
                    .stream().map(MappeursJpa::versDomaine).toList();
        }

        @Override
        @Transactional(readOnly = true)
        public List<Alerte> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             Pagination pagination) {
            return repository.findByUsagerIdAndEtablissementOrderByGenereeAAscIdAsc(usager.valeur(),
                            contexte.etablissement().code(), PageRequest.of(pagination.numeroPage(),
                                    pagination.taillePage()))
                    .stream().map(MappeursJpa::versDomaine).toList();
        }
    }

    @Repository
    public static class Episodes implements DepotEpisodesSuivi {

        /** Valeur de remplissage, jamais comparée : le drapeau qui l'accompagne est alors faux. */
        private static final UUID IDENTIFIANT_NEUTRE =
                UUID.fromString("00000000-0000-0000-0000-000000000000");

        private final Repositories.EpisodeSuiviRepository repository;
        private final Repositories.TransitionSuiviRepository transitions;

        public Episodes(Repositories.EpisodeSuiviRepository repository,
                        Repositories.TransitionSuiviRepository transitions) {
            this.repository = repository;
            this.transitions = transitions;
        }

        /** Même règle que pour une alerte : état courant mis à jour, transitions en ajout seul. */
        @Override
        @Transactional
        public void enregistrer(EpisodeSuivi episode) {
            EpisodeSuiviJpa entite = repository.findById(episode.identifiant()).orElseGet(EpisodeSuiviJpa::new);
            MappeursJpa.copierEtat(episode, entite);
            EpisodeSuiviJpa enregistre = repository.save(entite);
            HistoriqueEnAjoutSeul.aAjouter(episode.transitions(), enregistre.getTransitions().size())
                    .forEach(transition -> enregistre.getTransitions()
                            .add(transitions.save(MappeursJpa.versJpa(transition, enregistre))));
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<EpisodeSuivi> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return repository.findByIdAndEtablissement(identifiant, contexte.etablissement().code())
                    .map(MappeursJpa::versDomaine);
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<EpisodeSuivi> episodeOuvert(IdentifiantUsager usager) {
            return repository.episodeOuvert(usager.valeur()).map(MappeursJpa::versDomaine);
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<EpisodeSuivi> episodeOuvertDe(ContexteAutorisation contexte,
                                                      IdentifiantUsager usager) {
            return repository.episodeOuvertDe(usager.valeur(), contexte.etablissement().code())
                    .map(MappeursJpa::versDomaine);
        }

        @Override
        @Transactional(readOnly = true)
        public Page<EpisodeSuivi> cohorte(ContexteAutorisation contexte, CritereCohorte criteres,
                                          PorteeDeLecture portee, Pagination pagination) {
            PorteeEnRequete visible = PorteeEnRequete.de(portee);
            var resultat = repository.cohorte(
                    contexte.etablissement().code(),
                    criteres.filtreParEtat(),
                    // Une collection vide ferait échouer la clause « in » sur certains moteurs :
                    // on fournit un état factice, neutralisé par le drapeau ci-dessus.
                    criteres.filtreParEtat() ? criteres.etats() : java.util.Set.of(EtatSuivi.ACTIF),
                    criteres.protocoleEventuel().orElse(null),
                    // « % » n'exclut rien : c'est la valeur neutre du critère textuel.
                    criteres.termeEventuel().map(terme -> "%" + terme.toLowerCase() + "%").orElse("%"),
                    criteres.usagerExact().isPresent(),
                    criteres.usagerExact().orElse(IDENTIFIANT_NEUTRE),
                    // Même raison que pour les états : jamais de collection vide dans une clause « in ».
                    criteres.rechercheParNom(),
                    criteres.rechercheParNom()
                            ? criteres.usagersNommes().stream().map(IdentifiantUsager::valeur).toList()
                            : java.util.List.of(IDENTIFIANT_NEUTRE),
                    visible.limitee(), visible.equipes(),
                    PageRequest.of(pagination.numeroPage(), pagination.taillePage()));

            return Page.de(resultat.getContent().stream().map(MappeursJpa::versDomaine).toList(),
                    pagination, resultat.getTotalElements());
        }

        @Override
        @Transactional(readOnly = true)
        public long compterUsagersUniques(ContexteAutorisation contexte) {
            return repository.compterUsagersUniques(contexte.etablissement().code());
        }

        @Override
        @Transactional(readOnly = true)
        public long compterSuivisDansLEtat(ContexteAutorisation contexte, EtatSuivi etat) {
            return repository.countByEtablissementAndEtat(contexte.etablissement().code(), etat);
        }
    }

    @Repository
    public static class Protocoles implements DepotProtocoles {

        private final Repositories.RegleAlerteRepository reglesRepository;
        private final Repositories.JeuDeSeuilsRepository seuilsRepository;

        public Protocoles(Repositories.RegleAlerteRepository reglesRepository,
                          Repositories.JeuDeSeuilsRepository seuilsRepository) {
            this.reglesRepository = reglesRepository;
            this.seuilsRepository = seuilsRepository;
        }

        @Override
        @Transactional(readOnly = true)
        public List<RegleAlerte> reglesApplicables(String codeProtocole, int numeroVersion) {
            return reglesRepository.findByCodeProtocoleAndVersionProtocole(codeProtocole, numeroVersion)
                    .stream().map(MappeursJpa::versDomaine).toList();
        }

        /**
         * Version des seuils en vigueur à une date donnée — jamais « la plus récente ». Une mesure
         * retransmise après une coupure s'évalue avec les bornes de son époque.
         */
        @Override
        @Transactional(readOnly = true)
        public Optional<JeuDeSeuils> seuilsEnVigueur(IdentifiantUsager usager, Instant aLaDate) {
            return seuilsRepository.versionsAvant(usager.valeur(), aLaDate, Limit.of(1))
                    .stream().findFirst().map(MappeursJpa::versDomaine);
        }

        @Override
        @Transactional
        public void enregistrerSeuils(JeuDeSeuils seuils) {
            seuilsRepository.save(MappeursJpa.versJpa(seuils));
        }
    }
}
