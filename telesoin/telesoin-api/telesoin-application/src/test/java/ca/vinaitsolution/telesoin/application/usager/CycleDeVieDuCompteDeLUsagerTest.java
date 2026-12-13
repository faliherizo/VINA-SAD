package ca.vinaitsolution.telesoin.application.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.AILLEURS;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DemandesDAccesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNonVerifiee;
import ca.vinaitsolution.telesoin.domain.identite.ModeDeVerificationDIdentite;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperationAbsentes;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteurAbsent;
import ca.vinaitsolution.telesoin.domain.identite.SeuilsDeVerrouillage;
import ca.vinaitsolution.telesoin.domain.identite.SuspensionDeCompte;
import ca.vinaitsolution.telesoin.domain.identite.VerificationDIdentite;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.usager.ActivationRefusee;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.CompteDUsagerIntrouvable;
import ca.vinaitsolution.telesoin.domain.usager.CompteDUsagerSuspendu;
import ca.vinaitsolution.telesoin.domain.usager.DelaiDeSuspensionApresLeSuivi;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesDejaTraitee;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLaDemandeDAcces;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.OrigineDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PortailNonConsenti;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseNonAboutie;
import ca.vinaitsolution.telesoin.domain.usager.SuiviDeLaFiche;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Cycle de vie du compte de l'usager (US-645, ADR-0244)")
class CycleDeVieDuCompteDeLUsagerTest {

    private static final LocalDate NAISSANCE = LocalDate.of(1948, 5, 31);
    private static final String COMPTE = "u7kq-3mpx-9w";
    private static final String NOUVEAU = "un nouveau mot de passe assez long";
    private static final ContexteAutorisation INFIRMIERE = personnel(Role.ROLE_TS_INTERVENANT);

    private final PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();

    /** Le lien et le code d'une invitation remise en personne. */
    private record Recue(String jeton, String code) {

        static Recue de(InviterAuPortail.InvitationRemise remise) {
            return new Recue(remise.lienDActivation().substring(InviterAuPortail.ADRESSE_D_ACTIVATION.length()),
                    remise.codeDeRemise());
        }
    }

    private Recue reemettre() {
        return Recue.de(banc.inviter.reemettreALUsager(INFIRMIERE, banc.rita, CommandeDeRemise.EN_PERSONNE));
    }

    private ActiverLeCompteDuPortail.CompteActive activer(Recue recue) {
        return banc.activer.activer(new ActiverLeCompteDuPortail.Demande(recue.jeton(), recue.code(), NAISSANCE,
                NOUVEAU));
    }

    private CompteUtilisateur compte() {
        return banc.comptes.parIdentifiantDeConnexion(COMPTE).orElseThrow();
    }

    private List<InvitationAuPortailDeLUsager> invitations() {
        return banc.invitations.contenu;
    }

    private EtatDeLInvitation etat(InvitationAuPortailDeLUsager invitation) {
        return invitation.etatA(banc.maintenant.get());
    }

    private void ritaAvecSonCompte() {
        banc.declarerLePortail(banc.rita, Nature.ACCORD);
        banc.ouvrirLeCompteDeLUsager(banc.rita);
    }

    private void suspendre(MotifDeSuspension motif, UUID cause) {
        banc.suspendre.suspendre(ContexteAutorisation.systeme(ICI), banc.rita, motif, cause);
    }

    @Nested
    @DisplayName("réémission par le personnel")
    class Reemission {

        @Test
        @DisplayName("l'invitation active est révoquée par qui réémet, une nouvelle part; la réémission est permise")
        void revoqueLaPrecedente() {
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            banc.inviter.inviterLUsager(INFIRMIERE, banc.rita, CommandeDeRemise.EN_PERSONNE);
            assertThatThrownBy(() -> banc.inviter.inviterLUsager(INFIRMIERE, banc.rita, CommandeDeRemise.EN_PERSONNE))
                    .as("inviter une seconde fois reste refusé").isInstanceOf(RuntimeException.class);

            InviterAuPortail.InvitationRemise remise = banc.inviter.reemettreALUsager(INFIRMIERE, banc.rita,
                    CommandeDeRemise.EN_PERSONNE);

            assertThat(invitations()).hasSize(2);
            InvitationAuPortailDeLUsager precedente = invitations().getFirst();
            assertThat(etat(precedente)).isEqualTo(EtatDeLInvitation.REVOQUEE);
            assertThat(precedente.cycle().revoqueePar()).isEqualTo("inf.julie");
            assertThat(etat(invitations().getLast())).isEqualTo(EtatDeLInvitation.ACTIVE);
            assertThat(remise.codeDeRemise()).isNotBlank();
            assertThat(remise.invitation().nature()).isEqualTo(NatureDInvitation.USAGER);
        }

