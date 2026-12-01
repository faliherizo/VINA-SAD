package ca.vinaitsolution.telesoin.application.partenaire;

import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.AUJOURDHUI;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.ICI;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.JULIE;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.MAINTENANT;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.NORD;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.VOISIN;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.administration;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.coteEnEquipe;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.duPartenaire;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.intervenante;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.pilote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus;
import ca.vinaitsolution.telesoin.application.antivirus.FichierRefuseParLAntivirus;
import ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai;
import ca.vinaitsolution.telesoin.application.partenaire.CommandesDuRepertoire.CommandeEntente;
import ca.vinaitsolution.telesoin.application.partenaire.CommandesDuRepertoire.CommandeFiche;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueAvis;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueDetailDuPartenaire;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueMandat;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VuePortail;
import ca.vinaitsolution.telesoin.domain.antivirus.RegleDesFichiersNonAnalyses;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementManquant;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.PartenairesDestinataires.PartenaireDestinataire;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critères 2.4 et 8.1 à 8.6 du Devis, par les cas d'utilisation des partenaires (ADR-0047). */
@DisplayName("Partenaires, portail, mandats et échanges (critères 2.4, 8.1 à 8.6)")
class PartenairesApplicationTest {

    private MondeDesPartenaires monde;

    @BeforeEach
    void preparer() {
        monde = new MondeDesPartenaires();
    }

    private VuePortail accepter(OrientationDeDemande orientation) {
        return monde.portail.repondre(duPartenaire(JULIE), orientation.identifiant().toString(), "ACCEPTEE", null);
    }

    /** Un partenaire EÉSAD, son entente, Julie rattachée, et un mandat accepté sur la demande de Louise. */
    private Mandat mandatDeLouise() {
        UUID eesad = monde.partenaireAvecEntente("EÉSAD de la Côte", "EESAD");
        monde.rattacher(eesad, JULIE);
        accepter(monde.orienter(monde.demande(monde.louise, MAINTENANT.plus(Duration.ofDays(3))), eesad));
        return monde.mandats.duPartenaire(pilote(), eesad).getFirst();
    }

    @Nested
    @DisplayName("Répertoire (8.1, 8.3)")
    class Repertoire {

        @Test
        @DisplayName("le pilotage inscrit un partenaire : fiche complète, version 1, lisible par l'intervenante")
        void inscrire() {
            VueDetailDuPartenaire detail = monde.repertoire.inscrire(pilote(),
                    monde.fiche("EÉSAD de la Côte", "EESAD", null, null));

            assertThat(detail.partenaire().fiche().nom()).isEqualTo("EÉSAD de la Côte");
            assertThat(detail.partenaire().fiche().type().libelle()).contains("EÉSAD");
            assertThat(detail.partenaire().fiche().territoires()).extracting(VuesDesPartenaires.VueChoix::libelle)
                    .containsExactly("RLS de La Côte-de-Gaspé");
            assertThat(detail.partenaire().fiche().services()).hasSize(2);
            assertThat(detail.partenaire().fiche().responsables().getFirst().nom()).isEqualTo("Julie Cyr");
            assertThat(detail.partenaire().fiche().statut()).isEqualTo("ACTIF");
            assertThat(detail.partenaire().recoitDesOrientations()).isTrue();
            assertThat(detail.partenaire().servicesCouverts()).isEmpty();
            assertThat(detail.versions()).extracting(VuesDesPartenaires.VueVersion::numero).containsExactly(1);
            assertThat(monde.repertoire.lister(intervenante())).hasSize(1);
            assertThat(monde.repertoire.consulter(intervenante(), detail.partenaire().identifiant()).ententes())
                    .isEmpty();
        }

