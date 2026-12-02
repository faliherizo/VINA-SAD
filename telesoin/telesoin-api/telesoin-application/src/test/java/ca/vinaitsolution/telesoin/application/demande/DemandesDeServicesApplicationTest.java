package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.demande.PartenairesDestinataires;
import ca.vinaitsolution.telesoin.domain.demande.PlansIssusDesDemandes;
import java.util.HashMap;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.demande.GererLesListesDAttente.VueInscription;
import ca.vinaitsolution.telesoin.application.demande.OrienterLesDemandes.VueOrientation;
import ca.vinaitsolution.telesoin.application.demande.ConsulterLesDemandes.FiltreDeLaFile;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueDemande;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueDetail;
import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DemandesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.domain.cyclevie.CycleDeVieInvalide;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.demande.CycleDeVieDesDemandes;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critères 2.1 à 2.5 du Devis, par leurs cas d'utilisation (ADR-0029). */
@DisplayName("Demandes de services, orientations et listes d'attente (critères 2.1 à 2.5)")
class DemandesDeServicesApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-03-10T15:00:00Z");
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT,
            ZoneOffset.UTC);
    private static final IdentifiantEquipe NORD = new IdentifiantEquipe(new UUID(7, 1));
    private static final IdentifiantEquipe SUD = new IdentifiantEquipe(new UUID(7, 2));
    private static final IdentifiantEquipe DISSOUTE = new IdentifiantEquipe(new UUID(7, 3));
    private static final List<String> TOUTES = List.of(AccesAuxDemandes.CONSULTER, AccesAuxDemandes.RECEVOIR,
            AccesAuxDemandes.TRAITER, AccesAuxDemandes.ORIENTER, AccesAuxDemandes.CONSULTER_LES_LISTES,
            AccesAuxDemandes.GERER_LES_LISTES);

    private DemandesEnMemoire.Demandes demandes;
    private DemandesEnMemoire.Orientations orientations;
    /** Le répertoire des partenaires vu par l'orientation (ADR-0047), tenu par l'essai. */
    private final Map<UUID, PartenairesDestinataires.PartenaireDestinataire> repertoire = new HashMap<>();
    private final PartenairesDestinataires partenaires = (contexte, id) -> Optional.ofNullable(repertoire.get(id));
    private ConsentementsParFinalite consentementsEnVigueur = ConsentementsParFinaliteDEssai.toutAdmis();
    private final ConsentementsParFinalite consentements = (etablissement, usager, traitement) ->
            consentementsEnVigueur.verifier(etablissement, usager, traitement);
    private DemandesEnMemoire.Listes listes;
    private ReferentielsDEssai referentiels;
    private SocleOrganisationnelEnMemoire.Rattachements rattachements;
    private GererLesDemandes gerer;
    private ConsulterLesDemandes consulter;
    private OrienterLesDemandes orienter;
    private GererLesListesDAttente attente;
    private ConstaterLaPremiereIntervention constater;
    private IdentifiantUsager louise;
    private CyclesDeVieDEssai depotDesCycles;
    private SourcesDesDemandes sources;

    @BeforeEach
    void preparer() {
        demandes = new DemandesEnMemoire.Demandes();
        orientations = new DemandesEnMemoire.Orientations();
        listes = new DemandesEnMemoire.Listes();
        referentiels = new ReferentielsDEssai();
        rattachements = new SocleOrganisationnelEnMemoire.Rattachements();
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(NORD, ICI, "CLSC-NORD", "Soutien à domicile Nord",
                Set.of("inf.gagnon", "inf.roy")));
        organisation.enregistrerEquipe(Equipe.constituer(SUD, ICI, "CLSC-SUD", "Soutien à domicile Sud",
                Set.of("inf.cote")));
        Equipe dissoute = Equipe.constituer(DISSOUTE, ICI, "CLSC-SUD", "Ancienne équipe", Set.of("inf.cote"));
        dissoute.desactiver();
        organisation.enregistrerEquipe(dissoute);
        organisation.enregistrerTerritoire(new Territoire("GASPE", ICI, "RLS de La Côte-de-Gaspé"));
        organisation.enregistrerTerritoire(new Territoire("ROCHER", ICI, "RLS du Rocher-Percé").desactive());
        CatalogueDesModules modules = CatalogueDesModules.constituer(List.of(
                DescripteurDeModule.declarer("demandes", "1", Set.of(), Set.of("demande"), false)
                        .avecPermissions("demandes.traiter")));
        depotDesCycles = new CyclesDeVieDEssai();
        CyclesDeVie cycles = new CyclesDeVie(List.of(CycleDeVieDesDemandes.DECLARATION), depotDesCycles,
                modules, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        AtomicLong compteur = new AtomicLong();
        sources = new SourcesDesDemandes(demandes, usagers, organisation,
                referentiels.consultation(), cycles, CALENDRIER, () -> new UUID(0xD, compteur.incrementAndGet()));
        gerer = new GererLesDemandes(sources, rattachements);
        consulter = new ConsulterLesDemandes(sources);
        orienter = new OrienterLesDemandes(sources, orientations, partenaires, consentements);
        attente = new GererLesListesDAttente(sources, listes);
        constater = new ConstaterLaPremiereIntervention(sources);
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"), "Tremblay",
                "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE, MAINTENANT,
                "agent");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
    }

    /**
     * Un rôle de départ aux permissions résolues comme ses modèles (ConfigurationRoles) : la
     * permission d'une transition du cycle se lit sur les permissions, jamais sur le rôle.
     */
    private static ContexteAutorisation en(Role role) {
        List<String> permissions = switch (role) {
            case ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE -> TOUTES;
            case ROLE_TS_INSCRIPTION -> List.of(AccesAuxDemandes.CONSULTER, AccesAuxDemandes.RECEVOIR,
                    AccesAuxDemandes.CONSULTER_LES_LISTES);
            default -> List.of();
        };
        return new ContexteAutorisation("inf.gagnon", ICI, Set.of(), Set.of(role), Set.copyOf(permissions));
    }

    /** Un rôle personnalisé limité à ses équipes : l'infirmière Côté, de l'équipe Sud. */
    private static ContexteAutorisation coteEnEquipe() {
        return new ContexteAutorisation("inf.cote", ICI, Set.of(), Set.of(), Set.copyOf(TOUTES))
                .avecPortee(Set.copyOf(TOUTES));
    }

    private UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    private GererLesDemandes.CommandeReception commande(String priorite, Instant echeance, String manquants,
                                                        IdentifiantEquipe equipe) {
        return new GererLesDemandes.CommandeReception(louise.valeur(),
                valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"),
                valeur(ReferentielsDeLOrganisation.PROGRAMME, "SAPA"), null,
                valeur(ReferentielsDesDemandes.PROVENANCE, "CENTRE_HOSPITALIER"),
                valeur(ReferentielsDesDemandes.PRIORITE, priorite), echeance, "Soins de plaie après chirurgie", manquants,
                equipe.valeur(), MAINTENANT.minus(Duration.ofDays(1)));
    }

    private VueDemande recue(String priorite) {
        return gerer.recevoir(en(Role.ROLE_TS_INSCRIPTION), commande(priorite, null, null, NORD));
    }

    @Nested
    @DisplayName("Réception")
    class Reception {

        @Test
        @DisplayName("reçoit une demande rattachée à l'usager, au service, au programme, à la provenance et à l'équipe")
        void recoit() {
            rattachements.enregistrer(new RattachementDeLUsager(louise, ICI, Optional.of("GASPE"), Set.of()));

            VueDemande vue = gerer.recevoir(en(Role.ROLE_TS_INSCRIPTION), commande("URGENTE",
                    MAINTENANT.plus(Duration.ofDays(2)), "Ordonnance", NORD));

            assertThat(vue.nomUsager()).isEqualTo("Tremblay, Louise");
            assertThat(vue.service().code()).isEqualTo("SOINS_INFIRMIERS");
            assertThat(vue.programme().code()).isEqualTo("SAPA");
            assertThat(vue.territoire()).as("repris du rattachement de l'usager").isEqualTo("GASPE");
            assertThat(vue.provenance().code()).isEqualTo("CENTRE_HOSPITALIER");
            assertThat(vue.urgente()).isTrue();
            assertThat(vue.equipe().libelle()).isEqualTo("Soutien à domicile Nord");
            assertThat(vue.libelleEtat()).isEqualTo("Reçue");
            assertThat(vue.nature()).isEqualTo("NOUVELLE");
            assertThat(vue.elementsManquants()).isEqualTo("Ordonnance");
            assertThat(vue.transitions()).as("l'inscription reçoit, elle ne traite pas").isEmpty();
            assertThat(vue.recueA()).isEqualTo(MAINTENANT.minus(Duration.ofDays(1)));
        }

        @Test
        @DisplayName("un territoire saisi doit exister et être actif; sans saisie ni rattachement, il reste vide")
        void territoire() {
            GererLesDemandes.CommandeReception base = commande("REGULIERE", null, null, NORD);
            VueDemande sansTerritoire = gerer.recevoir(en(Role.ROLE_TS_INTERVENANT), base);
            assertThat(sansTerritoire.territoire()).isNull();
            assertThat(sansTerritoire.transitions()).extracting(VuesDesDemandes.VueTransition::code)
                    .contains("PRENDRE_EN_CHARGE", "REFUSER", "ANNULER");

            assertThat(gerer.recevoir(en(Role.ROLE_TS_INTERVENANT), avecTerritoire(base, " gaspe ")).territoire())
                    .isEqualTo("GASPE");
            assertThatThrownBy(() -> gerer.recevoir(en(Role.ROLE_TS_INTERVENANT), avecTerritoire(base, "INCONNU")))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.recevoir(en(Role.ROLE_TS_INTERVENANT), avecTerritoire(base, "ROCHER")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivé");
        }

        private GererLesDemandes.CommandeReception avecTerritoire(GererLesDemandes.CommandeReception c, String t) {
            return new GererLesDemandes.CommandeReception(c.usager(), c.service(), null, t, c.provenance(), c.priorite(),
                    null, c.objet(), null, c.equipe(), null);
        }

        @Test
        @DisplayName("refuse un usager absent ou inconnu, une équipe absente, inconnue ou dissoute, hors de sa portée")
        void refus() {
            GererLesDemandes.CommandeReception c = commande("REGULIERE", null, null, NORD);
            assertThatThrownBy(() -> gerer.recevoir(en(Role.ROLE_TS_INSCRIPTION), new GererLesDemandes.CommandeReception(
                    null, c.service(), null, null, c.provenance(), c.priorite(), null, "o", null, c.equipe(), null)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gerer.recevoir(en(Role.ROLE_TS_INSCRIPTION), new GererLesDemandes.CommandeReception(
                    UUID.randomUUID(), c.service(), null, null, c.provenance(), c.priorite(), null, "o", null,
                    c.equipe(), null))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.recevoir(en(Role.ROLE_TS_INSCRIPTION), new GererLesDemandes.CommandeReception(
                    c.usager(), c.service(), null, null, c.provenance(), c.priorite(), null, "o", null, null, null)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gerer.recevoir(en(Role.ROLE_TS_INSCRIPTION), new GererLesDemandes.CommandeReception(
                    c.usager(), c.service(), null, null, c.provenance(), c.priorite(), null, "o", null,
                    UUID.randomUUID(), null))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.recevoir(en(Role.ROLE_TS_INSCRIPTION), commande("REGULIERE", null, null,
                    DISSOUTE))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivée");
            assertThatThrownBy(() -> gerer.recevoir(coteEnEquipe(), c)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.recevoir(en(Role.ROLE_TS_PARC), c)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Traitement (critère 2.2)")
    class Traitement {

        @Test
        @DisplayName("prend en charge, assigne, réassigne, priorise, reporte, complète, suspend, ferme et rouvre")
        void parcours() {
            String id = recue("REGULIERE").identifiant();
            ContexteAutorisation intervenante = en(Role.ROLE_TS_INTERVENANT);

            gerer.assigner(intervenante, id, "inf.roy", null);
            gerer.assigner(intervenante, id, "inf.gagnon", "Retour de congé");
            gerer.prioriser(intervenante, id, valeur(ReferentielsDesDemandes.PRIORITE, "URGENTE"), "Plaie infectée");
            gerer.reporter(intervenante, id, MAINTENANT.plus(Duration.ofDays(1)), "Délai du programme");
            gerer.completer(intervenante, id, "Ordonnance");
            gerer.completer(intervenante, id, null);
            gerer.transiter(intervenante, id, "PRENDRE_EN_CHARGE", null);
            gerer.declarerPremiereIntervention(intervenante, id, MAINTENANT.minus(Duration.ofHours(2)));
            gerer.transiter(intervenante, id, "SUSPENDRE", "Hospitalisation");
            gerer.transiter(intervenante, id, "FERMER", "Retour en centre hospitalier");
            VueDemande rouverte = gerer.transiter(intervenante, id, "ROUVRIR", "Retour à domicile");

            assertThat(rouverte.libelleEtat()).isEqualTo("Prise en charge");
            assertThat(rouverte.intervenant()).isEqualTo("inf.gagnon");
            assertThat(rouverte.priorite().code()).isEqualTo("URGENTE");

            VueDetail detail = consulter.consulter(en(Role.ROLE_TS_PILOTAGE), id);
            assertThat(detail.historique()).extracting(VuesDesDemandes.VueEvenement::nature).containsExactly(
                    "RECEPTION", "ASSIGNATION", "ASSIGNATION", "PRIORISATION", "ECHEANCE", "COMPLETUDE", "COMPLETUDE",
                    "TRANSITION", "PREMIERE_INTERVENTION", "TRANSITION", "TRANSITION", "TRANSITION");
            assertThat(detail.historique().get(3).avant()).as("la priorité se lit par son libellé").isEqualTo("Régulière");
            assertThat(detail.historique().get(3).apres()).isEqualTo("Urgente");
            assertThat(detail.historique().get(7).libelleTransition()).isEqualTo("Prendre en charge");
            assertThat(detail.historique().get(9).motif()).isEqualTo("Hospitalisation");
            assertThat(detail.jalons().minutesAvantAssignation()).isEqualTo(24 * 60);
            assertThat(detail.jalons().minutesAvantPremiereIntervention()).isEqualTo(22 * 60);
            assertThat(detail.jalons().minutesAvantPriseEnCharge()).isEqualTo(24 * 60);
        }

        @Test
        @DisplayName("une transition réservée à une permission absente est refusée; une transition inconnue aussi")
        void permissionDeLaTransition() {
            // Version 2 publiée par l'établissement : la prise en charge est réservée au pilotage.
            depotDesCycles.publier(ICI, DefinitionDeCycleDeVie.publier(CycleDeVieDesDemandes.DECLARATION,
                    new DefinitionDeCycleDeVie.Contenu("RECUE", List.of(new EtatDuCycle("RECUE", "Reçue", "NOUVELLE"),
                            new EtatDuCycle("EN_COURS", "En cours", "EN_COURS"),
                            new EtatDuCycle("ANNULEE", "Annulée", "ANNULEE")),
                            List.of(new TransitionDuCycle("PRENDRE", "Prendre", "RECUE", "EN_COURS",
                                            "demandes.cycle.pilotage", false),
                                    new TransitionDuCycle("ANNULER", "Annuler", "EN_COURS", "ANNULEE",
                                            AccesAuxDemandes.TRAITER, true))),
                    new DefinitionDeCycleDeVie.Publication(2, "admin", MAINTENANT, permission -> true)));
            String id = recue("REGULIERE").identifiant();
            ContexteAutorisation sansTransition = new ContexteAutorisation("inf.gagnon", ICI, Set.of(), Set.of(),
                    Set.copyOf(TOUTES));
            assertThatThrownBy(() -> gerer.transiter(sansTransition, id, "PRENDRE", null))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("demandes.cycle.pilotage");
            assertThatThrownBy(() -> gerer.transiter(en(Role.ROLE_TS_PILOTAGE), id, "VOLER", null))
                    .isInstanceOf(CycleDeVieInvalide.class);
        }

        @Test
        @DisplayName("on n'assigne qu'un membre de l'équipe qui porte la demande; vide, on la rend à l'équipe")
        void assignationAuxMembres() {
            String id = recue("REGULIERE").identifiant();
            assertThatThrownBy(() -> gerer.assigner(en(Role.ROLE_TS_INTERVENANT), id, "inf.cote", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pas membre");
            gerer.assigner(en(Role.ROLE_TS_INTERVENANT), id, "inf.roy", null);
            assertThat(gerer.assigner(en(Role.ROLE_TS_INTERVENANT), id, " ", "Retour à l'équipe").intervenant()).isNull();
        }

        @Test
        @DisplayName("une demande hors de la portée, d'un autre établissement ou mal nommée est introuvable")
        void portee() {
            String id = recue("REGULIERE").identifiant();
            assertThatThrownBy(() -> gerer.completer(coteEnEquipe(), id, "x")).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.consulter(coteEnEquipe(), id)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.consulter(new ContexteAutorisation("a", VOISIN, Set.of(),
                    Set.of(Role.ROLE_TS_PILOTAGE)), id)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.consulter(en(Role.ROLE_TS_PILOTAGE), "pas-un-uuid"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.consulter(en(Role.ROLE_TS_PILOTAGE), null))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.completer(en(Role.ROLE_TS_INSCRIPTION), id, "x"))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("File de travail (critère 2.1)")
    class File {

        @Test
        @DisplayName("filtre par catégorie et par service, compte chaque catégorie, dans la portée de la personne")
        void file() {
            recue("URGENTE");
            String regulier = recue("REGULIERE").identifiant();
            gerer.recevoir(en(Role.ROLE_TS_PILOTAGE), commande("REGULIERE", MAINTENANT.minus(Duration.ofHours(1)),
                    "Rapport", SUD));
            gerer.assigner(en(Role.ROLE_TS_INTERVENANT), regulier, "inf.roy", null);
            ContexteAutorisation pilote = en(Role.ROLE_TS_PILOTAGE);

            assertThat(consulter.file(pilote, new FiltreDeLaFile(null, null, null), Pagination.premiere()).total()).isEqualTo(3);
            assertThat(consulter.file(pilote, new FiltreDeLaFile("URGENTES", null, null), Pagination.premiere()).total()).isOne();
            assertThat(consulter.file(pilote, new FiltreDeLaFile("ASSIGNEES", null, null), Pagination.premiere()).elements())
                    .extracting(VueDemande::intervenant).containsExactly("inf.roy");
            assertThat(consulter.file(pilote, new FiltreDeLaFile(" ECHUES ", null, null), Pagination.premiere()).elements().getFirst().echue())
                    .isTrue();
            assertThat(consulter.file(pilote, new FiltreDeLaFile("", valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "AIDE_A_DOMICILE"), null),
                    Pagination.premiere()).total()).isZero();
            assertThat(consulter.compteurs(pilote)).containsEntry("OUVERTES", 3L).containsEntry("NOUVELLES", 3L)
                    .containsEntry("URGENTES", 1L).containsEntry("INCOMPLETES", 1L).containsEntry("ASSIGNEES", 1L)
                    .containsEntry("EN_ATTENTE", 0L).containsEntry("ECHUES", 1L);
            assertThat(consulter.file(coteEnEquipe(), new FiltreDeLaFile(null, null, null), Pagination.premiere()).elements())
                    .as("l'équipe Sud ne voit que la sienne").extracting(d -> d.equipe().libelle())
                    .containsExactly("Soutien à domicile Sud");
            assertThat(consulter.compteurs(coteEnEquipe())).containsEntry("OUVERTES", 1L);
            assertThatThrownBy(() -> consulter.file(pilote, new FiltreDeLaFile("PERDUES", null, null), Pagination.premiere()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("PERDUES");
            assertThatThrownBy(() -> consulter.compteurs(en(Role.ROLE_TS_PARC))).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("US-574 (Q-E02-1) : filtre par territoire de l'établissement, désactivé compris; un code inconnu est refusé")
        void territoire() {
            rattachements.enregistrer(new RattachementDeLUsager(louise, ICI, Optional.of("GASPE"), Set.of()));
            recue("URGENTE");
            rattachements.enregistrer(new RattachementDeLUsager(louise, ICI, Optional.empty(), Set.of()));
            recue("REGULIERE");
            ContexteAutorisation pilote = en(Role.ROLE_TS_PILOTAGE);

            assertThat(consulter.file(pilote, new FiltreDeLaFile(null, null, " gaspe "), Pagination.premiere())
                    .elements()).extracting(VueDemande::territoire).containsExactly("GASPE");
            assertThat(consulter.file(pilote, new FiltreDeLaFile(null, null, "ROCHER"), Pagination.premiere()).total())
                    .as("un territoire désactivé reste un filtre permis").isZero();
            assertThat(consulter.file(pilote, new FiltreDeLaFile(null, null, "  "), Pagination.premiere()).total())
                    .as("vide : tous les territoires").isEqualTo(2);
            assertThatThrownBy(() -> consulter.file(pilote, new FiltreDeLaFile(null, null, "LUNE"), Pagination.premiere()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("LUNE")
                    .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif().orElseThrow().cle())
                            .isEqualTo("refus.application.demande.territoire-de-la-file-inconnu"));
        }
    }

    @Nested
    @DisplayName("Orientation (critère 2.4)")
    class Orientation {

        @Test
        @DisplayName("oriente vers une autre équipe, qui commente puis accepte : la demande lui est confiée")
        void accepter() {
            String demande = recue("REGULIERE").identifiant();
            gerer.assigner(en(Role.ROLE_TS_INTERVENANT), demande, "inf.roy", null);
            VueOrientation proposee = orienter.orienter(en(Role.ROLE_TS_INTERVENANT), demande, SUD.valeur(),
                    "Réside dans le secteur Sud");
            assertThat(proposee.libelleStatut()).isEqualTo("Proposée");
            assertThat(proposee.peutRepondre()).isTrue();
            assertThatThrownBy(() -> orienter.orienter(en(Role.ROLE_TS_INTERVENANT), demande, SUD.valeur(), "Encore"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("attend déjà");

            assertThat(orienter.aRepondre(coteEnEquipe())).extracting(VueOrientation::identifiant)
                    .containsExactly(proposee.identifiant());
            VueOrientation commentee = orienter.commenter(coteEnEquipe(), proposee.identifiant(), "Visite possible jeudi");
            assertThat(commentee.commentaires()).extracting(OrienterLesDemandes.VueCommentaire::texte)
                    .containsExactly("Visite possible jeudi");
            assertThat(commentee.peutRetirer()).as("Sud n'est pas l'émettrice").isFalse();
            VueOrientation acceptee = orienter.repondre(coteEnEquipe(), proposee.identifiant(), "ACCEPTEE", null);

            assertThat(acceptee.statut()).isEqualTo("ACCEPTEE");
            assertThat(acceptee.reponduePar()).isEqualTo("inf.cote");
            VueDetail detail = consulter.consulter(coteEnEquipe(), demande);
            assertThat(detail.demande().equipe().libelle()).isEqualTo("Soutien à domicile Sud");
            assertThat(detail.demande().intervenant()).isNull();
            assertThat(detail.historique().getLast().nature()).isEqualTo("ORIENTATION");
            assertThat(detail.historique().getLast().avant()).isEqualTo("Soutien à domicile Nord");
            assertThat(orienter.deLaDemande(en(Role.ROLE_TS_PILOTAGE), demande)).hasSize(1);
            assertThatThrownBy(() -> orienter.repondre(coteEnEquipe(), proposee.identifiant(), "REFUSEE", "Trop tard"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un refus exige un motif; le retrait revient à l'émettrice; une réponse inconnue est refusée")
        void refuserEtRetirer() {
            String demande = recue("REGULIERE").identifiant();
            VueOrientation proposee = orienter.orienter(en(Role.ROLE_TS_PILOTAGE), demande, SUD.valeur(), "Secteur");
            assertThatThrownBy(() -> orienter.repondre(coteEnEquipe(), proposee.identifiant(), "REFUSEE", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif");
            assertThatThrownBy(() -> orienter.repondre(coteEnEquipe(), proposee.identifiant(), "PEUT-ETRE", "m"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Réponse inconnue");
            assertThatThrownBy(() -> orienter.repondre(coteEnEquipe(), proposee.identifiant(), "RETIREE", "m"))
                    .isInstanceOf(AccesRefuse.class);
            VueOrientation refusee = orienter.repondre(coteEnEquipe(), proposee.identifiant(), "REFUSEE",
                    "Pas de place avant six semaines");
            assertThat(refusee.motifDeReponse()).isEqualTo("Pas de place avant six semaines");
            assertThat(consulter.consulter(en(Role.ROLE_TS_PILOTAGE), demande).demande().equipe().libelle())
                    .as("un refus laisse la demande à son équipe").isEqualTo("Soutien à domicile Nord");

            VueOrientation seconde = orienter.orienter(en(Role.ROLE_TS_PILOTAGE), demande, SUD.valeur(), "Encore");
            assertThat(orienter.repondre(en(Role.ROLE_TS_PILOTAGE), seconde.identifiant(), "RETIREE", "Erreur")
                    .statut()).isEqualTo("RETIREE");
        }

        @Test
        @DisplayName("une orientation hors des deux équipes est introuvable; une réponse concurrente n'écrit rien")
        void porteeEtConcurrence() {
            String demande = recue("REGULIERE").identifiant();
            VueOrientation proposee = orienter.orienter(en(Role.ROLE_TS_PILOTAGE), demande, SUD.valeur(), "Secteur");
            ContexteAutorisation roy = new ContexteAutorisation("inf.inconnue", ICI, Set.of(), Set.of(),
                    Set.copyOf(TOUTES)).avecPortee(Set.copyOf(TOUTES));
            assertThatThrownBy(() -> orienter.commenter(roy, proposee.identifiant(), "Bonjour"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> orienter.commenter(en(Role.ROLE_TS_PILOTAGE), UUID.randomUUID().toString(), "x"))
                    .isInstanceOf(RessourceIntrouvable.class);
            orientations.reponseConcurrente = true;
            assertThatThrownBy(() -> orienter.repondre(coteEnEquipe(), proposee.identifiant(), "ACCEPTEE", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rechargez");
            assertThat(consulter.consulter(en(Role.ROLE_TS_PILOTAGE), demande).demande().equipe().libelle())
                    .as("rien n'est confié quand la réponse n'a pas été inscrite").isEqualTo("Soutien à domicile Nord");
        }
    }

    @Test
    @DisplayName("une valeur citée qui n'existe pas dans l'établissement est introuvable; un texte reste tel quel")
    void valeursCitees() {
        ValeursDesDemandes valeurs = ValeursDesDemandes.charger(referentiels.consultation(), ICI);
        assertThatThrownBy(() -> valeurs.choix(new IdentifiantValeur(UUID.randomUUID())))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThat(valeurs.libelleDe("texte libre")).isEqualTo("texte libre");
        assertThat(valeurs.libelleDe(valeur(ReferentielsDesDemandes.PRIORITE, "URGENTE").toString())).isEqualTo("Urgente");
    }

    @Nested
    @DisplayName("Listes d'attente (critère 2.5)")
    class ListesDAttente {

        @Test
        @DisplayName("inscrit, liste par service avec le délai d'attente, change la priorité avec motif, sort")
        void parcours() {
            String demande = recue("REGULIERE").identifiant();
            UUID soins = valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS");
            VueInscription inscrite = attente.inscrire(en(Role.ROLE_TS_PILOTAGE), demande);
            assertThat(inscrite.priorite().code()).isEqualTo("REGULIERE");
            assertThat(inscrite.joursDAttente()).isZero();
            assertThatThrownBy(() -> attente.inscrire(en(Role.ROLE_TS_PILOTAGE), demande))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà inscrite");

            assertThat(attente.liste(en(Role.ROLE_TS_INSCRIPTION), soins, Pagination.premiere()).elements())
                    .extracting(VueInscription::nomUsager).containsExactly("Tremblay, Louise");
            assertThat(attente.liste(coteEnEquipe(), soins, Pagination.premiere()).total()).as("portée d'équipe").isZero();
            VueInscription urgente = attente.changerDePriorite(en(Role.ROLE_TS_INTERVENANT), inscrite.identifiant(),
                    valeur(ReferentielsDesDemandes.PRIORITE, "URGENTE"), "Proche aidant épuisé");
            assertThat(urgente.urgente()).isTrue();
            assertThat(attente.historique(en(Role.ROLE_TS_INSCRIPTION), inscrite.identifiant()))
                    .extracting(c -> c.apres().code()).containsExactly("REGULIERE", "URGENTE");
            assertThat(attente.historique(en(Role.ROLE_TS_INSCRIPTION), inscrite.identifiant()).getFirst().avant())
                    .isNull();

            VueInscription sortie = attente.sortir(en(Role.ROLE_TS_PILOTAGE), inscrite.identifiant(), "Prise en charge");
            assertThat(sortie.active()).isFalse();
            assertThat(sortie.motifDeSortie()).isEqualTo("Prise en charge");
            assertThat(attente.liste(en(Role.ROLE_TS_PILOTAGE), soins, Pagination.premiere()).total()).isZero();
            assertThat(attente.inscrire(en(Role.ROLE_TS_PILOTAGE), demande).active())
                    .as("une demande sortie de la liste peut y revenir").isTrue();
        }

        @Test
        @DisplayName("une liste exige son service; une inscription hors portée ou inconnue est introuvable")
        void refus() {
            String demande = recue("REGULIERE").identifiant();
            VueInscription inscrite = attente.inscrire(en(Role.ROLE_TS_PILOTAGE), demande);
            assertThatThrownBy(() -> attente.liste(en(Role.ROLE_TS_PILOTAGE), null, Pagination.premiere()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> attente.sortir(coteEnEquipe(), inscrite.identifiant(), "m"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> attente.historique(en(Role.ROLE_TS_PILOTAGE), UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> attente.inscrire(en(Role.ROLE_TS_INSCRIPTION), demande))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Première intervention constatée par un service rendu (critère 2.3, lot G)")
    class PremiereInterventionConstatee {

        private Optional<Instant> jalon(String demande) {
            return demandes.demande(en(Role.ROLE_TS_PILOTAGE), UUID.fromString(demande))
                    .flatMap(DemandeDeService::premiereInterventionA);
        }

        @Test
        @DisplayName("le premier service rendu pose le jalon, sans permission des demandes; le suivant n'y touche pas")
        void premierServiceRendu() {
            String demande = recue("REGULIERE").identifiant();
            Instant debut = MAINTENANT.minus(Duration.ofHours(3));
            ContexteAutorisation sansPermission = new ContexteAutorisation("inf.gagnon", ICI, Set.of(),
                    Set.of(Role.ROLE_TS_INTERVENANT), Set.of());

            constater.constater(sansPermission, UUID.fromString(demande), debut);
            assertThat(jalon(demande)).contains(debut);

            constater.constater(sansPermission, UUID.fromString(demande), debut.plusSeconds(600));
            assertThat(jalon(demande)).contains(debut);
        }

        @Test
        @DisplayName("une demande inconnue, d'un autre établissement ou hors des bornes ne change rien")
        void sansEffet() {
            String demande = recue("REGULIERE").identifiant();
            constater.constater(en(Role.ROLE_TS_PILOTAGE), UUID.randomUUID(), MAINTENANT);
            constater.constater(new ContexteAutorisation("inf.gagnon", VOISIN, Set.of(),
                    Set.of(Role.ROLE_TS_PILOTAGE), Set.copyOf(TOUTES)), UUID.fromString(demande), MAINTENANT);
            constater.constater(en(Role.ROLE_TS_PILOTAGE), UUID.fromString(demande), MAINTENANT.plusSeconds(60));
            assertThat(jalon(demande)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Orientation vers un partenaire (critère 2.4, ADR-0047)")
    class OrientationVersUnPartenaire {

        private final UUID eesad = new UUID(0xEE, 1);

        private PartenairesDestinataires.PartenaireDestinataire connu(boolean recoit, String... services) {
            Set<IdentifiantValeur> couverts = java.util.Arrays.stream(services)
                    .map(code -> new IdentifiantValeur(valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, code)))
                    .collect(java.util.stream.Collectors.toSet());
            PartenairesDestinataires.PartenaireDestinataire partenaire =
                    new PartenairesDestinataires.PartenaireDestinataire(eesad, "EÉSAD de la Côte", recoit, couverts);
            repertoire.put(eesad, partenaire);
            return partenaire;
        }

        @Test
        @DisplayName("oriente vers un partenaire qui couvre le service : seule l'émettrice peut la retirer")
        void orienter() {
            connu(true, "SOINS_INFIRMIERS");
            String demande = recue("REGULIERE").identifiant();

            VueOrientation proposee = orienter.orienterVersUnPartenaire(en(Role.ROLE_TS_INTERVENANT), demande, eesad,
                    "Aide au bain");

            assertThat(proposee.typeDeDestinataire()).isEqualTo("PARTENAIRE");
            assertThat(proposee.destinataire()).isNull();
            assertThat(proposee.partenaire().nom()).isEqualTo("EÉSAD de la Côte");
            assertThat(proposee.peutRepondre()).isFalse();
            assertThat(proposee.peutRetirer()).isTrue();
            assertThat(orienter.aRepondre(en(Role.ROLE_TS_PILOTAGE))).isEmpty();
            assertThatThrownBy(() -> orienter.repondre(en(Role.ROLE_TS_PILOTAGE), proposee.identifiant(), "ACCEPTEE",
                    null)).isInstanceOf(AccesRefuse.class).hasMessageContaining("Seul le partenaire");
            assertThatThrownBy(() -> orienter.deLaDemande(coteEnEquipe(), demande))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> orienter.commenter(coteEnEquipe(), proposee.identifiant(), "x"))
                    .isInstanceOf(RessourceIntrouvable.class);
            VueOrientation retiree = orienter.repondre(en(Role.ROLE_TS_INTERVENANT), proposee.identifiant(), "RETIREE",
                    "L'usager a déménagé");
            assertThat(retiree.statut()).isEqualTo("RETIREE");
            repertoire.clear();
            assertThat(orienter.deLaDemande(en(Role.ROLE_TS_PILOTAGE), demande).getFirst().partenaire().nom())
                    .isEqualTo("Partenaire retiré du répertoire");
        }

        @Test
        @DisplayName("refuse un partenaire absent, qui ne reçoit pas, ou qu'aucune entente ne lie au service")
        void refus() {
            String demande = recue("REGULIERE").identifiant();
            assertThatThrownBy(() -> orienter.orienterVersUnPartenaire(en(Role.ROLE_TS_INTERVENANT), demande, null, "m"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Choisissez le partenaire");
            assertThatThrownBy(() -> orienter.orienterVersUnPartenaire(en(Role.ROLE_TS_INTERVENANT), demande, eesad, "m"))
                    .isInstanceOf(RessourceIntrouvable.class);
            connu(false, "SOINS_INFIRMIERS");
            assertThatThrownBy(() -> orienter.orienterVersUnPartenaire(en(Role.ROLE_TS_INTERVENANT), demande, eesad, "m"))
                    .hasMessageContaining("ne reçoit pas d'orientation");
            connu(true, "AIDE_A_DOMICILE");
            assertThatThrownBy(() -> orienter.orienterVersUnPartenaire(en(Role.ROLE_TS_INTERVENANT), demande, eesad, "m"))
                    .hasMessageContaining("Aucune entente en vigueur");
            assertThatThrownBy(() -> orienter.orienterVersUnPartenaire(en(Role.ROLE_TS_INSCRIPTION), demande, eesad, "m"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("refuse l'orientation si l'usager n'admet pas le partage avec les partenaires")
        void consentement() {
            connu(true, "SOINS_INFIRMIERS");
            String demande = recue("REGULIERE").identifiant();
            consentementsEnVigueur = ConsentementsParFinaliteDEssai.refuse(
                    ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement.PARTENAIRES, louise);

            assertThatThrownBy(() -> orienter.orienterVersUnPartenaire(en(Role.ROLE_TS_INTERVENANT), demande, eesad,
                    "m")).isInstanceOf(ca.vinaitsolution.telesoin.domain.consentement.ConsentementManquant.class);
        }
    }
    @Nested
    @DisplayName("Lien avec les plans d'intervention (critère 4.2, ADR-0124)")
    class LienAvecLesPlans {

        private DemandesPourLesPlans pourLesPlans;

        @BeforeEach
        void brancher() {
            pourLesPlans = new DemandesPourLesPlans(sources);
        }

        @Test
        @DisplayName("les demandes de l'usager se nomment par le service et l'objet, avec leur état et leur réception")
        void demandesDeLUsager() {
            VueDemande recue = recue("URGENTE");

            assertThat(pourLesPlans.deLUsager(en(Role.ROLE_TS_INTERVENANT), louise)).singleElement()
                    .satisfies(demande -> {
                        assertThat(demande.identifiant()).hasToString(recue.identifiant());
                        assertThat(demande.usager()).isEqualTo(louise);
                        assertThat(demande.libelle()).isEqualTo("Soins infirmiers — Soins de plaie après chirurgie");
                        assertThat(demande.etat()).isEqualTo("Reçue");
                        assertThat(demande.recueA()).isEqualTo(MAINTENANT.minus(Duration.ofDays(1)));
                    });
            assertThat(pourLesPlans.lisible(en(Role.ROLE_TS_INTERVENANT), UUID.fromString(recue.identifiant())))
                    .hasValueSatisfying(demande -> assertThat(demande.etat()).isEqualTo("Reçue"));
        }

        @Test
        @DisplayName("une demande hors de la portée d'équipe de la personne n'existe pas pour les plans")
        void horsDeLaPortee() {
            UUID nord = UUID.fromString(recue("URGENTE").identifiant());

            assertThat(pourLesPlans.deLUsager(coteEnEquipe(), louise)).isEmpty();
            assertThat(pourLesPlans.lisible(coteEnEquipe(), nord)).isEmpty();
        }

        @Test
        @DisplayName("sans la permission de consulter les demandes, aucune ne se montre")
        void sansPermission() {
            UUID nord = UUID.fromString(recue("URGENTE").identifiant());
            ContexteAutorisation sansDroit = new ContexteAutorisation("inf.gagnon", ICI, Set.of(), Set.of(),
                    Set.of());

            assertThat(pourLesPlans.deLUsager(sansDroit, louise)).isEmpty();
            assertThat(pourLesPlans.lisible(sansDroit, nord)).isEmpty();
        }

        @Test
        @DisplayName("une demande inconnue, ou d'un autre établissement, n'existe pas pour les plans")
        void inconnueOuAilleurs() {
            UUID nord = UUID.fromString(recue("URGENTE").identifiant());
            ContexteAutorisation voisin = new ContexteAutorisation("inf.gagnon", VOISIN, Set.of(),
                    Set.of(Role.ROLE_TS_INTERVENANT), Set.copyOf(TOUTES));

            assertThat(pourLesPlans.lisible(en(Role.ROLE_TS_INTERVENANT), new UUID(0xF, 0xF))).isEmpty();
            assertThat(pourLesPlans.lisible(voisin, nord)).isEmpty();
            assertThat(pourLesPlans.deLUsager(voisin, louise)).isEmpty();
        }

        @Test
        @DisplayName("l'objet tient sur une ligne : espaces réduits, abrégé au-delà de 80 caractères")
        void objetAbrege() {
            assertThat(DemandesPourLesPlans.abrege("  Soins\n de   plaie  ")).isEqualTo("Soins de plaie");
            String long80 = "x".repeat(DemandesPourLesPlans.OBJET_AFFICHE);
            assertThat(DemandesPourLesPlans.abrege(long80)).isEqualTo(long80);
            assertThat(DemandesPourLesPlans.abrege(long80 + "y")).hasSize(DemandesPourLesPlans.OBJET_AFFICHE)
                    .endsWith("…");
        }

        @Test
        @DisplayName("une demande se lit avec les plans qui en découlent; sans port des plans, avec aucun")
        void plansIssus() {
            String identifiant = recue("URGENTE").identifiant();
            UUID plan = new UUID(0xA, 1);
            PlansIssusDesDemandes plans = (contexte, usager, demande) -> demande.toString().equals(identifiant)
                    ? List.of(new PlansIssusDesDemandes.PlanIssu(plan, usager, "Plan d'intervention (PI)", "PI de Louise"))
                    : List.of();

            VueDetail detail = new ConsulterLesDemandes(sources, plans).consulter(en(Role.ROLE_TS_INTERVENANT),
                    identifiant);

            assertThat(detail.plans()).singleElement().satisfies(issu -> {
                assertThat(issu.identifiant()).isEqualTo(plan.toString());
                assertThat(issu.usager()).isEqualTo(louise.toString());
                assertThat(issu.type()).isEqualTo("Plan d'intervention (PI)");
                assertThat(issu.titre()).isEqualTo("PI de Louise");
            });
            assertThat(consulter.consulter(en(Role.ROLE_TS_INTERVENANT), identifiant).plans()).isEmpty();
        }
    }
}