        @Test
        @DisplayName("les invitations de proches ne sont pas révoquées par la réémission de l'usager")
        void prochesIntacts() {
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            banc.inviter.inviterUnProche(personnel(Role.ROLE_TS_INTERVENANT), banc.rita,
                    new InviterAuPortail.CommandeProche("Hélène Côté", true, false, false), CommandeDeRemise.EN_PERSONNE);

            reemettre();

            assertThat(etat(invitations().getFirst())).isEqualTo(EtatDeLInvitation.ACTIVE);
        }

        @Test
        @DisplayName("un envoi qui échoue laisse la précédente active et n'enregistre rien")
        void envoiEnEchec() {
            IdentifiantUsager rita = banc.inscrireAvecCoordonnees(null, "rita@exemple.invalid");
            banc.declarerLePortail(rita, Nature.ACCORD);
            banc.inviter.inviterLUsager(INFIRMIERE, rita, CommandeDeRemise.EN_PERSONNE);
            banc.courriels.enPanne.set(true);

            assertThatThrownBy(() -> banc.inviter.reemettreALUsager(INFIRMIERE, rita, new CommandeDeRemise(
                    new RemiseDeLInvitation(CanalDeRemise.COURRIEL, CanalDeRemise.LETTRE), LangueDeLInvitation.FRANCAIS)))
                    .isInstanceOf(RemiseNonAboutie.class);
            assertThat(invitations()).hasSize(1);
            assertThat(etat(invitations().getFirst())).isEqualTo(EtatDeLInvitation.ACTIVE);
        }

        @Test
        @DisplayName("refusée sans permission, sans accord « portail », ou si le compte est suspendu")
        void refus() {
            assertThatThrownBy(() -> banc.inviter.reemettreALUsager(personnel(Role.ROLE_TS_PILOTAGE), banc.rita,
                    CommandeDeRemise.EN_PERSONNE)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.inviter.reemettreALUsager(INFIRMIERE, banc.rita,
                    CommandeDeRemise.EN_PERSONNE)).isInstanceOf(PortailNonConsenti.class);
            ritaAvecSonCompte();
            suspendre(MotifDeSuspension.DECES, new UUID(0xDEC, 1));
            assertThatThrownBy(() -> reemettre()).isInstanceOf(CompteDUsagerSuspendu.class);
            assertThatThrownBy(() -> banc.inviter.inviterLUsager(INFIRMIERE, banc.rita, CommandeDeRemise.EN_PERSONNE))
                    .as("une invitation ne rouvre pas non plus un compte suspendu")
                    .isInstanceOf(CompteDUsagerSuspendu.class);
            assertThat(invitations()).isEmpty();
        }
    }

    @Nested
    @DisplayName("activation d'une invitation réémise : le mot de passe oublié")
    class Reprise {

