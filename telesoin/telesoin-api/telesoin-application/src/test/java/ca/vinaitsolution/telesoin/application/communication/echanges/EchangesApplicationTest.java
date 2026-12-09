package ca.vinaitsolution.telesoin.application.communication.echanges;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus;
import ca.vinaitsolution.telesoin.application.antivirus.FichierRefuseParLAntivirus;
import ca.vinaitsolution.telesoin.application.cles.ChiffrerAuRepos;
import ca.vinaitsolution.telesoin.application.cles.GererLesCles;
import ca.vinaitsolution.telesoin.application.communication.echanges.GererLesGroupesDEchange.Invitation;
import ca.vinaitsolution.telesoin.application.communication.echanges.GererLesGroupesDEchange.NouveauGroupe;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.Envoi;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.FichierRecu;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAccesAppel;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAppelDeFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueDesDiscussions;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueDiscussion;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueDuFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueMessageDEchange;
import ca.vinaitsolution.telesoin.application.doubles.AnalyseurDeFichiersSimule;
import ca.vinaitsolution.telesoin.application.doubles.AppelsDeFilEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.EchangesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PartenairesDesEchangesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.PiecesDEchangeEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RegistreDesClesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ServiceDeClesEnMemoire;
import ca.vinaitsolution.telesoin.domain.antivirus.RegleDesFichiersNonAnalyses;
import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PartenairesDesEchanges.CompteDePartenaireAdmissible;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Échanges sécurisés entre intervenants et avec les partenaires (addenda 1, Q35; ADR-0182) : refus par défaut, fils
 * connus seulement, visibilité jugée une fois, gestion des groupes par leurs modérateurs, partenaire limité à son
 * groupe, pièces passées à l'antivirus avant toute écriture, appels de fil sous un jeton court.
 */