        @Test
        @DisplayName("le répertoire se lit par nom; l'intervenante ne l'écrit pas")
        void droits() {
            monde.repertoire.inscrire(pilote(), monde.fiche("Zénith", "RPA", null, null));
            monde.repertoire.inscrire(administration(), monde.fiche("Alpha", "EESAD", null, null));

            assertThat(monde.repertoire.lister(pilote())).extracting(p -> p.fiche().nom())
                    .containsExactly("Alpha", "Zénith");
            assertThatThrownBy(() -> monde.repertoire.inscrire(intervenante(), monde.fiche("X", "EESAD", null, null)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.repertoire.lister(duPartenaire(JULIE))).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("chaque valeur saisie est vérifiée : fiche, territoires, statut")
        void validation() {
            CommandeFiche base = monde.fiche("N", "EESAD", null, null);
            assertThatThrownBy(() -> monde.repertoire.inscrire(pilote(), null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Remplissez la fiche du partenaire.");
            assertThatThrownBy(() -> monde.repertoire.inscrire(pilote(), avecTerritoires(base, List.of("NULLE_PART"))))
                    .hasMessage("Territoire inconnu : « NULLE_PART ».");
            assertThatThrownBy(() -> monde.repertoire.inscrire(pilote(), avecTerritoires(base, List.of("ROCHER"))))
                    .hasMessageContaining("est désactivé");
            assertThatThrownBy(() -> monde.repertoire.inscrire(pilote(), avecTerritoires(base, null)))
                    .hasMessageContaining("au moins un territoire");
            assertThatThrownBy(() -> monde.repertoire.inscrire(pilote(), monde.fiche("N", "EESAD", "FERME", null)))
                    .hasMessageContaining("Statut inconnu");
            CommandeFiche sansServicesNiResponsables = new CommandeFiche("N", base.type(), null, "1", null,
                    List.of("GASPE"), null, null, null, " ", null);
            assertThatThrownBy(() -> monde.repertoire.inscrire(pilote(), sansServicesNiResponsables))
                    .hasMessageContaining("au moins un service");
        }

        private CommandeFiche avecTerritoires(CommandeFiche fiche, List<String> territoires) {
            return new CommandeFiche(fiche.nom(), fiche.type(), fiche.adresse(), fiche.telephone(), fiche.courriel(),
                    territoires, fiche.services(), fiche.capacite(), fiche.responsables(), fiche.statut(), fiche.motif());
        }

        @Test
        @DisplayName("suspendre, c'est une version de plus; le partenaire suspendu ne reçoit plus d'orientation")
        void suspendre() {
            String id = monde.repertoire.inscrire(pilote(), monde.fiche("N", "EESAD", null, null))
                    .partenaire().identifiant();

            VueDetailDuPartenaire suspendu = monde.repertoire.modifier(pilote(), id,
                    monde.fiche("N", "EESAD", "SUSPENDU", "Entente échue"));

            assertThat(suspendu.versions()).extracting(VuesDesPartenaires.VueVersion::numero).containsExactly(2, 1);
            assertThat(suspendu.partenaire().fiche().libelleStatut()).isEqualTo("Suspendu");
            assertThat(suspendu.partenaire().recoitDesOrientations()).isFalse();
            monde.partenaires.concurrence = true;
            assertThatThrownBy(() -> monde.repertoire.modifier(pilote(), id, monde.fiche("N", "EESAD", "ACTIF", null)))
                    .hasMessageContaining("vient d'être modifiée");
        }

        @Test
        @DisplayName("un partenaire d'un autre établissement, ou mal désigné, est introuvable")
        void introuvable() {
            String id = monde.repertoire.inscrire(pilote(), monde.fiche("N", "EESAD", null, null))
                    .partenaire().identifiant();
            ContexteAutorisation ailleurs = new ContexteAutorisation("pilote", VOISIN, Set.of(),
                    Set.of(Role.ROLE_TS_PILOTAGE));

            assertThatThrownBy(() -> monde.repertoire.consulter(ailleurs, id)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.repertoire.consulter(pilote(), "pas-un-uuid"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("une entente couvre des services offerts; elle fait recevoir les orientations pour eux")
        void entente() {
            UUID partenaire = monde.partenaireAvecEntente("N", "EESAD");
            VueDetailDuPartenaire detail = monde.repertoire.consulter(pilote(), partenaire.toString());

            assertThat(detail.ententes()).hasSize(1).first().satisfies(entente -> {
                assertThat(entente.enVigueur()).isTrue();
                assertThat(entente.fin()).isEqualTo(AUJOURDHUI.plusDays(20));
            });
            assertThat(detail.partenaire().servicesCouverts()).extracting(VuesDesPartenaires.VueChoix::libelle)
                    .containsExactly("Aide à domicile");
            assertThatThrownBy(() -> monde.repertoire.inscrireUneEntente(pilote(), partenaire.toString(), null))
                    .hasMessageContaining("Décrivez l'entente");
            UUID horsOffre = monde.referentiels.ajouter(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT, "REPAS",
                    java.util.Map.of());
            assertThatThrownBy(() -> monde.repertoire.inscrireUneEntente(pilote(), partenaire.toString(),
                    new CommandeEntente("C-2", List.of(horsOffre), AUJOURDHUI, null)))
                    .hasMessageContaining("que le partenaire offre");
        }

        @Test
        @DisplayName("la capacité déclarée se compare aux mandats en cours")
        void capacite() {
            UUID partenaire = mandatDeLouise().partenaire();
            accepter(monde.orienter(monde.demande(monde.louise, null), partenaire));

            assertThat(monde.repertoire.consulter(pilote(), partenaire.toString()).partenaire())
                    .satisfies(vue -> {
                        assertThat(vue.mandatsEnCours()).isEqualTo(2);
                        assertThat(vue.capaciteAtteinte()).isTrue();
                    });
        }
    }

    @Nested
    @DisplayName("Comptes rattachés (8.2)")
    class Comptes {

        @Test
        @DisplayName("l'administration rattache un compte au rôle partenaire, puis le retire, motivé")
        void rattacherEtRetirer() {
            UUID partenaire = monde.partenaireAvecEntente("N", "EESAD");
            monde.rattacher(partenaire, JULIE);
            VueDetailDuPartenaire rattache = monde.repertoire.consulter(pilote(), partenaire.toString());
            String rattachement = rattache.comptes().getFirst().identifiant();

            VueDetailDuPartenaire retire = monde.repertoire.retirer(administration(), partenaire.toString(),
                    rattachement, "Départ de l'employée");

            assertThat(rattache.comptes().getFirst().actif()).isTrue();
            assertThat(retire.comptes().getFirst().actif()).isFalse();
            assertThat(retire.comptes().getFirst().motifDuRetrait()).isEqualTo("Départ de l'employée");
            assertThatThrownBy(() -> monde.repertoire.retirer(administration(), partenaire.toString(), rattachement, "x"))
                    .hasMessageContaining("déjà plus rattaché");
            assertThatThrownBy(() -> monde.repertoire.retirer(administration(), partenaire.toString(),
                    UUID.randomUUID().toString(), "x")).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("un compte inconnu, d'ailleurs, sans le rôle partenaire, ou déjà rattaché est refusé")
        void refus() {
            UUID partenaire = monde.partenaireAvecEntente("N", "EESAD");
            String id = partenaire.toString();
            monde.comptes.avec(MondeDesPartenaires.compte("voisin", VOISIN, Role.ROLE_TS_PARTENAIRE));
            monde.comptes.avec(MondeDesPartenaires.compte("inf.gagnon", ICI, Role.ROLE_TS_INTERVENANT));
            monde.rattacher(partenaire, JULIE);

            assertThatThrownBy(() -> monde.repertoire.rattacher(administration(), id, "inconnu"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.repertoire.rattacher(administration(), id, null))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.repertoire.rattacher(administration(), id, "voisin"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.repertoire.rattacher(administration(), id, "inf.gagnon"))
                    .hasMessageContaining("ne porte pas le rôle partenaire");
            assertThatThrownBy(() -> monde.repertoire.rattacher(administration(), id, JULIE))
                    .hasMessageContaining("déjà rattaché à un partenaire");
            assertThatThrownBy(() -> monde.repertoire.rattacher(pilote(), id, JULIE)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un retrait concurrent est signalé")
        void retraitConcurrent() {
            UUID partenaire = monde.partenaireAvecEntente("N", "EESAD");
            monde.rattacher(partenaire, JULIE);
            String rattachement = monde.repertoire.consulter(pilote(), partenaire.toString()).comptes().getFirst()
                    .identifiant();
            monde.partenaires.concurrence = true;

            assertThatThrownBy(() -> monde.repertoire.retirer(administration(), partenaire.toString(), rattachement,
                    "Départ")).hasMessageContaining("vient d'être retiré");
        }
    }

    @Nested
    @DisplayName("Portail (2.4, 8.2, 8.6)")
    class Portail {

        @Test
        @DisplayName("le partenaire voit la demande qui lui est orientée, avec ce qu'il lui faut pour décider")
        void orientationRecue() {
            UUID eesad = monde.partenaireAvecEntente("EÉSAD de la Côte", "EESAD");
            monde.rattacher(eesad, JULIE);
            OrientationDeDemande orientation = monde.orienter(monde.demande(monde.louise, MAINTENANT.plus(
                    Duration.ofDays(2))), eesad);

            VuePortail portail = monde.portail.consulter(duPartenaire(JULIE));

            assertThat(portail.partenaire().libelle()).isEqualTo("EÉSAD de la Côte");
            assertThat(portail.fonctions()).containsExactlyElementsOf(java.util.Arrays.stream(
                    ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail.values()).map(Enum::name).toList());
            assertThat(portail.naturesDeSignalement()).hasSize(2);
            assertThat(portail.orientations()).singleElement().satisfies(recue -> {
                assertThat(recue.nomUsager()).contains("Tremblay");
                assertThat(recue.service().libelle()).isEqualTo("Aide à domicile");
                assertThat(recue.objet()).isEqualTo("Aide au bain deux fois par semaine");
                assertThat(recue.statut()).isEqualTo("PROPOSEE");
                assertThat(recue.partageAdmis()).isTrue();
            });
            assertThat(portail.avis()).extracting(VueAvis::nature).containsExactly("NOUVELLE_DEMANDE", "FIN_D_ENTENTE");
            assertThat(portail.avis().getFirst().reference()).isEqualTo(orientation.identifiant());
            assertThat(portail.avis().getFirst().actionRequise()).isTrue();
        }

        @Test
        @DisplayName("sans le consentement de l'usager au partage, la demande orientée ne dit rien de lui")
        void consentementRetenu() {
            UUID eesad = monde.partenaireAvecEntente("N", "EESAD");
            monde.rattacher(eesad, JULIE);
            OrientationDeDemande orientation = monde.orienter(monde.demande(monde.marc, null), eesad);

            VuePortail portail = monde.portail.consulter(duPartenaire(JULIE));

            assertThat(portail.orientations()).singleElement().satisfies(recue -> {
                assertThat(recue.nomUsager()).startsWith("Renseignements retenus");
                assertThat(recue.objet()).isNull();
                assertThat(recue.motif()).isNull();
                assertThat(recue.partageAdmis()).isFalse();
            });
            assertThatThrownBy(() -> accepter(orientation)).isInstanceOf(ConsentementManquant.class);
            assertThatThrownBy(() -> monde.portail.commenter(duPartenaire(JULIE), orientation.identifiant().toString(),
                    "Question")).isInstanceOf(ConsentementManquant.class);
        }

        @Test
        @DisplayName("le portail reste fermé sans permission, sans rattachement, au partenaire suspendu ou d'un type fermé")
        void portailFerme() {
            UUID eesad = monde.partenaireAvecEntente("N", "EESAD");
            UUID ferme = monde.partenaireAvecEntente("F", "FERME");
            monde.regler("FERME", MondeDesPartenaires.reglesOuvertes(java.util.Set.of()));
            monde.rattacher(ferme, "ferme.paul");

            assertThatThrownBy(() -> monde.portail.consulter(intervenante())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.portail.consulter(duPartenaire(JULIE)))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("aucun partenaire actif");
            assertThatThrownBy(() -> monde.portail.consulter(duPartenaire("ferme.paul"))).isInstanceOf(AccesRefuse.class);
            monde.rattacher(eesad, JULIE);
            monde.repertoire.modifier(pilote(), eesad.toString(), monde.fiche("N", "EESAD", "SUSPENDU", "Litige"));
            assertThatThrownBy(() -> monde.portail.consulter(duPartenaire(JULIE))).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("accepter confie un mandat sous l'entente qui couvre le service; la demande reste à l'équipe")
        void acceptationConfieUnMandat() {
            Mandat mandat = mandatDeLouise();
            VuePortail portail = monde.portail.consulter(duPartenaire(JULIE));

            assertThat(mandat.equipe()).isEqualTo(NORD);
            assertThat(mandat.acceptePar()).isEqualTo(JULIE);
            assertThat(mandat.estEnCours()).isTrue();
            assertThat(monde.demandes.demande(pilote(), mandat.demande()).orElseThrow().equipe()).isEqualTo(NORD);
            assertThat(portail.orientations().getFirst().statut()).isEqualTo("ACCEPTEE");
            assertThat(portail.mandats()).singleElement().satisfies(vue -> {
                assertThat(vue.nomUsager()).contains("Tremblay");
                assertThat(vue.enCours()).isTrue();
                assertThat(vue.echeance()).isEqualTo(MAINTENANT.plus(Duration.ofDays(3)));
                assertThat(vue.equipe().libelle()).isEqualTo("Soutien à domicile Nord");
            });
            assertThat(portail.avis()).extracting(VueAvis::nature).containsExactly("ECHEANCE_DE_LA_DEMANDE",
                    "FIN_D_ENTENTE");
        }

        @Test
        @DisplayName("refuser exige un motif; une réponse inconnue, ou concurrente, est refusée")
        void refuser() {
            UUID eesad = monde.partenaireAvecEntente("N", "EESAD");
            monde.rattacher(eesad, JULIE);
            OrientationDeDemande orientation = monde.orienter(monde.demande(monde.louise, null), eesad);
            String id = orientation.identifiant().toString();

            assertThatThrownBy(() -> monde.portail.repondre(duPartenaire(JULIE), id, "RETIREE", "x"))
                    .hasMessageContaining("Réponse inconnue");
            assertThatThrownBy(() -> monde.portail.repondre(duPartenaire(JULIE), id, "REFUSEE", null))
                    .hasMessageContaining("exige un motif");
            monde.orientations.reponseConcurrente = true;
            assertThatThrownBy(() -> monde.portail.repondre(duPartenaire(JULIE), id, "REFUSEE", "Pas de place"))
                    .hasMessageContaining("vient de recevoir une autre réponse");
            monde.orientations.reponseConcurrente = false;
            VuePortail refusee = monde.portail.repondre(duPartenaire(JULIE), id, "REFUSEE", "Pas de place");
            assertThat(refusee.orientations().getFirst().motifDeReponse()).isEqualTo("Pas de place");
            assertThat(monde.mandats.duPartenaire(pilote(), eesad)).isEmpty();
        }

        @Test
        @DisplayName("sans entente en vigueur sur le service, accepter est refusé")
        void sansEntente() {
            UUID eesad = UUID.fromString(monde.repertoire.inscrire(pilote(), monde.fiche("N", "EESAD", null, null))
                    .partenaire().identifiant());
            monde.rattacher(eesad, JULIE);
            OrientationDeDemande orientation = monde.orienter(monde.demande(monde.louise, null), eesad);

            assertThatThrownBy(() -> accepter(orientation)).hasMessageContaining("Aucune entente en vigueur");
        }

        @Test
        @DisplayName("l'orientation d'un autre partenaire, ou sans demande, est introuvable")
        void introuvable() {
            UUID eesad = monde.partenaireAvecEntente("N", "EESAD");
            UUID autre = monde.partenaireAvecEntente("Autre", "EESAD");
            monde.rattacher(eesad, JULIE);
            OrientationDeDemande ailleurs = monde.orienter(monde.demande(monde.louise, null), autre);
            DemandeDeService fantome = monde.demande(monde.louise, null);
            OrientationDeDemande sansDemande = OrientationDeDemande.proposer(UUID.randomUUID(),
                    DemandeDeService.reconstituer(new DemandeDeService.Reception(UUID.randomUUID(), monde.louise, ICI,
                            fantome.rattachements(), new DemandeDeService.Priorisation(fantome.priorite(), null), "o", null,
                            NORD, MAINTENANT), new DemandeDeService.EtatPersiste(new DemandeDeService.Priorisation(
                            fantome.priorite(), null), NORD, null, null, fantome.nature(), fantome.position(), null)),
                    new ca.vinaitsolution.telesoin.domain.demande.Destinataire.Partenaire(eesad), "m",
                    new OrientationDeDemande.Proposition("inf.gagnon", MAINTENANT));
            monde.orientations.proposer(sansDemande);

            assertThatThrownBy(() -> accepter(ailleurs)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> accepter(sansDemande)).isInstanceOf(RessourceIntrouvable.class)
                    .hasMessageContaining("Demande introuvable");
            assertThatThrownBy(() -> monde.portail.repondre(duPartenaire(JULIE), "x", "ACCEPTEE", null))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("le partenaire commente l'orientation, écrit sur son mandat et signale un écart")
        void echanger() {
            Mandat mandat = mandatDeLouise();
            String orientation = mandat.orientation().toString();
            UUID ecart = monde.valeur(ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT, "ECART");

            monde.portail.commenter(duPartenaire(JULIE), orientation, "Nous commençons lundi.");
            monde.portail.ecrire(duPartenaire(JULIE), mandat.identifiant().toString(), "Première visite faite.");
            VuePortail portail = monde.portail.signaler(duPartenaire(JULIE), mandat.identifiant().toString(), ecart,
                    "Usager absent au domicile.");

            assertThat(portail.orientations().getFirst().commentaires()).extracting(c -> c.texte())
                    .containsExactly("Nous commençons lundi.");
            assertThat(portail.mandats().getFirst().messages()).singleElement()
                    .satisfies(message -> assertThat(message.cote()).isEqualTo("PARTENAIRE"));
            assertThat(portail.mandats().getFirst().signalements()).singleElement()
                    .satisfies(signalement -> assertThat(signalement.nature().libelle()).isEqualTo("Écart de service"));
        }

        @Test
        @DisplayName("on n'écrit ni ne signale sur un mandat terminé, ni sur celui d'un autre partenaire")
        void mandatFerme() {
            Mandat mandat = mandatDeLouise();
            String id = mandat.identifiant().toString();
            monde.suivi.terminer(intervenante(), id, "Service terminé");
            UUID ecart = monde.valeur(ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT, "ECART");
            UUID autre = monde.partenaireAvecEntente("Autre", "EESAD");
            monde.rattacher(autre, "autre.paul");

            assertThatThrownBy(() -> monde.portail.ecrire(duPartenaire(JULIE), id, "x"))
                    .hasMessageContaining("a pris fin");
            assertThatThrownBy(() -> monde.portail.signaler(duPartenaire(JULIE), id, ecart, "x"))
                    .hasMessageContaining("a pris fin");
            assertThatThrownBy(() -> monde.portail.ecrire(duPartenaire("autre.paul"), id, "x"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("les avis disent les retraits, fins de mandat, messages, prises en charge des 30 derniers jours")
        void avis() {
            Mandat mandat = mandatDeLouise();
            UUID eesad = mandat.partenaire();
            OrientationDeDemande retiree = monde.orienter(monde.demande(monde.louise, null), eesad);
            monde.orientations.repondre(retiree.repondre(new OrientationDeDemande.Reponse(StatutDOrientation.RETIREE,
                    "inf.gagnon", MAINTENANT, "Usager hospitalisé")));
            monde.suivi.ecrire(intervenante(), mandat.identifiant().toString(), "Pouvez-vous passer jeudi?");
            UUID ecart = monde.valeur(ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT, "ECART");
            monde.portail.signaler(duPartenaire(JULIE), mandat.identifiant().toString(), ecart, "Absent");
            String signalement = monde.mandats.signalements(pilote(), List.of(mandat.identifiant())).getFirst()
                    .identifiant().toString();
            monde.suivi.prendreEnCharge(intervenante(), signalement, "Appel à la fille");
            monde.suivi.terminer(intervenante(), mandat.identifiant().toString(), "Fin du service");

            List<String> natures = monde.portail.consulter(duPartenaire(JULIE)).avis().stream().map(VueAvis::nature)
                    .toList();

            assertThat(natures).containsExactlyInAnyOrder(NatureDAvis.MESSAGE_RECU.name(),
                    NatureDAvis.DEMANDE_RETIREE.name(), NatureDAvis.MANDAT_TERMINE.name(),
                    NatureDAvis.SIGNALEMENT_PRIS_EN_CHARGE.name(), NatureDAvis.FIN_D_ENTENTE.name());
            monde.avancer(Duration.ofDays(40));
            assertThat(monde.portail.consulter(duPartenaire(JULIE)).orientations()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Suivi des mandats par l'établissement (8.4, 8.5)")
    class Suivi {

        @Test
        @DisplayName("l'équipe qui a orienté suit le mandat, ses messages et ses signalements")
        void suivre() {
            Mandat mandat = mandatDeLouise();
            UUID ecart = monde.valeur(ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT, "ECART");
            monde.portail.signaler(duPartenaire(JULIE), mandat.identifiant().toString(), ecart, "Absent");

            VueMandat vue = monde.suivi.ecrire(intervenante(), mandat.identifiant().toString(), "Merci");
            List<VueMandat> mandats = monde.suivi.mandats(intervenante());

            assertThat(vue.messages()).extracting(VuesDesPartenaires.VueMessage::cote).containsExactly("ETABLISSEMENT");
            assertThat(mandats).singleElement().satisfies(un -> {
                assertThat(un.partenaire().libelle()).isEqualTo("EÉSAD de la Côte");
                assertThat(un.signalements()).hasSize(1);
                assertThat(un.objet()).isEqualTo("Aide au bain deux fois par semaine");
            });
            assertThat(monde.suivi.mandats(coteEnEquipe())).isEmpty();
            assertThatThrownBy(() -> monde.suivi.ecrire(coteEnEquipe(), mandat.identifiant().toString(), "x"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.suivi.mandats(duPartenaire(JULIE))).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un signalement se prend en charge une fois, dans la portée de l'équipe")
        void prendreEnCharge() {
            Mandat mandat = mandatDeLouise();
            UUID ecart = monde.valeur(ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT, "ECART");
            monde.portail.signaler(duPartenaire(JULIE), mandat.identifiant().toString(), ecart, "Absent");
            String signalement = monde.mandats.signalements(pilote(), List.of(mandat.identifiant())).getFirst()
                    .identifiant().toString();

            assertThatThrownBy(() -> monde.suivi.prendreEnCharge(coteEnEquipe(), signalement, "Suite"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.suivi.prendreEnCharge(intervenante(), UUID.randomUUID().toString(), "s"))
                    .isInstanceOf(RessourceIntrouvable.class);
            monde.mandats.concurrence = true;
            assertThatThrownBy(() -> monde.suivi.prendreEnCharge(intervenante(), signalement, "Suite"))
                    .hasMessageContaining("vient d'être pris en charge");
            monde.mandats.concurrence = false;
            VueMandat pris = monde.suivi.prendreEnCharge(intervenante(), signalement, "Appel à la fille");
            assertThat(pris.signalements().getFirst().suite()).isEqualTo("Appel à la fille");
            assertThatThrownBy(() -> monde.suivi.prendreEnCharge(intervenante(), signalement, "Encore"))
                    .hasMessageContaining("déjà pris en charge");
        }

        @Test
        @DisplayName("le mandat prend fin une fois, motivé; une fin concurrente est signalée")
        void terminer() {
            Mandat mandat = mandatDeLouise();
            String id = mandat.identifiant().toString();
            monde.mandats.concurrence = true;
            assertThatThrownBy(() -> monde.suivi.terminer(intervenante(), id, "Fin"))
                    .hasMessageContaining("vient de prendre fin");
            monde.mandats.concurrence = false;

            VueMandat termine = monde.suivi.terminer(intervenante(), id, "Fin du service");

            assertThat(termine.enCours()).isFalse();
            assertThat(termine.motifDeFin()).isEqualTo("Fin du service");
            assertThatThrownBy(() -> monde.suivi.ecrire(intervenante(), id, "x")).hasMessageContaining("a pris fin");
        }

        @Test
        @DisplayName("si l'usager retire son consentement au partage, seul le fait du mandat reste lisible")
        void consentementRetire() {
            Mandat mandat = mandatDeLouise();
            monde.consentementsEnVigueur = ConsentementsParFinaliteDEssai.refuse(
                    ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement.PARTENAIRES,
                    monde.louise);

            VueMandat vue = monde.suivi.mandats(intervenante()).getFirst();
            VuePortail portail = monde.portail.consulter(duPartenaire(JULIE));

            assertThat(vue.partageAdmis()).isFalse();
            assertThat(vue.nomUsager()).startsWith("Renseignements retenus");
            assertThat(vue.objet()).isNull();
            assertThat(portail.mandats().getFirst().messages()).isEmpty();
            assertThat(portail.avis()).extracting(VueAvis::nature).doesNotContain("ECHEANCE_DE_LA_DEMANDE");
            assertThatThrownBy(() -> monde.suivi.ecrire(intervenante(), mandat.identifiant().toString(), "x"))
                    .isInstanceOf(ConsentementManquant.class);
            assertThatThrownBy(() -> monde.portail.ecrire(duPartenaire(JULIE), mandat.identifiant().toString(), "x"))
                    .isInstanceOf(ConsentementManquant.class);
        }

        @Test
        @DisplayName("les noms manquants se disent en clair : partenaire, équipe, valeur ou usager retirés")
        void nomsManquants() {
            Mandat orphelin = new Mandat(UUID.randomUUID(), ICI, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                    UUID.randomUUID(), new ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager(UUID.randomUUID()),
                    new IdentifiantEquipe(UUID.randomUUID()), new IdentifiantValeur(UUID.randomUUID()), JULIE, MAINTENANT,
                    Optional.empty());
            monde.mandats.confier(orphelin);

            VueMandat vue = monde.suivi.mandats(pilote()).getFirst();

            assertThat(vue.partenaire().libelle()).isEqualTo("Partenaire");
            assertThat(vue.equipe().libelle()).isEqualTo("Équipe retirée");
            assertThat(vue.service().libelle()).isEqualTo("Valeur retirée");
            assertThat(vue.nomUsager()).isEqualTo("Personne suivie");
            assertThat(vue.objet()).isNull();
        }
    }

    @Nested
    @DisplayName("Ports servis aux autres modules")
    class Ports {

        @Test
        @DisplayName("l'orientation connaît le nom, l'accueil et les services couverts du partenaire")
        void destinataire() {
            UUID eesad = monde.partenaireAvecEntente("EÉSAD", "EESAD");
            UUID ferme = monde.partenaireAvecEntente("Fermé", "FERME");

            PartenaireDestinataire lu = monde.ports.destinataire(pilote(), eesad).orElseThrow();

            assertThat(lu.nom()).isEqualTo("EÉSAD");
            assertThat(lu.recoitDesOrientations()).isTrue();
            assertThat(lu.servicesCouverts()).containsExactly(new IdentifiantValeur(monde.service("AIDE_A_DOMICILE")));
            assertThat(monde.ports.destinataire(pilote(), ferme).orElseThrow().recoitDesOrientations()).isFalse();
            assertThat(monde.ports.destinataire(pilote(), UUID.randomUUID())).isEmpty();
        }

        @Test
        @DisplayName("le milieu de vie nomme une ressource du répertoire : actives proposées, suspendue encore lue")
        void ressourcesDesMilieuxDeVie() {
            UUID rpa = monde.partenaireAvecEntente("Résidence des Pins", "RPA");
            String ferme = monde.repertoire.inscrire(pilote(), monde.fiche("Pavillon fermé", "EESAD", null, null))
                    .partenaire().identifiant();
            monde.repertoire.modifier(pilote(), ferme, monde.fiche("Pavillon fermé", "EESAD", "SUSPENDU", "Fermeture"));

            assertThat(monde.ports.ressourcesProposees(pilote())).extracting(
                    ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie.RessourceDuMilieuDeVie::nom)
                    .containsExactly("Résidence des Pins");
            assertThat(monde.ports.ressource(pilote(), rpa).orElseThrow().adresse()).contains("12, rue de la Mer, Gaspé");
            assertThat(monde.ports.ressource(pilote(), UUID.fromString(ferme)).orElseThrow().nom())
                    .isEqualTo("Pavillon fermé");
            assertThat(monde.ports.ressource(pilote(), UUID.randomUUID())).isEmpty();
            assertThat(monde.ports.ressource(new ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation(
                    "voisine", MondeDesPartenaires.VOISIN, Set.of(), Set.of()), rpa)).isEmpty();
        }

        @Test
        @DisplayName("les mandats de la personne : son partenaire, si son type confirme, usagers consentants")
        void mandatsDeLaPersonne() {
            Mandat mandat = mandatDeLouise();
            UUID rpa = monde.partenaireAvecEntente("RPA", "RPA");
            monde.rattacher(rpa, "rpa.anne");
            accepterParLaRpa(monde.orienter(monde.demande(monde.louise, null), rpa));

            assertThat(monde.ports.mandatsDeLaPersonne(duPartenaire(JULIE))).containsExactly(mandat);
            assertThat(monde.ports.mandatsDeLaPersonne(duPartenaire("rpa.anne"))).isEmpty();
            assertThat(monde.ports.mandatsDeLaPersonne(intervenante())).isEmpty();
            monde.consentementsEnVigueur = ConsentementsParFinaliteDEssai.refuse(
                    ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement.PARTENAIRES,
                    monde.louise);
            assertThat(monde.ports.mandatsDeLaPersonne(duPartenaire(JULIE))).isEmpty();
        }

        private VuePortail accepterParLaRpa(OrientationDeDemande orientation) {
            return monde.portail.repondre(duPartenaire("rpa.anne"), orientation.identifiant().toString(), "ACCEPTEE",
                    null);
        }
    }

    @Test
    @DisplayName("une entente échue n'avise plus et ne couvre plus")
    void ententeEchue() {
        UUID eesad = monde.partenaireAvecEntente("N", "EESAD");
        monde.rattacher(eesad, JULIE);
        monde.avancer(Duration.ofDays(25));

        assertThat(monde.portail.consulter(duPartenaire(JULIE)).avis()).isEmpty();
        assertThat(monde.ports.destinataire(pilote(), eesad).orElseThrow().servicesCouverts()).isEmpty();
    }

    @Nested
    @DisplayName("Disponibilités déclarées par le partenaire (8.4, ADR-0077)")
    class Disponibilites {

        private final java.util.List<ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire> declarees =
                new java.util.ArrayList<>();
        private DisponibilitesDesPartenaires disponibilites;

        @BeforeEach
        void preparer() {
            disponibilites = new DisponibilitesDesPartenaires(monde.sources,
                    new ca.vinaitsolution.telesoin.domain.partenaire.DepotDisponibilitesDesPartenaires() {
                        @Override
                        public void ajouter(ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire une) {
                            declarees.add(0, une);
                        }

                        @Override
                        public java.util.List<ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire>
                        depuis(ContexteAutorisation contexte, UUID partenaire, java.time.LocalDate jour) {
                            return declarees.stream().filter(une -> une.partenaire().equals(partenaire))
                                    .filter(une -> !une.au().isBefore(jour)).toList();
                        }
                    });
        }

        @Test
        @DisplayName("le partenaire déclare ses places; l'établissement lit celle du jour au répertoire")
        void declarerEtLire() {
            UUID eesad = monde.partenaireAvecEntente("EÉSAD de la Côte", "EESAD");
            monde.rattacher(eesad, JULIE);

            disponibilites.declarer(duPartenaire(JULIE), new DisponibilitesDesPartenaires.CommandeDisponibilite(
                    AUJOURDHUI, AUJOURDHUI.plusDays(30), 4, "Équipe de jour"));
            DisponibilitesDesPartenaires.VueDisponibilites apres = disponibilites.declarer(duPartenaire(JULIE),
                    new DisponibilitesDesPartenaires.CommandeDisponibilite(AUJOURDHUI, AUJOURDHUI.plusDays(2), 0,
                            "Fermé pour formation"));

            assertThat(apres.aujourdhui().places()).as("la plus récente fait foi").isZero();
            assertThat(apres.declarees()).hasSize(2);
            DisponibilitesDesPartenaires.VueDisponibilites vue = disponibilites.duPartenaire(pilote(),
                    eesad.toString());
            assertThat(vue.partenaire()).isEqualTo(eesad.toString());
            assertThat(vue.aujourdhui().precision()).isEqualTo("Fermé pour formation");
            assertThat(vue.aujourdhui().par()).isEqualTo(JULIE);
            assertThat(vue.aujourdhui().du()).isEqualTo(AUJOURDHUI.toString());
            assertThat(disponibilites.mesDisponibilites(duPartenaire(JULIE)).declarees()).hasSize(2);
        }

        @Test
        @DisplayName("refus : période passée ou incomplète, sans portail, répertoire sans permission; sans déclaration, rien")
        void refus() {
            UUID eesad = monde.partenaireAvecEntente("EÉSAD de la Côte", "EESAD");
            monde.rattacher(eesad, JULIE);
            assertThat(disponibilites.duPartenaire(pilote(), eesad.toString()).aujourdhui()).isNull();
            assertThatThrownBy(() -> disponibilites.declarer(duPartenaire(JULIE),
                    new DisponibilitesDesPartenaires.CommandeDisponibilite(AUJOURDHUI.minusDays(5),
                            AUJOURDHUI.minusDays(1), 2, null))).hasMessageContaining("aujourd'hui ou plus tard");
            assertThatThrownBy(() -> disponibilites.declarer(duPartenaire(JULIE), null))
                    .hasMessageContaining("la période et le nombre de places");
            assertThatThrownBy(() -> disponibilites.declarer(duPartenaire(JULIE),
                    new DisponibilitesDesPartenaires.CommandeDisponibilite(AUJOURDHUI, null, 2, null)))
                    .hasMessageContaining("la période et le nombre de places");
            assertThatThrownBy(() -> disponibilites.declarer(duPartenaire(JULIE),
                    new DisponibilitesDesPartenaires.CommandeDisponibilite(null, AUJOURDHUI, 2, null)))
                    .hasMessageContaining("la période et le nombre de places");
            assertThatThrownBy(() -> disponibilites.declarer(duPartenaire(JULIE),
                    new DisponibilitesDesPartenaires.CommandeDisponibilite(AUJOURDHUI, AUJOURDHUI, null, null)))
                    .hasMessageContaining("la période et le nombre de places");
            assertThatThrownBy(() -> disponibilites.declarer(pilote(),
                    new DisponibilitesDesPartenaires.CommandeDisponibilite(AUJOURDHUI, AUJOURDHUI, 1, null)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> disponibilites.duPartenaire(duPartenaire(JULIE), eesad.toString()))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(declarees).isEmpty();
        }
    }

    @Nested
    @DisplayName("Pièces jointes ouvertes au partenaire (8.2, 8.4, ADR-0080)")
    class PiecesPartagees {

        private final java.util.List<ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece> partages =
                new java.util.ArrayList<>();
        private final UUID ordonnance = new UUID(0x80, 1);
        private final UUID retiree = new UUID(0x80, 2);
        private PartagerLesPieces partager;

        @BeforeEach
        void preparer() {
            var depot = new ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces() {
                @Override
                public void ajouter(ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece partage) {
                    partages.add(0, partage);
                }

                @Override
                public void retirer(ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece retire) {
                    partages.replaceAll(un -> un.identifiant().equals(retire.identifiant()) ? retire : un);
                }

                @Override
                public java.util.Optional<ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece> partage(
                        ContexteAutorisation contexte, UUID identifiant) {
                    return partages.stream().filter(un -> un.identifiant().equals(identifiant)).findFirst();
                }

                @Override
                public java.util.List<ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece> desMandats(
                        ContexteAutorisation contexte, java.util.Collection<UUID> mandats) {
                    return partages.stream().filter(un -> mandats.contains(un.mandat())).toList();
                }
            };
            var pieces = new ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires() {
                private final java.util.List<PieceDecrite> toutes = java.util.List.of(
                        new PieceDecrite(ordonnance, "Ordonnance de pansements", MondeDesPartenaires.CATEGORIE_VISIBLE,
                                "Ordonnance", "ordonnance.pdf", false),
                        new PieceDecrite(retiree, "Ancienne photo", MondeDesPartenaires.CATEGORIE_VISIBLE, "Photo",
                                "photo.jpg", true));

                @Override
                public java.util.List<PieceDecrite> deLUsager(ContexteAutorisation contexte,
                                                              ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager u) {
                    return toutes.stream().filter(piece -> !piece.retiree()).toList();
                }

                @Override
                public java.util.Optional<PieceDecrite> piece(ContexteAutorisation contexte,
                                                              ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager u,
                                                              UUID piece) {
                    return toutes.stream().filter(une -> une.piece().equals(piece)).findFirst();
                }

                @Override
                public Contenu contenu(ContexteAutorisation contexte,
                                       ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager u, UUID piece) {
                    return new Contenu("ordonnance.pdf", "application/pdf", new byte[] {1, 2, 3});
                }
            };
            partager = new PartagerLesPieces(monde.sources, depot, pieces);
        }

        @Test
        @DisplayName("ADR-0141 : une pièce d'une catégorie que le type ne voit pas ne s'ouvre pas et ne se lit plus")
        void categorieFermeeAuType() {
            Mandat mandat = mandatDeLouise();
            String id = mandat.identifiant().toString();
            String partage = partager.partager(intervenante(), id, ordonnance).partages().getFirst().identifiant();
            assertThat(partager.auPortail(duPartenaire(JULIE))).hasSize(1);

            monde.regler("EESAD", MondeDesPartenaires.sansPiecesVisibles(MondeDesPartenaires.reglesOuvertes(java.util.EnumSet.allOf(
                    ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail.class))));

            assertThat(partager.auPortail(duPartenaire(JULIE))).as("refermée après coup").isEmpty();
            assertThatThrownBy(() -> partager.telecharger(duPartenaire(JULIE), partage))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThat(partager.duMandat(intervenante(), id).disponibles()).isEmpty();
            partager.retirer(intervenante(), id, partage, "Catégorie fermée");
            assertThatThrownBy(() -> partager.partager(intervenante(), id, ordonnance))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne s'ouvrent pas à ce type");
        }

        @Test
        @DisplayName("ADR-0141 : sans la fonction « pièces partagées », le partenaire ne lit aucune pièce")
        void fonctionFermee() {
            mandatDeLouise();
            monde.regler("EESAD", MondeDesPartenaires.reglesOuvertes(java.util.EnumSet.of(
                    ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail.ORIENTATIONS)));

            assertThatThrownBy(() -> partager.auPortail(duPartenaire(JULIE))).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("PIECES_PARTAGEES");
            assertThatThrownBy(() -> partager.telecharger(duPartenaire(JULIE), UUID.randomUUID().toString()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("l'équipe ouvre une pièce au partenaire; il la lit et la télécharge; retirée, elle ne se lit plus")
        void partagerLireRetirer() {
            Mandat mandat = mandatDeLouise();
            PartagerLesPieces.VuePartagesDuMandat avant = partager.duMandat(intervenante(),
                    mandat.identifiant().toString());
            assertThat(avant.partages()).isEmpty();
            assertThat(avant.disponibles()).extracting(PartagerLesPieces.VuePieceDisponible::titre)
                    .containsExactly("Ordonnance de pansements");

            PartagerLesPieces.VuePartagesDuMandat apres = partager.partager(intervenante(),
                    mandat.identifiant().toString(), ordonnance);
            assertThat(apres.partages()).singleElement().satisfies(un -> {
                assertThat(un.titre()).isEqualTo("Ordonnance de pansements");
                assertThat(un.actif()).isTrue();
            });
            assertThat(apres.disponibles()).isEmpty();
            assertThatThrownBy(() -> partager.partager(intervenante(), mandat.identifiant().toString(), ordonnance))
                    .hasMessageContaining("déjà ouverte");

            java.util.List<PartagerLesPieces.VuePartage> auPortail = partager.auPortail(duPartenaire(JULIE));
            assertThat(auPortail).extracting(PartagerLesPieces.VuePartage::nomDuFichier).containsExactly("ordonnance.pdf");
            String identifiant = auPortail.getFirst().identifiant();
            assertThat(partager.telecharger(duPartenaire(JULIE), identifiant).octets()).containsExactly(1, 2, 3);

            PartagerLesPieces.VuePartagesDuMandat sansPartage = partager.retirer(intervenante(),
                    mandat.identifiant().toString(), identifiant, "Plus nécessaire");
            assertThat(sansPartage.partages().getFirst().actif()).isFalse();
            assertThat(partager.auPortail(duPartenaire(JULIE))).isEmpty();
            assertThatThrownBy(() -> partager.telecharger(duPartenaire(JULIE), identifiant))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("refus : pièce retirée ou inconnue, mandat terminé, sans permission; consentement retiré : illisible")
        void refus() {
            Mandat mandat = mandatDeLouise();
            String id = mandat.identifiant().toString();
            assertThatThrownBy(() -> partager.partager(intervenante(), id, retiree))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable.class);
            assertThatThrownBy(() -> partager.partager(intervenante(), id, UUID.randomUUID()))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable.class);
            assertThatThrownBy(() -> partager.partager(duPartenaire(JULIE), id, ordonnance))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> partager.auPortail(intervenante())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> partager.retirer(intervenante(), id, UUID.randomUUID().toString(), "x"))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable.class);

            partager.partager(intervenante(), id, ordonnance);
            monde.consentementsEnVigueur = ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai
                    .refuse(ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement.PARTENAIRES,
                            monde.louise);
            assertThat(partager.auPortail(duPartenaire(JULIE))).as("consentement retiré").isEmpty();

            monde.suivi.terminer(intervenante(), id, "Fin des soins");
            assertThatThrownBy(() -> partager.partager(intervenante(), id, ordonnance))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Services déclarés par le partenaire (8.5, ADR-0081)")
    class ServicesDeclares {

        private final java.util.List<ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire> declares =
                new java.util.ArrayList<>();
        private final java.util.Map<UUID, ca.vinaitsolution.telesoin.domain.partenaire.ServicesRendusDesServicesDeclares
                .Rattachement> rattaches = new java.util.HashMap<>();
        private ServicesDeclaresParLesPartenaires services;
        private final java.time.LocalDate aujourdhui = java.time.LocalDate.of(2027, 3, 10);

        @BeforeEach
        void preparer() {
            services = new ServicesDeclaresParLesPartenaires(monde.sources, declaresEnMemoire());
        }

        private ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares declaresEnMemoire() {
            return new ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares() {
                        @Override
                        public void declarer(ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire un) {
                            declares.add(0, un);
                        }

                        @Override
                        public void decider(ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire un) {
                            declares.replaceAll(autre -> autre.identifiant().equals(un.identifiant()) ? un : autre);
                        }

                        @Override
                        public void rattacher(ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire un,
                                              ca.vinaitsolution.telesoin.domain.partenaire
                                                      .ServicesRendusDesServicesDeclares.Rattachement rattachement) {
                            rattaches.put(un.identifiant(), rattachement);
                        }

                        @Override
                        public java.util.Optional<ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire>
                                service(ContexteAutorisation contexte, UUID identifiant) {
                            return declares.stream().filter(un -> un.identifiant().equals(identifiant)).findFirst();
                        }

                        @Override
                        public java.util.List<ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire>
                                desMandats(ContexteAutorisation contexte, java.util.Collection<UUID> mandats) {
                            return declares.stream().filter(un -> mandats.contains(un.mandat())).toList();
                        }
                    };
        }

        @Test
        @DisplayName("ADR-0141 : le type sans approbation reconnaît d'office; sans la fonction, rien ne se déclare")
        void reglesDuType() {
            String id = mandatDeLouise().identifiant().toString();
            monde.regler("EESAD", new ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire(
                    java.util.EnumSet.allOf(ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail.class),
                    java.util.Set.of(), java.util.Set.of(), java.util.Set.of(), Optional.empty(), false,
                    MondeDesPartenaires.reglesOuvertes(java.util.Set.of()).plages(), Optional.empty(), false));

            assertThat(services.declarer(duPartenaire(JULIE), id, new ServicesDeclaresParLesPartenaires.CommandeService(
                    aujourdhui, 30, "Aide au repas"))).singleElement().satisfies(un -> {
                        assertThat(un.etat()).isEqualTo("RECONNU");
                        assertThat(un.decidePar()).isEqualTo("regle-du-type-de-partenaire");
                        assertThat(un.motif()).contains("Reconnu d'office");
                    });
            assertThat(rattaches).as("aucune saisie administrative sans signataire").isEmpty();

            monde.regler("EESAD", MondeDesPartenaires.reglesOuvertes(java.util.EnumSet.of(
                    ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail.MESSAGES)));
            assertThatThrownBy(() -> services.declarer(duPartenaire(JULIE), id,
                    new ServicesDeclaresParLesPartenaires.CommandeService(aujourdhui, 30, "Aide au repas")))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("SERVICES_DECLARES");
            assertThatThrownBy(() -> services.mesServices(duPartenaire(JULIE))).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("ADR-0141 : au-delà de la durée maximale du type, le mandat ne reçoit plus de déclaration")
        void dureeDuMandat() {
            String id = mandatDeLouise().identifiant().toString();
            monde.regler("EESAD", MondeDesPartenaires.avecDuree(MondeDesPartenaires.reglesOuvertes(java.util.EnumSet.allOf(
                    ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail.class)), 1));
            monde.avancer(Duration.ofDays(2));

            assertThatThrownBy(() -> services.declarer(duPartenaire(JULIE), id,
                    new ServicesDeclaresParLesPartenaires.CommandeService(aujourdhui, 30, "Aide au repas")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("durée maximale");
        }

        @Test
        @DisplayName("le partenaire déclare un service hors plan; l'équipe le reconnaît, ou le conteste motivé, une fois")
        void declarerEtDecider() {
            Mandat mandat = mandatDeLouise();
            String id = mandat.identifiant().toString();
            assertThat(services.mesServices(duPartenaire(JULIE))).isEmpty();
            java.util.List<ServicesDeclaresParLesPartenaires.VueServiceDeclare> declares = services.declarer(
                    duPartenaire(JULIE), id, new ServicesDeclaresParLesPartenaires.CommandeService(aujourdhui, 45,
                            "Aide au bain imprévue"));
            assertThat(declares).singleElement().satisfies(un -> {
                assertThat(un.etat()).isEqualTo("A_DECIDER");
                assertThat(un.rendu()).isEqualTo("2027-03-10");
                assertThat(un.dureeEnMinutes()).isEqualTo(45);
                assertThat(un.declarePar()).isEqualTo(JULIE);
                assertThat(un.motif()).isNull();
            });
            services.declarer(duPartenaire(JULIE), id, new ServicesDeclaresParLesPartenaires.CommandeService(aujourdhui,
                    20, "Appel de suivi"));
            java.util.List<ServicesDeclaresParLesPartenaires.VueServiceDeclare> duMandat = services.duMandat(
                    intervenante(), id);
            assertThat(duMandat).hasSize(2);

            String bain = duMandat.get(1).identifiant();
            String appel = duMandat.get(0).identifiant();
            assertThat(services.decider(intervenante(), id, bain,
                    new ServicesDeclaresParLesPartenaires.CommandeDecision(true, null)).get(1).etat())
                    .isEqualTo("RECONNU");
            java.util.List<ServicesDeclaresParLesPartenaires.VueServiceDeclare> apres = services.decider(intervenante(),
                    id, appel, new ServicesDeclaresParLesPartenaires.CommandeDecision(false, "Aucun appel au registre"));
            assertThat(apres.getFirst()).satisfies(un -> {
                assertThat(un.etat()).isEqualTo("CONTESTE");
                assertThat(un.motif()).isEqualTo("Aucun appel au registre");
                assertThat(un.decidePar()).isNotBlank();
                assertThat(un.decideLe()).isNotBlank();
            });
            assertThat(services.mesServices(duPartenaire(JULIE))).extracting(
                    ServicesDeclaresParLesPartenaires.VueServiceDeclare::etat).containsExactly("CONTESTE", "RECONNU");
            assertThatThrownBy(() -> services.decider(intervenante(), id, bain,
                    new ServicesDeclaresParLesPartenaires.CommandeDecision(false, "Non")))
                    .hasMessageContaining("déjà");
        }

        @Test
        @DisplayName("ADR-0135 : réglé, un service reconnu devient le service rendu de son occurrence, une fois, dans la "
                + "même transaction que la décision; contesté ou non réglé, il reste une déclaration")
        void rattachementAuServiceRendu() {
            Mandat mandat = mandatDeLouise();
            String id = mandat.identifiant().toString();
            java.util.List<UUID> demandes = new java.util.ArrayList<>();
            java.util.concurrent.atomic.AtomicInteger transactions = new java.util.concurrent.atomic.AtomicInteger();
            java.util.Set<ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement> regles =
                    new java.util.HashSet<>();
            ServicesDeclaresParLesPartenaires.Rattachements rattachements = new ServicesDeclaresParLesPartenaires
                    .Rattachements((contexte, leMandat, reconnu) -> {
                        demandes.add(reconnu.identifiant());
                        assertThat(leMandat.identifiant()).isEqualTo(mandat.identifiant());
                        return java.util.Optional.of(new ca.vinaitsolution.telesoin.domain.partenaire
                                .ServicesRendusDesServicesDeclares.Rattachement(new UUID(1, 1), new UUID(1, 2)));
                    }, regles::contains, travail -> {
                        transactions.incrementAndGet();
                        travail.run();
                    });
            ServicesDeclaresParLesPartenaires avecRattachement = new ServicesDeclaresParLesPartenaires(monde.sources,
                    declaresEnMemoire(), rattachements);
            java.util.function.Supplier<String> declarer = () -> avecRattachement.declarer(duPartenaire(JULIE), id,
                    new ServicesDeclaresParLesPartenaires.CommandeService(aujourdhui, 30, "Aide")).getFirst()
                    .identifiant();

            String nonRegle = declarer.get();
            avecRattachement.decider(intervenante(), id, nonRegle,
                    new ServicesDeclaresParLesPartenaires.CommandeDecision(true, null));
            assertThat(demandes).as("établissement qui ne le règle pas").isEmpty();

            regles.add(mandat.etablissement());
            String conteste = declarer.get();
            avecRattachement.decider(intervenante(), id, conteste,
                    new ServicesDeclaresParLesPartenaires.CommandeDecision(false, "Pas fait"));
            assertThat(demandes).as("contesté").isEmpty();

            String reconnu = declarer.get();
            avecRattachement.decider(intervenante(), id, reconnu,
                    new ServicesDeclaresParLesPartenaires.CommandeDecision(true, null));
            assertThat(demandes).containsExactly(UUID.fromString(reconnu));
            assertThat(rattaches).containsOnlyKeys(UUID.fromString(reconnu));
            assertThat(transactions).hasValue(3);
            assertThatThrownBy(() -> avecRattachement.decider(intervenante(), id, reconnu,
                    new ServicesDeclaresParLesPartenaires.CommandeDecision(true, null))).hasMessageContaining("déjà");
            assertThat(demandes).as("une seule fois").hasSize(1);
        }

        @Test
        @DisplayName("refus : sans durée, à l'avance, sans décision, service inconnu, rôle inadéquat, mandat terminé")
        void refus() {
            Mandat mandat = mandatDeLouise();
            String id = mandat.identifiant().toString();
            assertThatThrownBy(() -> services.declarer(duPartenaire(JULIE), id,
                    new ServicesDeclaresParLesPartenaires.CommandeService(aujourdhui, null, "x")))
                    .hasMessageContaining("durée");
            assertThatThrownBy(() -> services.declarer(duPartenaire(JULIE), id, null)).hasMessageContaining("durée");
            assertThatThrownBy(() -> services.declarer(duPartenaire(JULIE), id,
                    new ServicesDeclaresParLesPartenaires.CommandeService(aujourdhui.plusDays(1), 30, "x")))
                    .hasMessageContaining("à l'avance");
            assertThatThrownBy(() -> services.declarer(intervenante(), id,
                    new ServicesDeclaresParLesPartenaires.CommandeService(aujourdhui, 30, "x")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> services.duMandat(duPartenaire(JULIE), id)).isInstanceOf(AccesRefuse.class);
            String service = services.declarer(duPartenaire(JULIE), id,
                    new ServicesDeclaresParLesPartenaires.CommandeService(aujourdhui, 30, "x")).getFirst().identifiant();
            assertThatThrownBy(() -> services.decider(intervenante(), id, service, null))
                    .hasMessageContaining("reconnu ou contesté");
            assertThatThrownBy(() -> services.decider(intervenante(), id, service,
                    new ServicesDeclaresParLesPartenaires.CommandeDecision(null, null)))
                    .hasMessageContaining("reconnu ou contesté");
            assertThatThrownBy(() -> services.decider(intervenante(), id, UUID.randomUUID().toString(),
                    new ServicesDeclaresParLesPartenaires.CommandeDecision(true, null)))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable.class);
            monde.suivi.terminer(intervenante(), id, "Fin des soins");
            assertThatThrownBy(() -> services.declarer(duPartenaire(JULIE), id,
                    new ServicesDeclaresParLesPartenaires.CommandeService(aujourdhui, 30, "x")))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Pièces déposées par le partenaire, en quarantaine (8.4, ADR-0089)")
    class PiecesDeposees {

        private final java.util.List<ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire> depots =
                new java.util.ArrayList<>();
        private final java.util.Map<UUID, byte[]> quarantaine = new java.util.HashMap<>();
        private final java.util.Map<UUID, ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire>
                verses = new java.util.HashMap<>();
        private final byte[] pdf = "%PDF-1.7 rapport".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        private final UUID documents = new UUID(0x89, 1);
        private ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse verdict =
                ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse.NON_ANALYSE;
        private PiecesDeposeesParLesPartenaires recevoir;
        private PiecesDeposeesParLesPartenaires recevoirSousRefus;

        @BeforeEach
        void preparer() {
            var depot = new ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees() {
                @Override
                public void ajouter(ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire un) {
                    depots.add(0, un);
                }

                @Override
                public void decider(ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire un) {
                    depots.replaceAll(autre -> autre.identifiant().equals(un.identifiant()) ? un : autre);
                }

                @Override
                public Optional<ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire> depot(
                        ContexteAutorisation contexte, UUID identifiant) {
                    return depots.stream().filter(un -> un.identifiant().equals(identifiant)).findFirst();
                }

                @Override
                public List<ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire> desMandats(
                        ContexteAutorisation contexte, java.util.Collection<UUID> mandats) {
                    return depots.stream().filter(un -> mandats.contains(un.mandat())).toList();
                }
            };
            var dossier = new ca.vinaitsolution.telesoin.domain.partenaire.DossierPourLesPiecesDeposees() {
                @Override
                public void mettreEnQuarantaine(ContexteAutorisation contexte,
                                                ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire un,
                                                byte[] contenu) {
                    quarantaine.put(un.identifiant(), contenu);
                }

                @Override
                public byte[] contenuEnQuarantaine(ContexteAutorisation contexte,
                                                   ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire un) {
                    return quarantaine.get(un.identifiant());
                }

                @Override
                public List<Categorie> categories(ContexteAutorisation contexte) {
                    return List.of(new Categorie(documents.toString(), "Document clinique"));
                }

                @Override
                public void verser(ContexteAutorisation contexte,
                                   ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire accepte,
                                   byte[] contenu) {
                    verses.put(accepte.decision().orElseThrow().piece(), accepte);
                }
            };
            ca.vinaitsolution.telesoin.domain.antivirus.AnalyseurDeFichiers analyseur = (nom, contenu) ->
                    new ca.vinaitsolution.telesoin.domain.antivirus.Analyse(verdict, "Aucun analyseur branché");
            recevoir = new PiecesDeposeesParLesPartenaires(monde.sources, depot,
                    new PiecesDeposeesParLesPartenaires.Reception(new ControleAntivirus(analyseur,
                            RegleDesFichiersNonAnalyses.ACCEPTER_EN_LE_SIGNALANT), dossier));
            recevoirSousRefus = new PiecesDeposeesParLesPartenaires(monde.sources, depot,
                    new PiecesDeposeesParLesPartenaires.Reception(new ControleAntivirus(analyseur,
                            RegleDesFichiersNonAnalyses.REFUSER), dossier));
        }

        @Test
        @DisplayName("ADR-0094 : une menace n'entre pas en quarantaine; un fichier non analysé non plus si la règle "
                + "refuse")
        void controleAntivirus() {
            String id = mandatDeLouise().identifiant().toString();
            assertThatThrownBy(() -> recevoirSousRefus.deposer(duPartenaire(JULIE), id, rapport()))
                    .isInstanceOf(FichierRefuseParLAntivirus.class).hasMessageContaining("n'a pas pu analyser");
            verdict = ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse.MENACE;
            assertThatThrownBy(() -> recevoir.deposer(duPartenaire(JULIE), id, rapport()))
                    .isInstanceOf(FichierRefuseParLAntivirus.class).hasMessageContaining("menace");
            assertThat(depots).isEmpty();
            assertThat(quarantaine).isEmpty();
            verdict = ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse.SAIN;
            assertThat(recevoirSousRefus.deposer(duPartenaire(JULIE), id, rapport()).getFirst().analyse())
                    .isEqualTo("SAIN");
        }

        private PiecesDeposeesParLesPartenaires.CommandeDepot rapport() {
            return new PiecesDeposeesParLesPartenaires.CommandeDepot("Rapport de visite", "../rapport.pdf",
                    "application/pdf", pdf);
        }

        @Test
        @DisplayName("ADR-0141 : sans la fonction « dépôt », rien ne se dépose; une catégorie non admise ne se verse pas")
        void reglesDuType() {
            String id = mandatDeLouise().identifiant().toString();
            String depose = recevoir.deposer(duPartenaire(JULIE), id, rapport()).getFirst().identifiant();
            monde.regler("EESAD", MondeDesPartenaires.sansPiecesDeposables(MondeDesPartenaires.reglesOuvertes(java.util.EnumSet.of(
                    ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail.MESSAGES))));

            assertThatThrownBy(() -> recevoir.deposer(duPartenaire(JULIE), id, rapport()))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("DEPOT_DE_PIECES");
            assertThatThrownBy(() -> recevoir.mesDepots(duPartenaire(JULIE))).isInstanceOf(AccesRefuse.class);
            assertThat(recevoir.duMandat(intervenante(), id).categories()).as("aucune catégorie admise").isEmpty();
            assertThatThrownBy(() -> recevoir.accepter(intervenante(), id, depose, documents))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'est pas admise");
            assertThat(verses).isEmpty();
        }

        @Test
        @DisplayName("le partenaire dépose en quarantaine; l'équipe télécharge, accepte (versée, non analysée), refuse")
        void deposerEtDecider() {
            String id = mandatDeLouise().identifiant().toString();
            assertThat(recevoir.mesDepots(duPartenaire(JULIE))).isEmpty();
            List<PiecesDeposeesParLesPartenaires.VueDepot> deposes = recevoir.deposer(duPartenaire(JULIE), id, rapport());
            assertThat(deposes).singleElement().satisfies(un -> {
                assertThat(un.etat()).isEqualTo("EN_QUARANTAINE");
                assertThat(un.nomDuFichier()).isEqualTo("rapport.pdf");
                assertThat(un.typeDuContenu()).isEqualTo("application/pdf");
                assertThat(un.analyse()).isEqualTo("NON_ANALYSE");
                assertThat(un.detailDeLAnalyse()).isEqualTo("Aucun analyseur branché");
                assertThat(un.empreinte()).hasSize(64);
                assertThat(un.deposePar()).isEqualTo(JULIE);
                assertThat(un.decidePar()).isNull();
            });
            assertThat(verses).as("rien n'entre seul au dossier").isEmpty();
            recevoir.deposer(duPartenaire(JULIE), id, rapport());

            PiecesDeposeesParLesPartenaires.VueDepotsDuMandat file = recevoir.duMandat(intervenante(), id);
            assertThat(file.depots()).hasSize(2);
            assertThat(file.categories()).extracting(c -> c.libelle()).containsExactly("Document clinique");
            String premier = file.depots().get(1).identifiant();
            String second = file.depots().get(0).identifiant();
            ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires.Contenu contenu = recevoir.telecharger(intervenante(), id, premier);
            assertThat(contenu.octets()).isEqualTo(pdf);
            assertThat(contenu.nomDuFichier()).isEqualTo("rapport.pdf");
            assertThat(contenu.typeDuContenu()).isEqualTo("application/pdf");

            PiecesDeposeesParLesPartenaires.VueAcceptation acceptation = recevoir.accepter(intervenante(), id, premier,
                    documents);
            assertThat(acceptation.analyse()).isEqualTo("NON_ANALYSE");
            assertThat(acceptation.precisionAuJournal()).contains("analyse antivirus : NON_ANALYSE")
                    .contains(acceptation.pieceAuDossier());
            assertThat(verses).containsKey(UUID.fromString(acceptation.pieceAuDossier()));
            assertThat(acceptation.file().depots().get(1).etat()).isEqualTo("ACCEPTEE");

            PiecesDeposeesParLesPartenaires.VueDepotsDuMandat apres = recevoir.refuser(intervenante(), id, second,
                    "Document illisible");
            assertThat(apres.depots().getFirst()).satisfies(un -> {
                assertThat(un.etat()).isEqualTo("REFUSEE");
                assertThat(un.motif()).isEqualTo("Document illisible");
                assertThat(un.decideLe()).isNotBlank();
            });
            assertThat(recevoir.mesDepots(duPartenaire(JULIE))).extracting(PiecesDeposeesParLesPartenaires.VueDepot::etat)
                    .containsExactly("REFUSEE", "ACCEPTEE");
            assertThatThrownBy(() -> recevoir.accepter(intervenante(), id, second, documents))
                    .hasMessageContaining("déjà");
        }

        @Test
        @DisplayName("refus : fichier non conforme, contenu altéré, menace, sans catégorie, rôle, consentement, fin")
        void refus() {
            String id = mandatDeLouise().identifiant().toString();
            assertThatThrownBy(() -> recevoir.deposer(duPartenaire(JULIE), id, null)).hasMessageContaining("fichier");
            assertThatThrownBy(() -> recevoir.deposer(duPartenaire(JULIE), id,
                    new PiecesDeposeesParLesPartenaires.CommandeDepot("Rapport", "rapport.pdf", "application/pdf",
                            new byte[] {'M', 'Z', 0, 0}))).hasMessageContaining("PDF, JPEG et PNG");
            assertThatThrownBy(() -> recevoir.deposer(intervenante(), id, rapport())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> recevoir.duMandat(duPartenaire(JULIE), id)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> recevoir.telecharger(intervenante(), id, UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);

            String depose = recevoir.deposer(duPartenaire(JULIE), id, rapport()).getFirst().identifiant();
            assertThatThrownBy(() -> recevoir.accepter(intervenante(), id, depose, null))
                    .hasMessageContaining("catégorie");
            quarantaine.replaceAll((cle, contenu) -> new byte[] {1, 2, 3});
            assertThatThrownBy(() -> recevoir.telecharger(intervenante(), id, depose))
                    .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> recevoir.accepter(intervenante(), id, depose, documents))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(verses).isEmpty();
            assertThatThrownBy(() -> recevoir.refuser(intervenante(), id, depose, " "))
                    .hasMessageContaining("motif");

            verdict = ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse.MENACE;
            assertThatThrownBy(() -> recevoir.deposer(duPartenaire(JULIE), id, rapport()))
                    .as("ADR-0094 : une menace est refusée dès la réception").hasMessageContaining("menace");

            monde.consentementsEnVigueur = ConsentementsParFinaliteDEssai.refuse(
                    ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement.PARTENAIRES,
                    monde.louise);
            assertThatThrownBy(() -> recevoir.deposer(duPartenaire(JULIE), id, rapport()))
                    .isInstanceOf(ConsentementManquant.class);
            monde.suivi.terminer(intervenante(), id, "Fin des soins");
            assertThatThrownBy(() -> recevoir.deposer(duPartenaire(JULIE), id, rapport()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pris fin");
            assertThat(recevoir.refuser(intervenante(), id, depose, "Contenu altéré").depots().getFirst().etat())
                    .as("une pièce se refuse encore après la fin du mandat").isEqualTo("REFUSEE");
        }
    }
}