        @Test
        @DisplayName("le compte existant est repris : même identifiant, nouveau mot de passe, déverrouillé, aucun second")
        void compteRepris() {
            ritaAvecSonCompte();
            CompteUtilisateur verrouille = compte();
            for (int essai = 0; essai < 3; essai++) {
                verrouille.constaterUnEchec(banc.maintenant.get(), new SeuilsDeVerrouillage(3, Duration.ofMinutes(15)));
            }
            banc.comptes.enregistrer(verrouille);
            assertThat(compte().estVerrouilleA(banc.maintenant.get())).isTrue();

            ActiverLeCompteDuPortail.CompteActive active = activer(reemettre());

            assertThat(active.identifiant()).isEqualTo(COMPTE);
            assertThat(active.secondFacteurInscrit()).isFalse();
            assertThat(compte().empreinteMotDePasse()).isEqualTo("empreinte:" + NOUVEAU);
            assertThat(compte().estVerrouilleA(banc.maintenant.get())).isFalse();
            assertThat(banc.comptes.deLEtablissement(INFIRMIERE, ICI).stream()
                    .filter(compte -> compte.roles().contains(Role.ROLE_TS_USAGER))).hasSize(1);
            assertThat(invitations().getLast().activation().compteOuvert()).isEqualTo(COMPTE);
            assertThat(banc.authentifications).containsExactly("réussite " + COMPTE + " : activation");
        }

        @Test
        @DisplayName("le second facteur imposé à l'ouverture le reste; déjà inscrit, rien n'est à enrôler")
        void secondFacteurGarde() {
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            banc.secondFacteurImpose.set(true);
            ActiverLeCompteDuPortail.CompteActive ouvert = activer(Recue.de(banc.inviter.inviterLUsager(INFIRMIERE,
                    banc.rita, CommandeDeRemise.EN_PERSONNE)));
            banc.secondFacteurImpose.set(false);
            banc.facteurs.actif(ouvert.identifiant());

            ActiverLeCompteDuPortail.CompteActive repris = activer(reemettre());

            assertThat(repris.identifiant()).isEqualTo(ouvert.identifiant());
            assertThat(repris.secondFacteurImpose()).isTrue();
            assertThat(repris.secondFacteurInscrit()).isTrue();
            assertThat(invitations().getLast().activation().secondFacteurImpose()).isTrue();
        }

        @Test
        @DisplayName("le compte suspendu entre la réémission et l'activation : refus indifférencié, rien de consommé")
        void suspenduEntreTemps() {
            ritaAvecSonCompte();
            Recue recue = reemettre();
            CompteUtilisateur compte = compte();
            compte.desactiver();
            banc.comptes.enregistrer(compte);

            assertThatThrownBy(() -> activer(recue)).isInstanceOf(ActivationRefusee.class);
            assertThat(etat(invitations().getLast())).isEqualTo(EtatDeLInvitation.ACTIVE);
            assertThat(invitations().getLast().activation().echecs()).isZero();
            assertThat(banc.authentifications.getLast()).contains("compte de l'usager suspendu");
        }

        @Test
        @DisplayName("la reprise directe d'un compte qui n'est plus actif, ou d'une autre fiche, est refusée")
        void repriseRefusee() {
            ritaAvecSonCompte();
            reemettre();
            InvitationAuPortailDeLUsager invitation = invitations().getLast();
            ContexteAutorisation titulaire = new ContexteAutorisation(COMPTE, ICI, Set.of(),
                    Set.of(Role.ROLE_TS_USAGER));
            OuvrirLeCompteInvite.Ouverture ouverture = new OuvrirLeCompteInvite.Ouverture(invitation, "Rita", NOUVEAU,
                    false);
            IdentifiantUsager autre = new IdentifiantUsager(new UUID(0x645, 99));

            assertThatThrownBy(() -> banc.reprise.reprendre(titulaire, autre, ouverture, false))
                    .isInstanceOf(CompteDUsagerSuspendu.class);
            assertThat(ouverture.toString()).doesNotContain(NOUVEAU);
        }
    }

    @Nested
    @DisplayName("compte au dossier")
    class CompteAuDossier {

        @Test
        @DisplayName("sans compte : nul; avec : identifiant, actif, second facteur et questions")
        void vue() {
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            assertThat(banc.consulter.consulter(INFIRMIERE, banc.rita).compte()).isNull();

            banc.ouvrirLeCompteDeLUsager(banc.rita);
            banc.facteurs.actif(COMPTE);
            definirLesQuestions();

            LireLeCompteDuPortail.VueCompteDuPortail vue = banc.consulter.consulter(INFIRMIERE, banc.rita).compte();
            assertThat(vue).isEqualTo(new LireLeCompteDuPortail.VueCompteDuPortail(COMPTE, true, true, true, null));
        }

