package ca.vinaitsolution.telesoin.application.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.usager.ActivationRefusee;
import ca.vinaitsolution.telesoin.domain.usager.AucunIdentifiantLibre;
import ca.vinaitsolution.telesoin.domain.usager.DureeDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.InvitationEmise;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.OrigineDeLInvitation;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Activation du compte du portail par l'usager ou son proche (US-643, ADR-0244)")
class ActiverLeCompteDuPortailTest {

    private static final LocalDate NAISSANCE = LocalDate.of(1948, 5, 31);
    private static final String MOT_DE_PASSE = "un mot de passe assez long";

    private final PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();
    private final ContexteAutorisation infirmiere = personnel(Role.ROLE_TS_INTERVENANT);

    /** Le lien et le code d'une invitation, comme l'usager les reçoit. */
    private record Recue(String jeton, String code) {
    }

    private Recue inviterRita() {
        banc.declarerLePortail(banc.rita, Nature.ACCORD);
        return recue(banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE));
    }

    private Recue inviterHelene() {
        return recue(banc.inviter.inviterUnProche(infirmiere, banc.rita,
                new InviterAuPortail.CommandeProche("Hélène Côté", true, false, true), CommandeDeRemise.EN_PERSONNE));
    }

    private static Recue recue(InviterAuPortail.InvitationRemise remise) {
        return new Recue(remise.lienDActivation().substring(InviterAuPortail.ADRESSE_D_ACTIVATION.length()),
                remise.codeDeRemise());
    }

    private ActiverLeCompteDuPortail.CompteActive activer(Recue recue, String code, LocalDate naissance) {
        return banc.activer.activer(new ActiverLeCompteDuPortail.Demande(recue.jeton(), code, naissance, MOT_DE_PASSE));
    }

    private CompteUtilisateur compte(String identifiant) {
        return banc.comptes.parIdentifiantDeConnexion(identifiant).orElseThrow();
    }

    private InvitationAuPortailDeLUsager invitationDeRita() {
        return banc.invitations.contenu.get(0);
    }

    @Nested
    @DisplayName("réussie")
    class Reussie {

        @Test
        @DisplayName("l'usager : identifiant attribué, rôle d'usager, UUID de sa fiche, mot de passe choisi, invitation consommée")
        void compteDeLUsager() {
            Recue recue = inviterRita();

            ActiverLeCompteDuPortail.CompteActive active = activer(recue, recue.code(), NAISSANCE);

            assertThat(active.identifiant()).matches("[a-z2-9]{4}-[a-z2-9]{4}-[a-z2-9]{2}");
            assertThat(active.nature()).isEqualTo(NatureDInvitation.USAGER);
            assertThat(active.secondFacteurImpose()).isFalse();
            CompteUtilisateur compte = compte(active.identifiant());
            assertThat(compte.identifiantMetier()).isEqualTo(banc.rita.toString());
            assertThat(compte.roles()).containsExactly(Role.ROLE_TS_USAGER);
            assertThat(compte.etablissement()).isEqualTo(ICI);
            assertThat(compte.nomAffichage()).isEqualTo("Rita Tremblay");
            assertThat(compte.empreinteMotDePasse()).isEqualTo("empreinte:" + MOT_DE_PASSE);
            assertThat(compte.motDePasseAChanger()).isFalse();
            assertThat(invitationDeRita().etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.CONSOMMEE);
            assertThat(invitationDeRita().activation().compteOuvert()).isEqualTo(active.identifiant());
            assertThat(banc.authentifications).containsExactly("réussite " + active.identifiant() + " : activation");
        }

        @Test
        @DisplayName("le proche : son compte, le nom de l'invitation, et le consentement de l'usager à la portée promise")
        void compteDuProche() {
            Recue recue = inviterHelene();

            ActiverLeCompteDuPortail.CompteActive active = activer(recue, recue.code().toLowerCase(), NAISSANCE);

            CompteUtilisateur compte = compte(active.identifiant());
            assertThat(active.nature()).isEqualTo(NatureDInvitation.PROCHE);
            assertThat(compte.roles()).containsExactly(Role.ROLE_TS_PROCHE);
            assertThat(compte.identifiantMetier()).isEqualTo(active.identifiant());
            assertThat(compte.nomAffichage()).isEqualTo("Hélène Côté");
            List<Consentement> consentements = banc.consentements.deLUsager(infirmiere, banc.rita);
            assertThat(consentements).singleElement().satisfies(consentement -> {
                assertThat(consentement.beneficiaire()).isEqualTo(active.identifiant());
                assertThat(consentement.portee().consultationMesures()).isTrue();
                assertThat(consentement.portee().saisieMesures()).isFalse();
                assertThat(consentement.portee().receptionNotifications()).isTrue();
                assertThat(consentement.estActifA(banc.maintenant.get())).isTrue();
            });
        }

        @Test
        @DisplayName("le second facteur est imposé si l'établissement le veut, ou si l'usager a demandé l'accès lui-même")
        void secondFacteurImpose() {
            banc.secondFacteurImpose.set(true);
            Recue recue = inviterRita();
            assertThat(activer(recue, recue.code(), NAISSANCE).secondFacteurImpose()).isTrue();
            assertThat(invitationDeRita().activation().secondFacteurImpose()).isTrue();

            banc.secondFacteurImpose.set(false);
            InvitationEmise demandee = InvitationAuPortailDeLUsager.emettre(
                    new InvitationAuPortailDeLUsager.Destination(banc.inscrire(ICI, "Gagnon", "Paul"), ICI,
                            Optional.empty()),
                    new InvitationAuPortailDeLUsager.Emission("file.des.demandes", banc.maintenant.get(),
                            DureeDeLInvitation.parDefaut()), OrigineDeLInvitation.DEMANDE_DE_L_USAGER,
                    nombre -> new byte[nombre]);
            banc.invitations.enregistrer(demandee.invitation());
            assertThat(activer(new Recue(demandee.jeton().valeur(), demandee.code().valeur()),
                    demandee.code().valeur(), NAISSANCE).secondFacteurImpose()).isTrue();
        }

        @Test
        @DisplayName("un identifiant déjà pris est tiré de nouveau")
        void identifiantRetire() {
            Recue recue = inviterRita();
            byte[][] tirages = {new byte[10], new byte[10], {1, 1, 1, 1, 1, 1, 1, 1, 1, 1}};
            int[] rang = {0};
            banc.aleaDesIdentifiants.set(nombre -> tirages[rang[0]++]);
            banc.ouvrirUnCompte("aaaa-aaaa-aa", "Déjà là", Role.ROLE_TS_PROCHE, true);

            assertThat(activer(recue, recue.code(), NAISSANCE).identifiant()).isEqualTo("bbbb-bbbb-bb");
        }
    }

    @Nested
    @DisplayName("refusée, toujours de la même façon")
    class Refusee {

        private String refus(Recue recue, String code, LocalDate naissance) {
            return assertThatThrownBy(() -> activer(recue, code, naissance)).isInstanceOf(ActivationRefusee.class)
                    .actual().getMessage();
        }

        @Test
        @DisplayName("jeton inconnu, code faux, date fausse : même refus, aucun compte; l'inconnu est consigné par empreinte")
        void preuvesFausses() {
            Recue recue = inviterRita();
            String attendu = new ActivationRefusee().getMessage();

            assertThat(refus(new Recue("inconnu", recue.code()), recue.code(), NAISSANCE)).isEqualTo(attendu);
            assertThat(refus(new Recue(null, recue.code()), recue.code(), NAISSANCE)).isEqualTo(attendu);
            assertThat(refus(recue, "AAAAAAAA", NAISSANCE)).isEqualTo(attendu);
            assertThat(refus(recue, recue.code(), NAISSANCE.plusYears(1))).isEqualTo(attendu);

            assertThat(banc.comptes.deLEtablissement(infirmiere, ICI)).noneMatch(compte ->
                    compte.roles().contains(Role.ROLE_TS_USAGER));
            assertThat(invitationDeRita().activation().echecs()).isEqualTo(2);
            assertThat(banc.authentifications.get(0)).startsWith("inconnu ").endsWith(" : activation")
                    .doesNotContain("inconnu inconnu");
            assertThat(banc.authentifications.get(2)).startsWith("refus invitation ");
        }

        @Test
        @DisplayName("cinq essais faux révoquent l'invitation : le bon code ne l'ouvre plus")
        void cinqEssaisFaux() {
            Recue recue = inviterRita();
            for (int essai = 0; essai < InvitationAuPortailDeLUsager.ECHECS_AVANT_REVOCATION; essai++) {
                refus(recue, "AAAAAAAA", NAISSANCE);
            }

            assertThat(invitationDeRita().etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.REVOQUEE);
            refus(recue, recue.code(), NAISSANCE);
        }

        @Test
        @DisplayName("échue, révoquée ou déjà utilisée : même refus")
        void invitationsCloses() {
            Recue echue = inviterRita();
            banc.avancer(Duration.ofHours(72));
            refus(echue, echue.code(), NAISSANCE);

            Recue revoquee = recue(banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE));
            banc.revoquer.revoquer(infirmiere, banc.rita, banc.invitations.contenu.stream()
                    .filter(invitation -> invitation.etatA(banc.maintenant.get()) == EtatDeLInvitation.ACTIVE)
                    .findFirst().orElseThrow().identifiant());
            refus(revoquee, revoquee.code(), NAISSANCE);

            Recue utilisee = inviterHelene();
            activer(utilisee, utilisee.code(), NAISSANCE);
            refus(utilisee, utilisee.code(), NAISSANCE);
        }

        @Test
        @DisplayName("fiche absente : même refus")
        void ficheAbsente() {
            InvitationEmise orpheline = InvitationAuPortailDeLUsager.emettre(
                    new InvitationAuPortailDeLUsager.Destination(new ca.vinaitsolution.telesoin.domain.partage
                            .IdentifiantUsager(java.util.UUID.randomUUID()), ICI, Optional.empty()),
                    new InvitationAuPortailDeLUsager.Emission("inf.julie", banc.maintenant.get(),
                            DureeDeLInvitation.parDefaut()), nombre -> new byte[nombre]);
            banc.invitations.enregistrer(orpheline.invitation());

            refus(new Recue(orpheline.jeton().valeur(), null), orpheline.code().valeur(), NAISSANCE);
        }

        @Test
        @DisplayName("un mot de passe trop court se dit, après la preuve, sans consommer ni compter")
        void motDePasseTropCourt() {
            Recue recue = inviterRita();

            assertThatThrownBy(() -> banc.activer.activer(new ActiverLeCompteDuPortail.Demande(recue.jeton(),
                    recue.code(), NAISSANCE, "court"))).isInstanceOf(RegleMetierViolee.class)
                    .isNotInstanceOf(ActivationRefusee.class).hasMessageContaining("12");

            assertThat(invitationDeRita().etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.ACTIVE);
            assertThat(invitationDeRita().activation().echecs()).isZero();
        }

        @Test
        @DisplayName("trois identifiants tirés tous pris : l'activation s'arrête plutôt que de deviner")
        void aucunIdentifiantLibre() {
            Recue recue = inviterRita();
            banc.aleaDesIdentifiants.set(nombre -> new byte[nombre]);
            banc.ouvrirUnCompte("aaaa-aaaa-aa", "Déjà là", Role.ROLE_TS_PROCHE, true);

            assertThatThrownBy(() -> activer(recue, recue.code(), NAISSANCE)).isInstanceOf(AucunIdentifiantLibre.class);
            assertThat(invitationDeRita().etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.ACTIVE);
        }

        @Test
        @DisplayName("la demande et l'ouverture ne montrent ni jeton, ni code, ni mot de passe")
        void secretsMasques() {
            Recue recue = inviterRita();
            String demande = new ActiverLeCompteDuPortail.Demande(recue.jeton(), recue.code(), NAISSANCE, MOT_DE_PASSE)
                    .toString();
            String ouverture = new OuvrirLeCompteInvite.Ouverture(invitationDeRita(), "Rita", MOT_DE_PASSE, false)
                    .toString();

            assertThat(demande + ouverture).doesNotContain(recue.jeton(), recue.code(), MOT_DE_PASSE);
        }
    }

    @Nested
    @DisplayName("second facteur à la connexion et paramètre")
    class SecondFacteur {

        @Test
        @DisplayName("relu à la connexion pour le seul compte ouvert avec le facteur imposé")
        void impositionRelue() {
            SecondFacteurImposeALActivation impositions = new SecondFacteurImposeALActivation(banc.invitations);
            banc.secondFacteurImpose.set(true);
            Recue rita = inviterRita();
            CompteUtilisateur compteDeRita = compte(activer(rita, rita.code(), NAISSANCE).identifiant());
            banc.secondFacteurImpose.set(false);
            Recue helene = inviterHelene();
            CompteUtilisateur compteDHelene = compte(activer(helene, helene.code(), NAISSANCE).identifiant());
            banc.ouvrirUnCompte("inf.julie", "Julie Roy", Role.ROLE_TS_INTERVENANT, true);

            assertThat(impositions.imposeA(compteDeRita)).isTrue();
            assertThat(impositions.imposeA(compteDHelene)).isFalse();
            assertThat(impositions.imposeA(compte("marc.boucher"))).as("proche lié, sans invitation").isFalse();
            assertThat(impositions.imposeA(compte("inf.julie"))).as("personnel").isFalse();
        }

        @Test
        @DisplayName("le paramètre de l'établissement : « propose » par défaut, « impose » sur décision")
        void parametre() {
            Clock horloge = Clock.fixed(PortailDeLUsagerDEssai.DEBUT, ZoneOffset.UTC);
            ParametresDEssai depot = new ParametresDEssai(horloge);
            SecondFacteurDeLUsagerParParametre parametre = new SecondFacteurDeLUsagerParParametre(
                    new ParametresDEtablissement(CatalogueDesModules.constituer(List.of(DescripteurDeModule.declarer(
                            SecondFacteurDeLUsagerParParametre.MODULE, "1", Set.of(), Set.of("usager"), false)
                            .avecParametres(SecondFacteurDeLUsagerParParametre.champ()))), depot, horloge));

            assertThat(parametre.impose(ICI)).isFalse();
            assertThat(SecondFacteurDeLUsagerParParametre.champ().defaut()).isEqualTo("propose");
            assertThat(SecondFacteurDeLUsagerParParametre.champ().choix()).containsExactly("propose", "impose");

            depot.avec(ICI, SecondFacteurDeLUsagerParParametre.MODULE, SecondFacteurDeLUsagerParParametre.PARAMETRE,
                    "impose");

            assertThat(parametre.impose(ICI)).isTrue();
        }
    }
}