@DisplayName("Échanges entre intervenants et avec les partenaires (ADR-0182)")
class EchangesApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant T0 = Instant.parse("2027-03-10T14:00:00Z");
    private static final ContexteAutorisation GAGNON = intervenant("inf.gagnon");
    private static final ContexteAutorisation ROY = intervenant("inf.roy");
    private static final ContexteAutorisation TIERS = intervenant("inf.tiers");
    private static final ContexteAutorisation COTE = new ContexteAutorisation("pil.cote", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));
    private static final ContexteAutorisation JULIE = new ContexteAutorisation("eesad.julie", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PARTENAIRE));
    private static final ContexteAutorisation PAUL = new ContexteAutorisation("eesad.paul", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PARTENAIRE));
    private static final ContexteAutorisation PARC = new ContexteAutorisation("tech.parc", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PARC));
    private static final byte[] PDF = "%PDF-1.7\nCompte rendu de la plaie".getBytes(StandardCharsets.UTF_8);

    private final HorlogeDEssai horloge = new HorlogeDEssai();
    private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    private final PartenairesDesEchangesDEssai partenaires = new PartenairesDesEchangesDEssai()
            .avec(new CompteDePartenaireAdmissible("eesad.julie", new UUID(581, 1), "EÉSAD de la Côte"));
    private final EchangesEnMemoire echanges = new EchangesEnMemoire();
    private final AppelsDeFilEnMemoire appels = new AppelsDeFilEnMemoire();
    private final PiecesDEchangeEnMemoire entrepot = new PiecesDEchangeEnMemoire();
    private final ServiceDeClesEnMemoire cles = new ServiceDeClesEnMemoire();
    private final ChiffrerAuRepos chiffrement = new ChiffrerAuRepos(cles, new GererLesCles(cles,
            new RegistreDesClesEnMemoire(), horloge, UUID::randomUUID), new SecureRandom());
    private final SourcesDesEchanges sources = new SourcesDesEchanges(
            new SourcesDesEchanges.Depots(echanges, appels),
            new SourcesDesEchanges.Annuaire(organisation, comptes, EchangesApplicationTest::peutEchanger, partenaires),
            new SourcesDesEchanges.Pieces(entrepot, chiffrement, new ControleAntivirus(new AnalyseurDeFichiersSimule(),
                    RegleDesFichiersNonAnalyses.ACCEPTER_EN_LE_SIGNALANT)),
            new SourcesDesEchanges.Temps(horloge, UUID::randomUUID));
    private final ConsulterLesEchanges consulter = new ConsulterLesEchanges(sources);
    private final EchangerDansUnFil echanger = new EchangerDansUnFil(sources);
    private final GererLesGroupesDEchange gerer = new GererLesGroupesDEchange(sources);
    private final AppelerDansUnFil appeler = new AppelerDansUnFil(sources, new DepotsEnMemoire.JetonsMedia());
    private final Equipe sadEst = Equipe.constituer(new IdentifiantEquipe(new UUID(581, 10)), ICI, "CLSC", "SAD Est",
            Set.of("inf.gagnon", "inf.roy"));

    EchangesApplicationTest() {
        organisation.enregistrerEquipe(sadEst);
        Equipe ancienne = Equipe.constituer(new IdentifiantEquipe(new UUID(581, 11)), ICI, "CLSC", "Ancienne",
                Set.of("inf.roy"));
        ancienne.desactiver();
        organisation.enregistrerEquipe(ancienne);
        compte("inf.gagnon", "Marie Gagnon", Role.ROLE_TS_INTERVENANT);
        compte("inf.roy", "Luc Roy", Role.ROLE_TS_INTERVENANT);
        compte("inf.tiers", "Ana Tiers", Role.ROLE_TS_INTERVENANT);
        compte("pil.cote", "Paul Côté", Role.ROLE_TS_PILOTAGE);
        compte("eesad.julie", "Julie Cyr", Role.ROLE_TS_PARTENAIRE);
        compte("louise", "Louise Tremblay", Role.ROLE_TS_USAGER);
        compte("proche.louise", "Proche de Louise Tremblay", Role.ROLE_TS_PROCHE);
        compte("tech.parc", "Technicien du parc", Role.ROLE_TS_PARC);
        CompteUtilisateur parti = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture("inf.parti", "inf.parti",
                ICI, "Ancien collègue", Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), T0);
        parti.desactiver();
        comptes.avec(parti);
    }

    /** La permission de départ : l'intervention, le pilotage et l'inscription échangent; personne d'autre. */
    private static boolean peutEchanger(ContexteAutorisation contexte, CompteUtilisateur compte) {
        return compte.roles().stream().anyMatch(Set.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION)::contains);
    }

    private static ContexteAutorisation intervenant(String compte) {
        return new ContexteAutorisation(compte, ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
    }

    private void compte(String identifiant, String nom, Role role) {
        comptes.avec(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, identifiant, ICI, nom,
                Set.of(role), "empreinte", false), T0));
    }

    private String filDEquipe(ContexteAutorisation contexte) {
        return consulter.discussions(contexte).discussions().stream()
                .filter(discussion -> discussion.nature().equals("EQUIPE")).findFirst().orElseThrow().identifiant();
    }

    private String comite() {
        return gerer.creer(COTE, new NouveauGroupe("Comité des plaies", List.of("inf.gagnon", "inf.roy",
                "pil.cote"))).fil();
    }

    private VueMessageDEchange ecrire(ContexteAutorisation contexte, String fil, String texte) {
        horloge.avancer(Duration.ofSeconds(1));
        return echanger.envoyer(contexte, fil, new Envoi(texte, null, null, null));
    }

    private static Envoi avecFichiers(String texte, FichierRecu... fichiers) {
        return new Envoi(texte, null, "  ", List.of(fichiers));
    }

    @Nested
    @DisplayName("Refus par défaut")
    class Refus {

        @Test
        @DisplayName("sans la permission d'échanger ni portail partenaire : interdit")
        void sansPermission() {
            assertThatThrownBy(() -> consulter.discussions(PARC)).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("communication.echanges.participer");
        }

        @Test
        @DisplayName("une personne d'un partenaire sans rattachement actif : interdit")
        void partenaireSansRattachement() {
            assertThatThrownBy(() -> consulter.discussions(PAUL)).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("aucun partenaire actif");
        }

        @Test
        @DisplayName("un partenaire n'ouvre ni annuaire, ni fil à deux, ni groupe; il ne voit aucun groupe d'équipe")
        void partenaireLimite() {
            VueDesDiscussions siennes = consulter.discussions(JULIE);

            assertThat(siennes.discussions()).isEmpty();
            assertThat(siennes.peutCreerUnGroupe()).isFalse();
            assertThat(siennes.peutEcrireADeux()).isFalse();
            assertThatThrownBy(() -> consulter.annuaire(JULIE)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.ouvrirADeux(JULIE, "inf.roy")).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.creer(JULIE, new NouveauGroupe("x", List.of())))
                    .isInstanceOf(AccesRefuse.class);
            String equipe = filDEquipe(GAGNON);
            assertThatThrownBy(() -> consulter.fil(JULIE, equipe)).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("un fil où l'on ne participe pas, ou un identifiant mal formé : introuvable")
        void introuvable() {
            String equipe = filDEquipe(GAGNON);

            assertThatThrownBy(() -> consulter.fil(TIERS, equipe)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.fil(GAGNON, "pas-un-uuid")).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.fil(GAGNON, null)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.fil(GAGNON, UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Groupe d'équipe")
    class GroupeDEquipe {

        @Test
        @DisplayName("ouvert à sa première lecture, une seule fois; ses membres suivent l'équipe active")
        void ouvert() {
            VueDesDiscussions premiere = consulter.discussions(ROY);
            consulter.discussions(GAGNON);

            assertThat(premiere.discussions()).extracting(VueDiscussion::nom).containsExactly("SAD Est");
            assertThat(premiere.peutCreerUnGroupe()).isFalse();
            assertThat(premiere.peutEcrireADeux()).isTrue();
            assertThat(premiere.precisionAuJournal()).isEqualTo("discussions : 1");
            assertThat(consulter.discussions(ROY).discussions().get(0).identifiant())
                    .isEqualTo(premiere.discussions().get(0).identifiant());
            assertThat(consulter.discussions(TIERS).discussions()).isEmpty();
            VueDuFil fil = consulter.fil(ROY, filDEquipe(ROY));
            assertThat(fil.participants()).extracting(participant -> participant.nom())
                    .containsExactlyInAnyOrder("Marie Gagnon", "Luc Roy");
            assertThat(fil.droits().gerer()).isFalse();
            assertThat(fil.precisionAuJournal()).startsWith("fil ");
        }

        @Test
        @DisplayName("reçu à la relève, lu au marquage : l'auteur voit l'acheminement; ses propres messages ne comptent pas")
        void acheminement() {
            String fil = filDEquipe(ROY);
            VueMessageDEchange envoye = ecrire(ROY, fil, "Visite de Mme T. reportée à demain.");

            assertThat(envoye.acheminement().destinataires()).isOne();
            assertThat(envoye.precisionAuJournal()).contains(envoye.identifiant()).doesNotContain("Visite");
            assertThat(consulter.discussions(ROY).nonLus()).isZero();
            VueDesDiscussions chezGagnon = consulter.discussions(GAGNON);
            assertThat(chezGagnon.nonLus()).isOne();
            assertThat(chezGagnon.discussions().get(0).apercu()).isEqualTo("Visite de Mme T. reportée à demain.");
            assertThat(chezGagnon.discussions().get(0).dernierAuteur()).isEqualTo("Luc Roy");
            consulter.discussions(GAGNON);
            assertThat(consulter.fil(ROY, fil).messages().get(0).acheminement().recus()).isOne();
            assertThat(consulter.fil(GAGNON, fil).messages().get(0).acheminement()).as("pas à l'autre").isNull();
            echanger.marquerLu(GAGNON, fil);
            echanger.marquerLu(GAGNON, fil);
            assertThat(consulter.discussions(GAGNON).nonLus()).isZero();
            assertThat(consulter.fil(ROY, fil).messages().get(0).acheminement().lus()).isOne();
        }

        @Test
        @DisplayName("retiré de l'équipe, on ne connaît plus son groupe; une équipe désactivée n'a plus de membres")
        void sortie() {
            String fil = filDEquipe(ROY);
            sadEst.retirerUnMembre("inf.roy");
            organisation.enregistrerEquipe(sadEst);

            assertThatThrownBy(() -> consulter.fil(ROY, fil)).isInstanceOf(RessourceIntrouvable.class);
            sadEst.desactiver();
            organisation.enregistrerEquipe(sadEst);
            assertThatThrownBy(() -> consulter.fil(GAGNON, fil)).isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Groupe transverse")
    class GroupeTransverse {

        @Test
        @DisplayName("un responsable crée le groupe et le modère; un intervenant ne crée pas; un inconnu n'entre pas")
        void creation() {
            String fil = comite();
            VueDuFil vu = consulter.fil(COTE, fil);

            assertThat(vu.nature()).isEqualTo("TRANSVERSE");
            assertThat(vu.participants()).extracting(participant -> participant.compte())
                    .containsExactly("pil.cote", "inf.gagnon", "inf.roy");
            assertThat(vu.droits().gerer()).isTrue();
            assertThat(consulter.discussions(COTE).peutCreerUnGroupe()).isTrue();
            assertThat(consulter.discussions(ROY).discussions()).extracting(VueDiscussion::nature)
                    .contains("TRANSVERSE");
            assertThatThrownBy(() -> gerer.creer(GAGNON, new NouveauGroupe("x", List.of())))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.creer(COTE, new NouveauGroupe("x", List.of("inconnu"))))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.creer(COTE, new NouveauGroupe("x", List.of("inf.parti"))))
                    .as("compte désactivé").isInstanceOf(RessourceIntrouvable.class);
            assertThat(gerer.creer(COTE, new NouveauGroupe("Seul", null)).cree()).isTrue();
        }

        @Test
        @DisplayName("un partenaire n'entre que par l'invitation d'un modérateur, comme membre, et lit son groupe seul")
        void partenaire() {
            String fil = comite();

            assertThatThrownBy(() -> gerer.inviter(ROY, fil, new Invitation("eesad.julie", null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("modérateur");
            assertThatThrownBy(() -> gerer.inviter(COTE, fil, new Invitation("eesad.julie", "MODERATEUR")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne le modère pas");
            assertThat(gerer.inviter(COTE, fil, new Invitation(" eesad.julie ", "MEMBRE")).fil()).isEqualTo(fil);
            VueDuFil chezJulie = consulter.fil(JULIE, fil);
            assertThat(chezJulie.participants()).filteredOn(participant -> participant.compte().equals("eesad.julie"))
                    .singleElement().satisfies(participant -> {
                        assertThat(participant.partenaire()).isEqualTo("EÉSAD de la Côte");
                        assertThat(participant.nom()).isEqualTo("Julie Cyr");
                    });
            ecrire(JULIE, fil, "Passage de l'aide à 10 h confirmé.");
            assertThat(consulter.discussions(JULIE).discussions()).extracting(VueDiscussion::identifiant)
                    .containsExactly(fil);
            partenaires.retirer("eesad.julie");
            assertThatThrownBy(() -> consulter.fil(JULIE, fil)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("inviter : un collègue actif ou un compte de partenaire; un rôle connu; jamais deux fois")
        void inviter() {
            String fil = comite();

            assertThatThrownBy(() -> gerer.inviter(COTE, fil, new Invitation("inconnu", null)))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.inviter(COTE, fil, new Invitation(null, null)))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.inviter(COTE, fil, new Invitation("inf.tiers", "CHEF")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Rôle inconnu");
            gerer.inviter(COTE, fil, new Invitation("inf.tiers", " "));
            assertThatThrownBy(() -> gerer.inviter(COTE, fil, new Invitation("inf.tiers", null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà");
        }

        @Test
        @DisplayName("nommer un modérateur, quitter, retirer, archiver : chaque geste rangé")
        void composer() {
            String fil = comite();
            gerer.inviter(COTE, fil, new Invitation("eesad.julie", null));

            horloge.avancer(Duration.ofSeconds(5));
            gerer.changerLeRole(COTE, fil, new Invitation("inf.roy", "MODERATEUR"));
            assertThat(consulter.fil(ROY, fil).droits().gerer()).isTrue();
            horloge.avancer(Duration.ofSeconds(5));
            gerer.retirer(ROY, fil, "eesad.julie");
            horloge.avancer(Duration.ofSeconds(1));
            assertThat(consulter.fil(COTE, fil).participants()).filteredOn(p -> p.compte().equals("eesad.julie"))
                    .singleElement().extracting(p -> p.actif()).isEqualTo(false);
            horloge.avancer(Duration.ofSeconds(5));
            gerer.retirer(GAGNON, fil, "inf.gagnon");
            horloge.avancer(Duration.ofSeconds(1));
            assertThat(consulter.fil(GAGNON, fil).droits().ecrire()).as("relit sa part, n'écrit plus").isFalse();
            gerer.archiver(COTE, fil);
            assertThat(consulter.fil(COTE, fil).archive()).isTrue();
            assertThatThrownBy(() -> ecrire(COTE, fil, "Encore")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("archivé");
        }
    }

    @Nested
    @DisplayName("Messages")
    class Messages {

        @Test
        @DisplayName("une réponse privée ne se lit que de son destinataire et de son auteur; elle répond au fil")
        void reponsePrivee() {
            String fil = comite();
            VueMessageDEchange question = ecrire(GAGNON, fil, "Qui passe chez Mme T. ?");
            horloge.avancer(Duration.ofSeconds(1));
            VueMessageDEchange prive = echanger.envoyer(ROY, fil, new Envoi("Moi, mais je préfère en parler.", "inf.gagnon",
                    question.identifiant(), List.of()));

            assertThat(prive.destination().nomPriveA()).isEqualTo("Marie Gagnon");
            assertThat(prive.destination().repondA()).isEqualTo(question.identifiant());
            assertThat(consulter.fil(GAGNON, fil).messages()).hasSize(2);
            assertThat(consulter.fil(COTE, fil).messages()).extracting(VueMessageDEchange::texte)
                    .containsExactly("Qui passe chez Mme T. ?");
            assertThatThrownBy(() -> echanger.envoyer(ROY, fil, new Envoi("x", null, "pas-un-uuid", null)))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("l'auteur modifie, versions gardées; supprimer garde la place; un modérateur supprime aussi")
        void cycleDeVie() {
            String fil = comite();
            VueMessageDEchange message = ecrire(ROY, fil, "Visite à 10 h");
            VueMessageDEchange autre = ecrire(GAGNON, fil, "Hors sujet");

            VueMessageDEchange modifie = echanger.modifier(ROY, fil, message.identifiant(), "Visite à 11 h");
            assertThat(modifie.texte()).isEqualTo("Visite à 11 h");
            assertThat(modifie.modification().modifie()).isTrue();
            assertThat(modifie.modification().versions()).isEqualTo(2);
            assertThatThrownBy(() -> echanger.modifier(GAGNON, fil, message.identifiant(), "x"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> echanger.supprimer(GAGNON, fil, message.identifiant()))
                    .isInstanceOf(RegleMetierViolee.class);
            VueMessageDEchange supprime = echanger.supprimer(COTE, fil, autre.identifiant());
            assertThat(supprime.texte()).isNull();
            assertThat(supprime.modification().supprime()).isTrue();
            assertThat(supprime.modification().nomSupprimePar()).isEqualTo("Paul Côté");
            assertThat(supprime.modification().modifie()).isFalse();
            assertThat(echanger.supprimer(ROY, fil, message.identifiant()).pieces()).isEmpty();
            assertThat(consulter.fil(GAGNON, fil).messages()).hasSize(2);
        }

        @Test
        @DisplayName("les réactions se basculent; un code inconnu ou un message supprimé sont refusés")
        void reactions() {
            String fil = comite();
            VueMessageDEchange message = ecrire(ROY, fil, "Pansement refait.");

            assertThat(echanger.reagir(GAGNON, fil, message.identifiant(), "merci").reactions())
                    .singleElement().satisfies(reaction -> {
                        assertThat(reaction.reaction()).isEqualTo("merci");
                        assertThat(reaction.parMoi()).isTrue();
                    });
            horloge.avancer(Duration.ofSeconds(1));
            assertThat(echanger.reagir(GAGNON, fil, message.identifiant(), "merci").reactions()).isEmpty();
            assertThatThrownBy(() -> echanger.reagir(GAGNON, fil, message.identifiant(), "coeur"))
                    .isInstanceOf(RegleMetierViolee.class);
            echanger.supprimer(ROY, fil, message.identifiant());
            assertThatThrownBy(() -> echanger.reagir(GAGNON, fil, message.identifiant(), "fait"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Ce message est supprimé.");
        }

        @Test
        @DisplayName("un message d'un autre fil, ou inconnu, est introuvable")
        void messageIntrouvable() {
            String comite = comite();
            String equipe = filDEquipe(ROY);
            VueMessageDEchange ailleurs = ecrire(ROY, equipe, "Dans l'équipe");

            assertThatThrownBy(() -> echanger.modifier(ROY, comite, ailleurs.identifiant(), "x"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> echanger.supprimer(ROY, comite, UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("la recherche ne rend que ce qui est lisible, accents ignorés; trop courte, elle est refusée")
        void recherche() {
            String fil = comite();
            ecrire(GAGNON, fil, "Réunion d'équipe à 9 h");
            horloge.avancer(Duration.ofSeconds(1));
            echanger.envoyer(GAGNON, fil, new Envoi("Équipe : privé", "inf.roy", null, List.of()));
            ecrire(GAGNON, fil, "Autre chose");

            assertThat(consulter.rechercher(COTE, "EQUIPE")).extracting(trouvaille -> trouvaille.apercu())
                    .containsExactly("Réunion d'équipe à 9 h");
            assertThat(consulter.rechercher(ROY, "equipe")).hasSize(2);
            assertThatThrownBy(() -> consulter.rechercher(ROY, " é ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> consulter.rechercher(ROY, null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Pièces")
    class Pieces {

        @Test
        @DisplayName("analysée, chiffrée par établissement, relue sous la règle du message, revérifiée")
        void deposee() {
            String fil = comite();
            VueMessageDEchange message = echanger.envoyer(ROY, fil, avecFichiers("", new FichierRecu("plaie.pdf", PDF)));
            String piece = message.pieces().get(0).identifiant();

            assertThat(message.pieces().get(0).analyse()).isEqualTo("SAIN");
            assertThat(entrepot.nombre()).isOne();
            assertThat(entrepot.lire(ICI, UUID.fromString(piece))).isNotEqualTo(PDF);
            assertThat(consulter.piece(GAGNON, fil, piece).octets()).isEqualTo(PDF);
            assertThat(consulter.piece(GAGNON, fil, piece).typeDuContenu()).isEqualTo("application/pdf");
            assertThatThrownBy(() -> consulter.piece(TIERS, fil, piece)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.piece(GAGNON, fil, UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            entrepot.alterer(ICI, UUID.fromString(piece), chiffrement.chiffrer(ICI, "autre".getBytes()));
            assertThatThrownBy(() -> consulter.piece(GAGNON, fil, piece)).isInstanceOf(IllegalStateException.class);
            echanger.supprimer(ROY, fil, message.identifiant());
            assertThatThrownBy(() -> consulter.piece(GAGNON, fil, piece)).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("une pièce infectée, illisible, vide ou de trop : rien n'est écrit")
        void refusees() {
            String fil = comite();

            assertThatThrownBy(() -> echanger.envoyer(ROY, fil, avecFichiers("Voir pièce", new FichierRecu("a.pdf",
                    PDF), new FichierRecu("b.pdf", AnalyseurDeFichiersSimule.pdfInfecte()))))
                    .isInstanceOf(FichierRefuseParLAntivirus.class);
            assertThatThrownBy(() -> echanger.envoyer(ROY, fil, avecFichiers("x", new FichierRecu("a.exe",
                    new byte[]{'M', 'Z', 0})))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Format de fichier non reconnu");
            assertThatThrownBy(() -> echanger.envoyer(ROY, fil, avecFichiers("x", new FichierRecu("vide", null))))
                    .isInstanceOf(RegleMetierViolee.class);
            FichierRecu[] six = Collections.nCopies(6, new FichierRecu("a.pdf", PDF)).toArray(FichierRecu[]::new);
            assertThatThrownBy(() -> echanger.envoyer(ROY, fil, avecFichiers("x", six)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Un message porte au plus 5 pièces.");
            assertThat(entrepot.nombre()).isZero();
            assertThat(consulter.fil(ROY, fil).messages()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Fil à deux et annuaire")
    class ADeux {

        @Test
        @DisplayName("un seul fil actif entre deux collègues, nommé par l'autre; archivé, un nouveau naît")
        void unique() {
            VuesDesEchanges.VueFilOuvert ouvert = gerer.ouvrirADeux(ROY, "inf.gagnon");

            assertThat(ouvert.cree()).isTrue();
            assertThat(ouvert.precisionAuJournal()).isEqualTo("fil " + ouvert.fil());
            assertThat(gerer.ouvrirADeux(GAGNON, "inf.roy")).isEqualTo(new VuesDesEchanges.VueFilOuvert(ouvert.fil(),
                    false));
            assertThat(consulter.fil(ROY, ouvert.fil()).nom()).isEqualTo("Marie Gagnon");
            assertThat(consulter.discussions(GAGNON).discussions()).extracting(VueDiscussion::nom).contains("Luc Roy");
            assertThatThrownBy(() -> gerer.ouvrirADeux(ROY, "eesad.julie")).as("un partenaire")
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.ouvrirADeux(ROY, "louise")).as("l'usager")
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.ouvrirADeux(ROY, "tech.parc")).as("qui n'échange pas")
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.ouvrirADeux(ROY, " inf.roy ")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Un fil à deux s'ouvre avec une autre personne que vous.");
            gerer.archiver(ROY, ouvert.fil());
            assertThat(gerer.ouvrirADeux(ROY, "inf.gagnon").cree()).isTrue();
        }

        @Test
        @DisplayName("l'annuaire : collègues actifs qui échangent, sans soi ni partenaires; partenaires actifs à part")
        void annuaire() {
            VuesDesEchanges.VueAnnuaireDesEchanges annuaire = consulter.annuaire(ROY);

            assertThat(annuaire.collegues()).extracting(personne -> personne.compte())
                    .as("ni l'usager, ni son proche, ni le parc, qui n'entrent pas aux échanges")
                    .containsExactly("inf.tiers", "inf.gagnon", "pil.cote");
            assertThat(annuaire.partenaires()).singleElement().satisfies(personne -> {
                assertThat(personne.nom()).isEqualTo("Julie Cyr");
                assertThat(personne.partenaire()).isEqualTo("EÉSAD de la Côte");
            });
        }
    }

    @Nested
    @DisplayName("Appels de fil")
    class Appels {

        @Test
        @DisplayName("lancé depuis le fil sous un jeton court de sa salle; il sonne aux autres; le dernier qui part termine")
        void conversation() {
            String fil = filDEquipe(GAGNON);
            VueAccesAppel acces = appeler.lancer(GAGNON, fil, true);
            String appel = acces.appel().identifiant();

            assertThat(acces.jeton().nomDeSalle()).isEqualTo("echange-" + appel);
            assertThat(acces.precisionAuJournal()).contains(appel);
            assertThatThrownBy(() -> appeler.lancer(ROY, fil, false)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("rejoignez-le");
            assertThat(appeler.entrants(ROY)).singleElement().extracting(VueAppelDeFil::entrant).isEqualTo(true);
            assertThat(appeler.entrants(TIERS)).isEmpty();
            assertThat(consulter.discussions(ROY).discussions().get(0).appelEnCours()).isTrue();
            assertThat(consulter.fil(ROY, fil).appel().monEtat()).isEqualTo("INVITE");
            horloge.avancer(Duration.ofSeconds(10));
            assertThat(appeler.rejoindre(ROY, fil, appel).appel().etat()).isEqualTo("EN_COURS");
            horloge.avancer(Duration.ofSeconds(60));
            appeler.quitter(ROY, fil, appel);
            VueAppelDeFil fini = appeler.quitter(GAGNON, fil, appel);
            assertThat(fini.etat()).isEqualTo("TERMINE");
            assertThat(consulter.fil(ROY, fil).appel()).isNull();
        }

        @Test
        @DisplayName("laisser sonner; une sonnerie sans réponse expire et se range « manquée »")
        void manque() {
            String fil = filDEquipe(GAGNON);
            String appel = appeler.lancer(GAGNON, fil, false).appel().identifiant();

            assertThat(appeler.ignorer(ROY, fil, appel).monEtat()).isEqualTo("IGNORE");
            horloge.avancer(AppelDeFil.DELAI_DE_SONNERIE);
            assertThat(consulter.discussions(ROY).discussions().get(0).appelEnCours()).isFalse();
            assertThat(appeler.entrants(ROY)).isEmpty();
            assertThat(appels.appel(GAGNON, UUID.fromString(appel)).orElseThrow().etat().name()).isEqualTo("MANQUE");
            String autre = appeler.lancer(GAGNON, fil, false).appel().identifiant();
            horloge.avancer(AppelDeFil.DELAI_DE_SONNERIE);
            assertThatThrownBy(() -> appeler.rejoindre(ROY, fil, autre)).isInstanceOf(RegleMetierViolee.class);
            assertThat(appels.appel(GAGNON, UUID.fromString(autre)).orElseThrow().etat().name()).isEqualTo("MANQUE");
            String troisieme = appeler.lancer(GAGNON, fil, false).appel().identifiant();
            horloge.avancer(AppelDeFil.DELAI_DE_SONNERIE);
            assertThat(appeler.lancer(GAGNON, fil, false).appel().identifiant()).as("la sonnerie expirée libère le fil")
                    .isNotEqualTo(troisieme);
        }

        @Test
        @DisplayName("un appel hors du fil, inconnu ou où l'on n'est pas invité : introuvable")
        void introuvable() {
            String equipe = filDEquipe(GAGNON);
            String comite = comite();
            String appel = appeler.lancer(GAGNON, equipe, false).appel().identifiant();

            assertThatThrownBy(() -> appeler.rejoindre(ROY, comite, appel)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> appeler.rejoindre(ROY, equipe, UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            gerer.inviter(COTE, comite, new Invitation("inf.tiers", null));
            String duComite = appeler.lancer(GAGNON, comite, false).appel().identifiant();
            horloge.avancer(Duration.ofSeconds(1));
            gerer.retirer(ROY, comite, "inf.roy");
            horloge.avancer(Duration.ofSeconds(1));
            assertThatThrownBy(() -> appeler.rejoindre(ROY, comite, duComite)).as("parti du groupe")
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    /** Une horloge que l'essai fait avancer. */
    static final class HorlogeDEssai extends Clock {

        private Instant maintenant = T0;

        void avancer(Duration duree) {
            maintenant = maintenant.plus(duree);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return maintenant;
        }
    }
}