        @Test
        @DisplayName("suspendu : le motif et le début de la suspension en vigueur")
        void suspendu() {
            ritaAvecSonCompte();
            suspendre(MotifDeSuspension.DECES, new UUID(0xDEC, 1));

            LireLeCompteDuPortail.VueCompteDuPortail vue = banc.consulter.consulter(INFIRMIERE, banc.rita).compte();
            assertThat(vue.actif()).isFalse();
            assertThat(vue.secondFacteurConfigure()).isFalse();
            assertThat(vue.questionsDefinies()).isFalse();
            assertThat(vue.suspension()).isEqualTo(new LireLeCompteDuPortail.VueSuspension("DECES",
                    PortailDeLUsagerDEssai.DEBUT));
        }
    }

    private void definirLesQuestions() {
        banc.questions.enregistrer(QuestionsDeRecuperation.definir(COMPTE, List.of(
                new QuestionsDeRecuperation.Redaction("Ma première école ?", "Saint-Roch"),
                new QuestionsDeRecuperation.Redaction("Mon premier chien ?", "Pistache"),
                new QuestionsDeRecuperation.Redaction("Ma rue d'enfance ?", "Des Érables")),
                PortailDeLUsagerDEssai.EMPREINTES));
        banc.questions.enregistrements = 0;
    }

    @Nested
    @DisplayName("réinitialisation du second facteur")
    class Reinitialisation {

        private static final VerificationDIdentite EN_PERSONNE = new VerificationDIdentite(
                ModeDeVerificationDIdentite.EN_PERSONNE, true, null);

        @Test
        @DisplayName("en personne, pièce attestée : le second facteur est retiré, le mode va au journal")
        void enPersonne() {
            ritaAvecSonCompte();
            banc.facteurs.actif(COMPTE);

            ReinitialiserLeSecondFacteurDeLUsager.Reinitialisation faite = banc.reinitialiser.reinitialiser(INFIRMIERE,
                    banc.rita, EN_PERSONNE);

            assertThat(banc.facteurs.parCompte(COMPTE)).isEmpty();
            assertThat(faite.precisionAuJournal()).isEqualTo("vérification d'identité : EN_PERSONNE");
            assertThat(banc.questions.enregistrements).isZero();
        }

        @Test
        @DisplayName("par questions : les énoncés à poser, puis toutes justes, retiré; une fausse, gardé et comptée")
        void parQuestions() {
            ritaAvecSonCompte();
            banc.facteurs.actif(COMPTE);
            definirLesQuestions();

            assertThat(banc.reinitialiser.enonces(INFIRMIERE, banc.rita).enonces())
                    .containsExactly("Ma première école ?", "Mon premier chien ?", "Ma rue d'enfance ?");
            assertThatThrownBy(() -> banc.reinitialiser.reinitialiser(INFIRMIERE, banc.rita,
                    new VerificationDIdentite(ModeDeVerificationDIdentite.QUESTIONS_VERIFIEES, false,
                            List.of("Saint-Roch", "Caramel", "Des Érables")))).isInstanceOf(IdentiteNonVerifiee.class);
            assertThat(banc.facteurs.parCompte(COMPTE)).isPresent();
            assertThat(banc.questions.enregistrements).as("l'essai faux est écrit").isEqualTo(1);
            assertThat(banc.questions.parCompte(COMPTE).orElseThrow().echecsConsecutifs()).isEqualTo(1);

            banc.reinitialiser.reinitialiser(INFIRMIERE, banc.rita, new VerificationDIdentite(
                    ModeDeVerificationDIdentite.QUESTIONS_VERIFIEES, false,
                    List.of("saint-roch", "pistache", "des érables")));
            assertThat(banc.facteurs.parCompte(COMPTE)).isEmpty();
        }

        @Test
        @DisplayName("refusée : pièce non attestée, questions absentes, aucun second facteur")
        void refusees() {
            ritaAvecSonCompte();
            assertThatThrownBy(() -> banc.reinitialiser.reinitialiser(INFIRMIERE, banc.rita, EN_PERSONNE))
                    .isInstanceOf(SecondFacteurAbsent.class);
            banc.facteurs.actif(COMPTE);
            assertThatThrownBy(() -> banc.reinitialiser.reinitialiser(INFIRMIERE, banc.rita, new VerificationDIdentite(
                    ModeDeVerificationDIdentite.EN_PERSONNE, false, null))).isInstanceOf(IdentiteNonVerifiee.class);
            assertThatThrownBy(() -> banc.reinitialiser.reinitialiser(INFIRMIERE, banc.rita, new VerificationDIdentite(
                    ModeDeVerificationDIdentite.QUESTIONS_VERIFIEES, false, List.of("x"))))
                    .isInstanceOf(QuestionsDeRecuperationAbsentes.class);
            assertThatThrownBy(() -> banc.reinitialiser.enonces(INFIRMIERE, banc.rita))
                    .isInstanceOf(QuestionsDeRecuperationAbsentes.class);
            assertThat(banc.facteurs.parCompte(COMPTE)).isPresent();
        }

        @Test
        @DisplayName("sans compte, compte suspendu, sans permission ou d'un autre établissement : refusée")
        void gardes() {
            assertThatThrownBy(() -> banc.reinitialiser.reinitialiser(INFIRMIERE, banc.rita, EN_PERSONNE))
                    .isInstanceOf(CompteDUsagerIntrouvable.class);
            ritaAvecSonCompte();
            assertThatThrownBy(() -> banc.reinitialiser.reinitialiser(personnel(Role.ROLE_TS_PILOTAGE), banc.rita,
                    EN_PERSONNE)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.reinitialiser.reinitialiser(PortailDeLUsagerDEssai.personnelDAilleurs(),
                    banc.rita, EN_PERSONNE)).isInstanceOf(RessourceIntrouvable.class);
            suspendre(MotifDeSuspension.FIN_DU_SUIVI, new UUID(0xF1, 1));
            assertThatThrownBy(() -> banc.reinitialiser.reinitialiser(INFIRMIERE, banc.rita, EN_PERSONNE))
                    .isInstanceOf(CompteDUsagerSuspendu.class);
        }
    }

    @Nested
    @DisplayName("suspension et levée")
    class SuspensionEtLevee {

        @Test
        @DisplayName("au décès : compte désactivé, suspension typée, toutes les invitations actives révoquées")
        void deces() {
            ritaAvecSonCompte();
            banc.inviter.inviterUnProche(INFIRMIERE, banc.rita,
                    new InviterAuPortail.CommandeProche("Hélène Côté", true, false, false), CommandeDeRemise.EN_PERSONNE);
            reemettre();
            UUID changement = new UUID(0xDEC, 1);

            SuspendreLeCompteDeLUsager.Effet effet = banc.suspendre.suspendre(ContexteAutorisation.systeme(ICI),
                    banc.rita, MotifDeSuspension.DECES, changement);

            assertThat(effet).isEqualTo(new SuspendreLeCompteDeLUsager.Effet(MotifDeSuspension.DECES, true, 2));
            assertThat(effet.precisionAuJournal()).isEqualTo("motif : DECES, invitations révoquées : 2");
            assertThat(compte().estActif()).isFalse();
            assertThat(invitations()).allSatisfy(invitation -> {
                assertThat(etat(invitation)).isEqualTo(EtatDeLInvitation.REVOQUEE);
                assertThat(invitation.cycle().revoqueePar()).isEqualTo(SuspendreLeCompteDeLUsager
                        .REVOQUEE_PAR_LA_SUSPENSION);
            });
            SuspensionDeCompte suspension = banc.suspensions.contenu.getFirst();
            assertThat(List.of(suspension.compte(), suspension.motif(), suspension.cause()))
                    .containsExactly(COMPTE, MotifDeSuspension.DECES, changement);

            assertThat(banc.suspendre.suspendre(ContexteAutorisation.systeme(ICI), banc.rita, MotifDeSuspension.DECES,
                    changement).compteTouche()).as("rejoué : aucune seconde suspension").isFalse();
            assertThat(banc.suspensions.contenu).hasSize(1);
        }

        @Test
        @DisplayName("sans compte : seules les invitations sont révoquées, et le journal le dit")
        void sansCompte() {
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            reemettre();

            SuspendreLeCompteDeLUsager.Effet effet = banc.suspendre.suspendre(ContexteAutorisation.systeme(ICI),
                    banc.rita, MotifDeSuspension.DECES, new UUID(0xDEC, 1));

            assertThat(effet.precisionAuJournal()).isEqualTo("motif : DECES, aucun compte touché, invitations révoquées : 1");
            assertThat(banc.suspendre.lever(ContexteAutorisation.systeme(ICI), banc.rita, MotifDeSuspension.DECES,
                    Optional.empty())).isEqualTo(new SuspendreLeCompteDeLUsager.Effet(MotifDeSuspension.DECES, false, 0));
        }

        @Test
        @DisplayName("la levée par sa cause réactive; une autre suspension en vigueur tient le compte fermé")
        void lever() {
            ritaAvecSonCompte();
            UUID deces = new UUID(0xDEC, 1);
            suspendre(MotifDeSuspension.FIN_DU_SUIVI, new UUID(0xF1, 1));
            suspendre(MotifDeSuspension.DECES, deces);
            assertThat(banc.suspensions.contenu).hasSize(2);

            assertThat(banc.suspendre.lever(ContexteAutorisation.systeme(ICI), banc.rita, MotifDeSuspension.FIN_DU_SUIVI,
                    Optional.empty()).compteTouche()).as("le décès tient encore").isFalse();
            assertThat(compte().estActif()).isFalse();
            assertThat(banc.suspendre.lever(ContexteAutorisation.systeme(ICI), banc.rita, MotifDeSuspension.DECES,
                    Optional.of(new UUID(0xDEC, 2))).compteTouche()).as("une autre cause ne lève rien").isFalse();
            assertThat(banc.suspendre.lever(ContexteAutorisation.systeme(ICI), banc.rita, MotifDeSuspension.DECES,
                    Optional.of(deces)).compteTouche()).isTrue();
            assertThat(compte().estActif()).isTrue();
            assertThat(banc.suspensions.contenu).noneMatch(SuspensionDeCompte::estEnVigueur);
        }
    }

    @Nested
    @DisplayName("fin du suivi, hors requête")
    class FinDuSuivi {

        private final UUID episode = new UUID(0xE9, 1);

        private void closIlYA(Duration duree) {
            banc.suivis.put(banc.rita, new SuiviDeLaFiche(false, Optional.of(new SuiviDeLaFiche.Cloture(episode,
                    banc.maintenant.get().minus(duree)))));
        }

        @Test
        @DisplayName("clos depuis le délai : suspendu, cause l'épisode; rouvert : réactivé à la réinscription")
        void suspendreEtReactiver() {
            ritaAvecSonCompte();
            banc.delaiApresLeSuivi.set(new DelaiDeSuspensionApresLeSuivi(10));
            closIlYA(Duration.ofDays(9));
            assertThat(banc.finDesSuivis.traiter(ICI)).isEqualTo(new TraiterLaFinDesSuivis.Bilan(0, 0));

            closIlYA(Duration.ofDays(10));
            assertThat(banc.finDesSuivis.traiter(ICI)).isEqualTo(new TraiterLaFinDesSuivis.Bilan(1, 0));
            assertThat(compte().estActif()).isFalse();
            assertThat(banc.suspensions.contenu.getFirst().cause()).isEqualTo(episode);
            assertThat(banc.finDesSuivis.traiter(ICI)).as("rien de plus au passage suivant")
                    .isEqualTo(new TraiterLaFinDesSuivis.Bilan(0, 0));

            banc.suivis.put(banc.rita, new SuiviDeLaFiche(true, Optional.empty()));
            assertThat(banc.finDesSuivis.traiter(ICI)).isEqualTo(new TraiterLaFinDesSuivis.Bilan(0, 1));
            assertThat(compte().estActif()).isTrue();
        }

        @Test
        @DisplayName("le décès n'est pas levé par une réinscription; les comptes sans fiche ni ailleurs ne bougent pas")
        void horsDeRessort() {
            ritaAvecSonCompte();
            suspendre(MotifDeSuspension.DECES, new UUID(0xDEC, 1));
            banc.suivis.put(banc.rita, new SuiviDeLaFiche(true, Optional.empty()));
            banc.ouvrirUnCompte("louise.tremblay", "Louise Tremblay", Role.ROLE_TS_USAGER, true);

            assertThat(banc.finDesSuivis.traiter(ICI)).isEqualTo(new TraiterLaFinDesSuivis.Bilan(0, 0));
            assertThat(compte().estActif()).isFalse();
            assertThat(banc.finDesSuivis.traiter(AILLEURS)).isEqualTo(new TraiterLaFinDesSuivis.Bilan(0, 0));
        }

        @Test
        @DisplayName("un compte désactivé par l'administration, sans suspension, n'est pas réactivé")
        void desactiveParLAdministration() {
            banc.ouvrirLeCompteDeLUsager(banc.rita);
            CompteUtilisateur compte = compte();
            compte.desactiver();
            banc.comptes.enregistrer(compte);
            banc.suivis.put(banc.rita, new SuiviDeLaFiche(true, Optional.empty()));

            assertThat(banc.finDesSuivis.traiter(ICI)).isEqualTo(new TraiterLaFinDesSuivis.Bilan(0, 0));
            assertThat(compte().estActif()).isFalse();
        }
    }

    @Nested
    @DisplayName("« mot de passe oublié » par la demande d'accès")
    class MotDePasseOublie {

        private static final String COURRIEL = "rita@exemple.invalid";

        private final DemandesDAccesDEssai demandes = new DemandesDAccesDEssai();
        private final PortailDeLUsagerDEssai portail = demandes.portail;

        private IdentifiantUsager ritaAvecCompteEtCourriel() {
            IdentifiantUsager rita = demandes.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            portail.declarerLePortail(rita, Nature.ACCORD);
            portail.ouvrirLeCompteDeLUsager(rita);
            return rita;
        }

        private UUID deposer() {
            return demandes.deposer(ICI, DemandesDAccesDEssai.saisie("Rita", "Tremblay", COURRIEL,
                    LangueDeLInvitation.FRANCAIS));
        }

        @Test
        @DisplayName("libre-service désactivé (défaut) : la concordance n'envoie rien, la demande attend l'intervenante")
        void attendLIntervenante() {
            IdentifiantUsager rita = ritaAvecCompteEtCourriel();
            UUID demande = deposer();

            assertThat(demandes.traiter.traiter(ICI).acceptees()).isZero();
            assertThat(portail.courriels.remis).isEmpty();
            assertThat(demandes.lue(demande).suivi().etat()).isEqualTo(EtatDeLaDemandeDAcces.EN_ATTENTE);

            VueInvitation vue = demandes.gerer.accepter(INFIRMIERE, rita, demande);

            assertThat(vue.etat()).isEqualTo(EtatDeLInvitation.ACTIVE);
            assertThat(portail.courriels.remis).hasSize(1);
            assertThat(portail.invitations.contenu.getLast().origine()).isEqualTo(OrigineDeLInvitation.DEMANDE_DE_L_USAGER);
            assertThat(portail.declarations.deLUsager(ICI, rita)).as("l'accord n'est pas redemandé").hasSize(1);
        }

        @Test
        @DisplayName("libre-service ouvert : la concordance réémet, révoque l'active, et l'activation reprend le compte")
        void libreService() {
            IdentifiantUsager rita = ritaAvecCompteEtCourriel();
            demandes.libreService.set(true);
            portail.inviter.reemettreALUsager(INFIRMIERE, rita, CommandeDeRemise.EN_PERSONNE);
            UUID demande = deposer();

            assertThat(demandes.traiter.traiter(ICI).acceptees()).isEqualTo(1);

            assertThat(demandes.lue(demande).suivi().etat()).isEqualTo(EtatDeLaDemandeDAcces.ACCEPTEE);
            assertThat(portail.invitations.contenu.getFirst().etatA(portail.maintenant.get()))
                    .isEqualTo(EtatDeLInvitation.REVOQUEE);
            String lien = portail.courriels.remis.getFirst().valeur();
            String jeton = lien.substring(lien.indexOf("jeton=") + 6, lien.indexOf('&'));
            ActiverLeCompteDuPortail.CompteActive repris = portail.activer.activer(new ActiverLeCompteDuPortail.Demande(
                    jeton, "", DemandesDAccesDEssai.NAISSANCE, NOUVEAU));
            assertThat(repris.identifiant()).isEqualTo(COMPTE);
            assertThat(repris.secondFacteurImpose()).as("le lien seul impose le second facteur").isTrue();
        }

        @Test
        @DisplayName("compte suspendu : refusée, même par l'intervenante; la demande attend")
        void suspendu() {
            IdentifiantUsager rita = ritaAvecCompteEtCourriel();
            demandes.libreService.set(true);
            portail.suspendre.suspendre(ContexteAutorisation.systeme(ICI), rita, MotifDeSuspension.FIN_DU_SUIVI,
                    new UUID(0xF1, 1));
            UUID demande = deposer();

            assertThat(demandes.traiter.traiter(ICI).acceptees()).isZero();
            assertThatThrownBy(() -> demandes.gerer.accepter(INFIRMIERE, rita, demande))
                    .isInstanceOf(CompteDUsagerSuspendu.class);
            assertThat(portail.courriels.remis).isEmpty();
        }

        @Test
        @DisplayName("demande déjà acceptée : une seconde réémission est refusée, typée")
        void dejaTraitee() {
            IdentifiantUsager rita = ritaAvecCompteEtCourriel();
            UUID demande = deposer();
            demandes.gerer.accepter(INFIRMIERE, rita, demande);

            assertThatThrownBy(() -> demandes.gerer.accepter(INFIRMIERE, rita, demande))
                    .isInstanceOf(DemandeDAccesDejaTraitee.class);
            assertThat(portail.courriels.remis).hasSize(1);
        }
    }

    @Nested
    @DisplayName("paramètres de l'établissement (DYN-05)")
    class Parametres {

        private final Clock horloge = Clock.fixed(PortailDeLUsagerDEssai.DEBUT, ZoneOffset.UTC);
        private final ParametresDEssai depot = new ParametresDEssai(horloge);
        private final ParametresDEtablissement parametres = new ParametresDEtablissement(CatalogueDesModules.constituer(
                List.of(DescripteurDeModule.declarer("usager", "1", Set.of(), Set.of("usager"), false)
                        .avecParametres(DelaiDeSuspensionApresLeSuiviParParametre.champ(),
                                ReemissionEnLibreServiceParParametre.champ()))), depot, horloge);

        @Test
        @DisplayName("le délai après le suivi : 30 jours par défaut, réglable de 1 à 365")
        void delai() {
            DelaiDeSuspensionApresLeSuiviParParametre delai = new DelaiDeSuspensionApresLeSuiviParParametre(parametres);
            assertThat(delai.retenu(ICI)).isEqualTo(DelaiDeSuspensionApresLeSuivi.parDefaut());
            assertThat(DelaiDeSuspensionApresLeSuiviParParametre.champ().defaut()).isEqualTo("30");
            depot.avec(ICI, "usager", DelaiDeSuspensionApresLeSuiviParParametre.PARAMETRE, "60");
            assertThat(delai.retenu(ICI)).isEqualTo(new DelaiDeSuspensionApresLeSuivi(60));
        }

        @Test
        @DisplayName("la réémission en libre-service : désactivée par défaut, ouverte par l'établissement")
        void libreService() {
            ReemissionEnLibreServiceParParametre libre = new ReemissionEnLibreServiceParParametre(parametres);
            assertThat(libre.permise(ICI)).isFalse();
            assertThat(ReemissionEnLibreServiceParParametre.champ().defaut()).isEqualTo("false");
            depot.avec(ICI, "usager", ReemissionEnLibreServiceParParametre.PARAMETRE, "true");
            assertThat(libre.permise(ICI)).isTrue();
        }
    }
}
